package com.example.ccx.featureflags.appconfig;

import com.example.ccx.featureflags.api.FeatureFlagService;
import com.example.ccx.featureflags.bucketing.VariantBucketing;
import com.example.ccx.featureflags.model.FlagSet;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.appconfigdata.AppConfigDataClient;
import software.amazon.awssdk.services.appconfigdata.model.GetLatestConfigurationRequest;
import software.amazon.awssdk.services.appconfigdata.model.GetLatestConfigurationResponse;
import software.amazon.awssdk.services.appconfigdata.model.StartConfigurationSessionRequest;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Polls AWS AppConfig for the freeform-JSON flag configuration using the
 * AppConfigData session API (StartConfigurationSession + GetLatestConfiguration
 * with the rolling NextPollConfigurationToken) - the current, non-deprecated
 * way to read AppConfig at runtime.
 *
 * Every failure mode degrades rather than throws: a session that can't start
 * (e.g. the Terraform-managed resources don't exist yet) retries itself on a
 * timer, and {@link #hasFetchedSuccessfully()} stays false the whole time so
 * {@link FallbackFeatureFlagService} knows to serve the local file instead. A
 * poll that fails after a session was already established just retains the
 * last known-good {@link FlagSet}.
 */
public class AppConfigFeatureFlagService implements FeatureFlagService, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AppConfigFeatureFlagService.class);

    private final AppConfigDataClient client;
    private final String applicationId;
    private final String environmentId;
    private final String configurationProfileId;
    private final int pollIntervalSeconds;
    private final ObjectMapper objectMapper;
    private final ScheduledExecutorService scheduler;

    private final AtomicReference<FlagSet> cache = new AtomicReference<>();
    private volatile String nextToken;

    public AppConfigFeatureFlagService(
            AppConfigDataClient client,
            String applicationId,
            String environmentId,
            String configurationProfileId,
            int pollIntervalSeconds,
            ObjectMapper objectMapper) {
        this.client = client;
        this.applicationId = applicationId;
        this.environmentId = environmentId;
        this.configurationProfileId = configurationProfileId;
        this.pollIntervalSeconds = pollIntervalSeconds;
        this.objectMapper = objectMapper;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "appconfig-feature-flags-poller");
            t.setDaemon(true);
            return t;
        });
        startSession();
    }

    private void startSession() {
        try {
            var response = client.startConfigurationSession(StartConfigurationSessionRequest.builder()
                    .applicationIdentifier(applicationId)
                    .environmentIdentifier(environmentId)
                    .configurationProfileIdentifier(configurationProfileId)
                    .requiredMinimumPollIntervalInSeconds(pollIntervalSeconds)
                    .build());
            this.nextToken = response.initialConfigurationToken();
            scheduler.scheduleWithFixedDelay(this::poll, 0, pollIntervalSeconds, TimeUnit.SECONDS);
            log.info("AWS AppConfig session started (application={}, environment={}, profile={})",
                    applicationId, environmentId, configurationProfileId);
        } catch (Exception e) {
            log.warn("Could not start AWS AppConfig session - retrying in {}s, serving local flags until then: {}",
                    pollIntervalSeconds, e.getMessage());
            // One-shot retry, not fixedDelay: on success this method schedules the
            // poll loop itself and must not also leave a second start attempt pending.
            scheduler.schedule(this::startSession, pollIntervalSeconds, TimeUnit.SECONDS);
        }
    }

    private void poll() {
        try {
            GetLatestConfigurationResponse response = client.getLatestConfiguration(
                    GetLatestConfigurationRequest.builder().configurationToken(nextToken).build());
            this.nextToken = response.nextPollConfigurationToken();

            SdkBytes configuration = response.configuration();
            if (configuration != null && configuration.asByteArray().length > 0) {
                FlagSet parsed = objectMapper.readValue(configuration.asByteArray(), FlagSet.class);
                cache.set(parsed);
                log.info("Refreshed {} feature flag(s) from AWS AppConfig", parsed.flags().size());
            }
            // Empty configuration means "no change since last poll" - keep the cache as-is.
        } catch (Exception e) {
            log.warn("Failed to poll AWS AppConfig - retaining last known configuration: {}", e.getMessage());
        }
    }

    public boolean hasFetchedSuccessfully() {
        return cache.get() != null;
    }

    @Override
    public boolean isEnabled(String flagKey, boolean defaultValue) {
        FlagSet current = cache.get();
        if (current == null) {
            return defaultValue;
        }
        var definition = current.get(flagKey);
        return definition != null ? definition.enabled() : defaultValue;
    }

    @Override
    public String getVariant(String flagKey, String bucketingKey, String defaultVariant) {
        FlagSet current = cache.get();
        if (current == null) {
            return defaultVariant;
        }
        return VariantBucketing.pick(flagKey, current.get(flagKey), bucketingKey, defaultVariant);
    }

    @Override
    public void close() {
        scheduler.shutdownNow();
        client.close();
    }
}
