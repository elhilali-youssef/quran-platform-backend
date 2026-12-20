package com.example.quranplatform.common.security.remote;

import com.example.quranplatform.common.client.InternalClient;
import com.example.quranplatform.common.config.AppProperties;
import com.example.quranplatform.common.security.CurrentUserService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RemoteCurrentUserConfig {
    @Bean
    @ConditionalOnMissingBean(CurrentUserService.class)
    public CurrentUserService remoteCurrentUserService(InternalClient internalClient, AppProperties properties) {
        return new RemoteCurrentUserServiceImpl(internalClient, properties);
    }
}
