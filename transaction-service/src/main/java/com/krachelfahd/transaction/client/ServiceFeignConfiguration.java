package com.krachelfahd.transaction.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ServiceFeignConfiguration {
    @Bean
    RequestInterceptor serviceBearerToken(ServiceTokenProvider tokens) {
        return template -> template.header("Authorization", "Bearer " + tokens.token());
    }
}
