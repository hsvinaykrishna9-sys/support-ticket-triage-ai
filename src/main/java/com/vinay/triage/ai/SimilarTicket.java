package com.vinay.triage.ai;

/** A past resolved ticket retrieved from the vector store as context. */
public record SimilarTicket(Long ticketId, String subject, String category, String priority, String resolution,
                            double score) {
}
