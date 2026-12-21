package com.krachelfahd.notification.config;

import org.axonframework.config.ConfigurerModule;
import org.axonframework.eventhandling.PropagatingErrorHandler;
import org.axonframework.eventhandling.TrackingEventProcessorConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class NotificationProcessingConfig {
    @Bean
    public ConfigurerModule notificationProcessor() {
        return configurer -> {
            var processing=configurer.eventProcessing();
            processing.registerListenerInvocationErrorHandler("notifications", c -> PropagatingErrorHandler.instance());
            processing.registerTrackingEventProcessorConfiguration("notifications", c ->
                    TrackingEventProcessorConfiguration.forSingleThreadedProcessing()
                            .andInitialTrackingToken(source -> source.createHeadToken()));
        };
    }
}
