package com.vinay.triage.web;

import com.vinay.triage.domain.AppUser;
import com.vinay.triage.domain.Category;
import com.vinay.triage.domain.Priority;
import com.vinay.triage.domain.Role;
import com.vinay.triage.domain.Ticket;
import com.vinay.triage.domain.TicketStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class Dtos {

    private Dtos() {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {
    }

    public record CreateTicketRequest(
            @NotBlank @Size(max = 200) String subject,
            @NotBlank @Size(max = 5000) String body,
            @NotBlank @Email String customerEmail,
            @Size(max = 40) String orderNumber) {
    }

    public record ResolveRequest(@NotBlank @Size(max = 5000) String resolution) {
    }

    public record CreateUserRequest(@NotBlank @Size(min = 3, max = 50) String username,
                                    @NotBlank @Size(min = 8, max = 100) String password,
                                    @NotNull Role role) {
    }

    public record UserResponse(Long id, String username, Role role) {
        public static UserResponse of(AppUser u) {
            return new UserResponse(u.getId(), u.getUsername(), u.getRole());
        }
    }

    public record TicketResponse(Long id, String subject, String body, String customerEmail, String orderNumber,
                                 TicketStatus status, Category category, Priority priority, String draftReply,
                                 String triageReasoning, String similarTicketIds, String toolsUsed,
                                 String triageEngine, String resolution, String createdBy, Instant createdAt,
                                 Instant triagedAt) {
        public static TicketResponse of(Ticket t) {
            return new TicketResponse(t.getId(), t.getSubject(), t.getBody(), t.getCustomerEmail(),
                    t.getOrderNumber(), t.getStatus(), t.getCategory(), t.getPriority(), t.getDraftReply(),
                    t.getTriageReasoning(), t.getSimilarTicketIds(), t.getToolsUsed(), t.getTriageEngine(),
                    t.getResolution(), t.getCreatedBy(), t.getCreatedAt(), t.getTriagedAt());
        }
    }

    public record ReindexResponse(int ticketsIndexed) {
    }
}
