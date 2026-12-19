package com.vinay.triage.ai;

import com.vinay.triage.domain.Ticket;

import java.util.List;

/** Decides category, priority and a draft reply for a ticket. */
public interface TriageEngine {

    TriageDecision triage(Ticket ticket, List<SimilarTicket> similarTickets, SupportTools tools);

    String name();
}
