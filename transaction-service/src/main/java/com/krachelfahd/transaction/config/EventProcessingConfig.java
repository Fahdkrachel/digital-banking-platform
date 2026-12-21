package com.krachelfahd.transaction.config;

import org.axonframework.config.ConfigurerModule;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EventProcessingConfig {
    @Bean
    public ConfigurerModule movementErrorHandling() {
        return configurer -> {
            var processing=configurer.eventProcessing();
            processing.registerListenerInvocationErrorHandler("account-movements", configuration -> PropagatingErrorHandler.instance());
            processing.registerListenerInvocationErrorHandler("transaction-audit", configuration -> PropagatingErrorHandler.instance());
        };
    }
}
