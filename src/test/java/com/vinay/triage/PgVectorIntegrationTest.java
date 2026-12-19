package com.vinay.triage;

import com.vinay.triage.ai.SimilarTicket;
import com.vinay.triage.service.KnowledgeBaseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs against a real PostgreSQL + pgvector container (skipped when Docker is not available).
 * Uses the "nokey" profile: real PgVectorStore, offline embeddings, keyword engine.
 */
@SpringBootTest
@ActiveProfiles("nokey")
@Testcontainers(disabledWithoutDocker = true)
class PgVectorIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"));

    @Autowired KnowledgeBaseService knowledgeBase;
    @Autowired JdbcTemplate jdbc;

    @Test
    void resolvedTicketsAreStoredInPgvectorAndRetrievable() {
        Integer rows = jdbc.queryForObject("select count(*) from ticket_embeddings", Integer.class);
        assertThat(rows).isEqualTo(32);
        Integer dims = jdbc.queryForObject("select vector_dims(embedding) from ticket_embeddings limit 1", Integer.class);
        assertThat(dims).isEqualTo(768);

        List<SimilarTicket> similar = knowledgeBase.findSimilar(
                "UPI payment shows failed but the money was debited from my bank", 3);
        assertThat(similar).isNotEmpty();
        assertThat(similar.get(0).subject()).isEqualTo("UPI payment failed but money deducted");
    }
}
