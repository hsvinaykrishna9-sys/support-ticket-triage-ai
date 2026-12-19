package com.vinay.triage.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import com.vinay.triage.domain.Category;
import com.vinay.triage.domain.Priority;

/** Structured output the model must return for every ticket. */
public record TriageDecision(
        @JsonPropertyDescription("One of BILLING, SHIPPING, REFUND, ACCOUNT, TECHNICAL, OTHER") Category category,
        @JsonPropertyDescription("One of LOW, MEDIUM, HIGH, URGENT") Priority priority,
        @JsonPropertyDescription("One or two sentences explaining the category and priority, citing live data you looked up") String reasoning,
        @JsonPropertyDescription("A first reply to the customer, ready for an agent to review and send") String draftReply) {
}
