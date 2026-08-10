package com.example.ccx.settlement.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
@EnableConfigurationProperties(ReceiptsProperties.class)
public class S3Config {

    /**
     * Real AWS S3 only (no LocalStack) - see infra/terraform/s3.tf for the bucket
     * and infra/terraform/README.md for applying it. Credentials come from the
     * SDK's default provider chain (env vars, shared config/credentials file, or
     * an instance/task role) - nothing is hardcoded here, same as AppConfig.
     */
    @Bean
    public S3Client s3Client(ReceiptsProperties properties) {
        return S3Client.builder()
                .region(Region.of(properties.getRegion()))
                .build();
    }
}
