package com.vinay.triage.service;

import com.vinay.triage.domain.Ticket;
import com.vinay.triage.domain.TicketStatus;
import com.vinay.triage.repo.TicketRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketService {

    private final TicketRepository tickets;
    private final TriageService triageService;
    private final KnowledgeBaseService knowledgeBase;

    public TicketService(TicketRepository tickets, TriageService triageService, KnowledgeBaseService knowledgeBase) {
        this.tickets = tickets;
        this.triageService = triageService;
        this.knowledgeBase = knowledgeBase;
    }

    @Transactional
    public Ticket createAndTriage(String subject, String body, String email, String orderNumber, String user) {
        Ticket saved = tickets.save(new Ticket(subject, body, email, orderNumber, user));
        return triageService.triage(saved);
    }

    public Ticket get(Long id) {
        return tickets.findById(id).orElseThrow(() -> new NotFoundException("Ticket " + id + " not found"));
    }

    public Page<Ticket> list(TicketStatus status, Pageable pageable) {
        return status == null ? tickets.findAll(pageable) : tickets.findByStatus(status, pageable);
    }

    @Transactional
    public Ticket retriage(Long id) {
        return triageService.triage(get(id));
    }

    @Transactional
    public Ticket resolve(Long id, String resolution) {
        Ticket t = get(id);
        if (t.getStatus() != TicketStatus.TRIAGED) {
            throw new IllegalStateException("Only triaged tickets can be resolved");
        }
        t.resolve(resolution);
        Ticket saved = tickets.save(t);
        knowledgeBase.add(saved);
        return saved;
    }

    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String message) {
            super(message);
        }
    }
}
