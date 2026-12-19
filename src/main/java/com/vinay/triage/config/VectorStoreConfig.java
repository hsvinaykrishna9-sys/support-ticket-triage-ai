package com.vinay.triage.config;

import com.vinay.triage.ai.HashingEmbeddingModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * In production the pgvector VectorStore is auto-configured by Spring AI. With
 * triage.vector-store=simple (offline profile and tests) an in-memory store with hashing
 * embeddings is used instead, so the service runs with no database extension and no API key.
 * With triage.embeddings=hashing the pgvector store is kept but fed by the offline embedding model.
 */
@Configuration
public class VectorStoreConfig {

    @Bean
    @ConditionalOnProperty(name = "triage.vector-store", havingValue = "simple")
    VectorStore simpleVectorStore() {
        return SimpleVectorStore.builder(new HashingEmbeddingModel(512)).build();
    }

    /** Real pgvector, but offline embeddings (profile "nokey"): lets the Postgres setup run without a Gemini key. */
    @Bean
    @ConditionalOnProperty(name = "triage.embeddings", havingValue = "hashing")
    EmbeddingModel hashingEmbeddingModel() {
        return new HashingEmbeddingModel(768);
    }
}
