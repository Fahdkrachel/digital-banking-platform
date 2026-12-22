package com.krachelfahd.account.config;

import org.axonframework.config.ConfigurerModule;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.eventhandling.TrackingEventProcessorConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AccountEventProcessingConfig {
    @Bean
    public ConfigurerModule accountMovementProcessor() {
        return configurer -> {
            var processing = configurer.eventProcessing();
            processing.registerListenerInvocationErrorHandler("account-movements",
                configuration -> PropagatingErrorHandler.instance());
            processing.registerTrackingEventProcessorConfiguration("account-movements", configuration ->
                TrackingEventProcessorConfiguration.forSingleThreadedProcessing()
                    .andInitialTrackingToken(source -> source.createHeadToken()));
        };
    }
}
