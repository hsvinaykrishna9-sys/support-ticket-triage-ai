package com.vinay.triage.service;

import com.vinay.triage.ai.SimilarTicket;
import com.vinay.triage.ai.SupportTools;
import com.vinay.triage.ai.TriageDecision;
import com.vinay.triage.ai.TriageEngine;
import com.vinay.triage.domain.Category;
import com.vinay.triage.domain.Priority;
import com.vinay.triage.domain.Ticket;
import com.vinay.triage.repo.CustomerRepository;
import com.vinay.triage.repo.OrderRepository;
import com.vinay.triage.repo.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/** The triage pipeline: retrieve similar cases -> engine (LLM + tools) -> validate -> save. */
@Service
public class TriageService {

    private static final Logger log = LoggerFactory.getLogger(TriageService.class);

    private final TriageEngine engine;
    private final KnowledgeBaseService knowledgeBase;
    private final TicketRepository tickets;
    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final int topK;

    public TriageService(TriageEngine engine, KnowledgeBaseService knowledgeBase, TicketRepository tickets,
                         OrderRepository orders, CustomerRepository customers,
                         @Value("${triage.similar-top-k:3}") int topK) {
        this.engine = engine;
        this.knowledgeBase = knowledgeBase;
        this.tickets = tickets;
        this.orders = orders;
        this.customers = customers;
        this.topK = topK;
    }

    @Transactional
    public Ticket triage(Ticket ticket) {
        List<SimilarTicket> similar = knowledgeBase.findSimilar(ticket.searchText(), topK).stream()
                .filter(s -> !s.ticketId().equals(ticket.getId()))
                .toList();
        SupportTools tools = new SupportTools(orders, customers);

        TriageDecision decision;
        try {
            decision = engine.triage(ticket, similar, tools);
        } catch (RuntimeException ex) {
            // Never lose a ticket because the model failed: park it for a human with a safe default.
            log.warn("Triage engine {} failed for ticket {}: {}", engine.name(), ticket.getId(), ex.getMessage());
            decision = new TriageDecision(Category.OTHER, Priority.MEDIUM,
                    "Automatic triage failed (" + ex.getClass().getSimpleName() + "); needs manual triage.", null);
        }
        decision = sanitize(decision);

        ticket.applyTriage(decision.category(), decision.priority(), decision.reasoning(), decision.draftReply(),
                similar.stream().map(s -> String.valueOf(s.ticketId())).collect(Collectors.joining(",")),
                String.join(", ", tools.calls()), engine.name());
        return tickets.save(ticket);
    }

    /** Models occasionally omit fields; fill safe defaults rather than failing the request. */
    static TriageDecision sanitize(TriageDecision d) {
        if (d == null) {
            return new TriageDecision(Category.OTHER, Priority.MEDIUM, "Model returned no decision.", null);
        }
        return new TriageDecision(
                d.category() == null ? Category.OTHER : d.category(),
                d.priority() == null ? Priority.MEDIUM : d.priority(),
                d.reasoning(),
                d.draftReply());
    }
}
