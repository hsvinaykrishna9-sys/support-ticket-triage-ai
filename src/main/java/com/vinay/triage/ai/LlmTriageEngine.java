package com.vinay.triage.ai;

import com.vinay.triage.domain.Ticket;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/** Triage with an LLM through Spring AI: RAG context + function calling + structured output. */
@Component
@ConditionalOnProperty(name = "triage.engine", havingValue = "llm", matchIfMissing = true)
public class LlmTriageEngine implements TriageEngine {

    static final String SYSTEM_PROMPT = """
            You are the support triage assistant for ShopSphere, an online store in India.
            For each new ticket decide a category, a priority, and write a first reply.

            Categories: BILLING (charges, invoices, payment failures), SHIPPING (delivery, tracking, delays),
            REFUND (refunds and returns), ACCOUNT (login, password, profile, suspended accounts),
            TECHNICAL (website or app errors), OTHER.

            Priority:
            - URGENT: possible fraud, unauthorized charges, account takeover, or security issues.
            - HIGH: money taken wrongly (double charge, refund overdue), order past its expected delivery
              date or lost, customer locked out, or any ENTERPRISE plan customer blocked from working.
            - MEDIUM: an order or account problem that is not yet late or blocking.
            - LOW: how-to questions, feedback, feature requests.

            Rules:
            - If the ticket mentions an order, call getOrderStatus. If it is about an account, plan or the
              customer's orders in general, call getAccountStatus. Base dates and statuses on tool results,
              never on assumptions.
            - Use the similar resolved tickets to stay consistent with how the team handled such cases.
            - The draft reply is reviewed by a human agent before sending: be polite and specific, use facts
              from the tools, do not promise refunds or dates you could not verify, and sign as
              "ShopSphere Support".
            """;

    static final String USER_TEMPLATE = """
            New ticket
            Customer email: {email}
            Order number (if given): {order}
            Subject: {subject}
            Body:
            {body}

            Similar resolved tickets:
            {similar}
            """;

    private final ChatClient chatClient;

    public LlmTriageEngine(ChatClient.Builder builder) {
        this.chatClient = builder.defaultSystem(SYSTEM_PROMPT).build();
    }

    @Override
    public TriageDecision triage(Ticket ticket, List<SimilarTicket> similarTickets, SupportTools tools) {
        return chatClient.prompt()
                .user(u -> u.text(USER_TEMPLATE)
                        .param("email", ticket.getCustomerEmail())
                        .param("order", ticket.getOrderNumber() == null ? "none" : ticket.getOrderNumber())
                        .param("subject", ticket.getSubject())
                        .param("body", ticket.getBody())
                        .param("similar", formatSimilar(similarTickets)))
                .tools(tools)
                .call()
                .entity(TriageDecision.class);
    }

    static String formatSimilar(List<SimilarTicket> similar) {
        if (similar.isEmpty()) {
            return "(none found)";
        }
        return similar.stream()
                .map(s -> "- #%d [%s/%s] %s -> resolution: %s".formatted(
                        s.ticketId(), s.category(), s.priority(), s.subject(), s.resolution()))
                .collect(Collectors.joining("\n"));
    }

    @Override
    public String name() {
        return "llm";
    }
}
