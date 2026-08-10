package com.example.ccx.featureflags.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "feature-flags")
public class FeatureFlagsProperties {

    private final Aws aws = new Aws();
    private final Local local = new Local();

    public Aws getAws() {
        return aws;
    }

    public Local getLocal() {
        return local;
    }

    public static class Aws {
        /** Off by default: without this, every service just uses the local file provider. */
        private boolean enabled = false;
        private String applicationId;
        private String environmentId;
        private String configurationProfileId;
        /** Optional - falls back to the default AWS region provider chain if unset. */
        private String region;
        private int pollIntervalSeconds = 45;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getApplicationId() {
            return applicationId;
        }

        public void setApplicationId(String applicationId) {
            this.applicationId = applicationId;
        }

        public String getEnvironmentId() {
            return environmentId;
        }

        public void setEnvironmentId(String environmentId) {
            this.environmentId = environmentId;
        }

        public String getConfigurationProfileId() {
            return configurationProfileId;
        }

        public void setConfigurationProfileId(String configurationProfileId) {
            this.configurationProfileId = configurationProfileId;
        }

        public String getRegion() {
            return region;
        }

        public void setRegion(String region) {
            this.region = region;
        }

        public int getPollIntervalSeconds() {
            return pollIntervalSeconds;
        }

        public void setPollIntervalSeconds(int pollIntervalSeconds) {
            this.pollIntervalSeconds = pollIntervalSeconds;
        }
    }

    public static class Local {
        private String resourceLocation = "classpath:feature-flags-default.json";

        public String getResourceLocation() {
            return resourceLocation;
        }

        public void setResourceLocation(String resourceLocation) {
            this.resourceLocation = resourceLocation;
        }
    }
}
