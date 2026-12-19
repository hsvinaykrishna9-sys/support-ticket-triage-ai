package com.vinay.triage.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vinay.triage.ai.SimilarTicket;
import com.vinay.triage.domain.Category;
import com.vinay.triage.domain.Priority;
import com.vinay.triage.domain.Ticket;
import com.vinay.triage.domain.TicketStatus;
import com.vinay.triage.repo.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Keeps resolved tickets embedded in the vector store (pgvector in production), and finds the
 * past cases most similar to a new ticket.
 */
@Service
public class KnowledgeBaseService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseService.class);

    private final VectorStore vectorStore;
    private final TicketRepository tickets;
    private final ObjectMapper mapper;
    private final Resource seedFile;
    private final double similarityThreshold;

    public KnowledgeBaseService(VectorStore vectorStore, TicketRepository tickets, ObjectMapper mapper,
                                @Value("${triage.seed-resolved-tickets:classpath:data/resolved-tickets.json}") Resource seedFile,
                                @Value("${triage.similarity-threshold:0.0}") double similarityThreshold) {
        this.vectorStore = vectorStore;
        this.tickets = tickets;
        this.mapper = mapper;
        this.seedFile = seedFile;
        this.similarityThreshold = similarityThreshold;
    }

    record SeedTicket(String subject, String body, String customerEmail, String orderNumber, Category category,
                      Priority priority, String resolution) {
    }

    /** Loads the synthetic history of resolved tickets once, on first start. */
    @Transactional
    public int seedIfEmpty() throws IOException {
        if (tickets.countByStatus(TicketStatus.RESOLVED) > 0) {
            return 0;
        }
        List<SeedTicket> seed;
        try (InputStream in = seedFile.getInputStream()) {
            seed = mapper.readValue(new String(in.readAllBytes(), StandardCharsets.UTF_8), new TypeReference<>() {
            });
        }
        List<Ticket> saved = seed.stream().map(s -> {
            Ticket t = new Ticket(s.subject(), s.body(), s.customerEmail(), s.orderNumber(), "seed");
            t.applyTriage(s.category(), s.priority(), "historical ticket", null, null, null, "seed");
            t.resolve(s.resolution());
            return t;
        }).map(tickets::save).toList();
        vectorStore.add(saved.stream().map(KnowledgeBaseService::toDocument).toList());
        log.info("Seeded {} resolved tickets into the knowledge base", saved.size());
        return saved.size();
    }

    /** Re-embeds every resolved ticket (admin operation). */
    @Transactional(readOnly = true)
    public int reindex() {
        List<Ticket> resolved = tickets.findByStatus(TicketStatus.RESOLVED);
        vectorStore.delete(resolved.stream().map(KnowledgeBaseService::documentId).toList());
        vectorStore.add(resolved.stream().map(KnowledgeBaseService::toDocument).toList());
        return resolved.size();
    }

    /** Adds a newly resolved ticket so future triage can learn from it. */
    public void add(Ticket resolved) {
        vectorStore.add(List.of(toDocument(resolved)));
    }

    public List<SimilarTicket> findSimilar(String text, int topK) {
        List<Document> docs = vectorStore.similaritySearch(SearchRequest.builder()
                .query(text)
                .topK(topK)
                .similarityThreshold(similarityThreshold)
                .build());
        if (docs == null) {
            return List.of();
        }
        return docs.stream().map(d -> new SimilarTicket(
                ((Number) d.getMetadata().get("ticketId")).longValue(),
                (String) d.getMetadata().get("subject"),
                (String) d.getMetadata().get("category"),
                (String) d.getMetadata().get("priority"),
                (String) d.getMetadata().get("resolution"),
                d.getScore() == null ? 0.0 : d.getScore())).toList();
    }

    /** pgvector stores document ids as UUIDs, so derive a stable UUID from the ticket id. */
    static String documentId(Ticket t) {
        return UUID.nameUUIDFromBytes(("ticket-" + t.getId()).getBytes(StandardCharsets.UTF_8)).toString();
    }

    static Document toDocument(Ticket t) {
        return new Document(documentId(t), t.searchText(), Map.of(
                "ticketId", t.getId(),
                "subject", t.getSubject(),
                "category", t.getCategory().name(),
                "priority", t.getPriority().name(),
                "resolution", t.getResolution() == null ? "" : t.getResolution()));
    }
}
