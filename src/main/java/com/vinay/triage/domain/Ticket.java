package com.vinay.triage.domain;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, length = 5000)
    private String body;

    @Column(nullable = false)
    private String customerEmail;

    private String orderNumber;

    @Enumerated(EnumType.STRING)
    private Category category;

    @Enumerated(EnumType.STRING)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketStatus status = TicketStatus.NEW;

    @Column(length = 5000)
    private String draftReply;

    @Column(length = 2000)
    private String triageReasoning;

    /** Comma separated ids of the similar resolved tickets used as context. */
    private String similarTicketIds;

    /** Comma separated names of the tools the model called. */
    private String toolsUsed;

    private String triageEngine;

    @Column(length = 5000)
    private String resolution;

    private String createdBy;
    private Instant createdAt = Instant.now();
    private Instant triagedAt;
    private Instant resolvedAt;

    protected Ticket() {
    }

    public Ticket(String subject, String body, String customerEmail, String orderNumber, String createdBy) {
        this.subject = subject;
        this.body = body;
        this.customerEmail = customerEmail;
        this.orderNumber = orderNumber;
        this.createdBy = createdBy;
    }

    /** Text used for similarity search and embeddings. */
    public String searchText() {
        return subject + "\n" + body;
    }

    public void applyTriage(Category category, Priority priority, String reasoning, String draftReply,
                            String similarTicketIds, String toolsUsed, String engine) {
        this.category = category;
        this.priority = priority;
        this.triageReasoning = reasoning;
        this.draftReply = draftReply;
        this.similarTicketIds = similarTicketIds;
        this.toolsUsed = toolsUsed;
        this.triageEngine = engine;
        this.status = TicketStatus.TRIAGED;
        this.triagedAt = Instant.now();
    }

    public void resolve(String resolution) {
        this.resolution = resolution;
        this.status = TicketStatus.RESOLVED;
        this.resolvedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public String getCustomerEmail() { return customerEmail; }
    public String getOrderNumber() { return orderNumber; }
    public Category getCategory() { return category; }
    public Priority getPriority() { return priority; }
    public TicketStatus getStatus() { return status; }
    public String getDraftReply() { return draftReply; }
    public String getTriageReasoning() { return triageReasoning; }
    public String getSimilarTicketIds() { return similarTicketIds; }
    public String getToolsUsed() { return toolsUsed; }
    public String getTriageEngine() { return triageEngine; }
    public String getResolution() { return resolution; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getTriagedAt() { return triagedAt; }
    public Instant getResolvedAt() { return resolvedAt; }
}
