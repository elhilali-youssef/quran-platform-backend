package com.example.quranplatform.common.storage;

import com.example.quranplatform.common.config.AppProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StorageConfig {
    @Bean
    public ObjectStorage objectStorage(AppProperties properties, SignedTokenService tokens) {
        if ("s3".equalsIgnoreCase(properties.getStorage().getType())) {
            return new S3ObjectStorage(properties);
        }
        return new LocalObjectStorage(properties, tokens);
    }
}
