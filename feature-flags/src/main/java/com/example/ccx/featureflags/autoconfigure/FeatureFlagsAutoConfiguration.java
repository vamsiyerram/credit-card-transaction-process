package com.example.ccx.featureflags.autoconfigure;

import com.example.ccx.featureflags.api.FeatureFlagService;
import com.example.ccx.featureflags.appconfig.AppConfigFeatureFlagService;
import com.example.ccx.featureflags.appconfig.FallbackFeatureFlagService;
import com.example.ccx.featureflags.local.LocalFileFeatureFlagService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.appconfigdata.AppConfigDataClient;
import software.amazon.awssdk.services.appconfigdata.AppConfigDataClientBuilder;

/**
 * Wires a single {@link FeatureFlagService} bean for the host application:
 * local-file-only by default, or AWS AppConfig (with local as its outage
 * fallback) when {@code feature-flags.aws.enabled=true}. See the module
 * README for the properties each mode needs.
 */
@AutoConfiguration
@EnableConfigurationProperties(FeatureFlagsProperties.class)
public class FeatureFlagsAutoConfiguration {

    @Bean
    public FeatureFlagService featureFlagService(
            FeatureFlagsProperties properties,
            ObjectMapper objectMapper,
            ResourceLoader resourceLoader) {

        LocalFileFeatureFlagService local = new LocalFileFeatureFlagService(
                resourceLoader.getResource(properties.getLocal().getResourceLocation()), objectMapper);

        FeatureFlagsProperties.Aws aws = properties.getAws();
        if (!aws.isEnabled()) {
            return local;
        }

        AppConfigDataClientBuilder builder = AppConfigDataClient.builder();
        if (StringUtils.hasText(aws.getRegion())) {
            builder.region(Region.of(aws.getRegion()));
        }

        AppConfigFeatureFlagService appConfigService = new AppConfigFeatureFlagService(
                builder.build(),
                aws.getApplicationId(),
                aws.getEnvironmentId(),
                aws.getConfigurationProfileId(),
                aws.getPollIntervalSeconds(),
                objectMapper);

        return new FallbackFeatureFlagService(appConfigService, local);
    }
}
