package com.vinay.triage;

import com.vinay.triage.ai.SimilarTicket;
import com.vinay.triage.ai.TriageDecision;
import com.vinay.triage.ai.TriageEngine;
import com.vinay.triage.domain.Category;
import com.vinay.triage.domain.Priority;
import com.vinay.triage.domain.Ticket;
import com.vinay.triage.domain.TicketStatus;
import com.vinay.triage.repo.CustomerRepository;
import com.vinay.triage.repo.OrderRepository;
import com.vinay.triage.repo.TicketRepository;
import com.vinay.triage.service.KnowledgeBaseService;
import com.vinay.triage.service.TriageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TriageServiceTest {

    private TriageEngine engine;
    private TriageService service;

    @BeforeEach
    void setUp() {
        engine = mock(TriageEngine.class);
        when(engine.name()).thenReturn("mock");
        KnowledgeBaseService kb = mock(KnowledgeBaseService.class);
        when(kb.findSimilar(anyString(), anyInt())).thenReturn(List.of(
                new SimilarTicket(3L, "Charged twice", "BILLING", "HIGH", "voided hold", 0.9),
                new SimilarTicket(9L, "UPI failed", "BILLING", "HIGH", "auto reversal", 0.8)));
        TicketRepository tickets = mock(TicketRepository.class);
        when(tickets.save(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));
        service = new TriageService(engine, kb, tickets, mock(OrderRepository.class), mock(CustomerRepository.class), 3);
    }

    @Test
    void savesDecisionAndRecordsTheSimilarTicketsUsed() {
        when(engine.triage(any(), any(), any())).thenReturn(
                new TriageDecision(Category.BILLING, Priority.HIGH, "duplicate debit", "Hi..."));
        Ticket t = service.triage(new Ticket("Double debit", "charged twice", "a@b.com", null, "agent"));
        assertThat(t.getStatus()).isEqualTo(TicketStatus.TRIAGED);
        assertThat(t.getCategory()).isEqualTo(Category.BILLING);
        assertThat(t.getSimilarTicketIds()).isEqualTo("3,9");
        assertThat(t.getTriageEngine()).isEqualTo("mock");
    }

    @Test
    void modelFailureParksTicketForManualTriageInsteadOfFailing() {
        when(engine.triage(any(), any(), any())).thenThrow(new RuntimeException("429 quota"));
        Ticket t = service.triage(new Ticket("Help", "something", "a@b.com", null, "agent"));
        assertThat(t.getCategory()).isEqualTo(Category.OTHER);
        assertThat(t.getPriority()).isEqualTo(Priority.MEDIUM);
        assertThat(t.getTriageReasoning()).contains("needs manual triage");
    }

    @Test
    void missingFieldsGetSafeDefaults() {
        when(engine.triage(any(), any(), any())).thenReturn(new TriageDecision(null, null, null, "draft"));
        Ticket t = service.triage(new Ticket("Help", "something", "a@b.com", null, "agent"));
        assertThat(t.getCategory()).isEqualTo(Category.OTHER);
        assertThat(t.getPriority()).isEqualTo(Priority.MEDIUM);
    }
}
