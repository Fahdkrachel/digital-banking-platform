package com.krachelfahd.rag.ingestion;

import com.krachelfahd.rag.store.KnowledgeStore;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StoreInitializer {
    @Bean
    ApplicationRunner initialize(KnowledgeStore store) {
        return args -> store.initialize();
    }
}
