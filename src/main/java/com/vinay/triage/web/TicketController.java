package com.vinay.triage.web;

import com.vinay.triage.domain.TicketStatus;
import com.vinay.triage.service.TicketService;
import com.vinay.triage.web.Dtos.CreateTicketRequest;
import com.vinay.triage.web.Dtos.ResolveRequest;
import com.vinay.triage.web.Dtos.TicketResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tickets")
@Tag(name = "Tickets", description = "Roles: AGENT, ADMIN")
public class TicketController {

    private final TicketService tickets;

    public TicketController(TicketService tickets) {
        this.tickets = tickets;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a ticket and triage it (category, priority, draft reply)")
    public TicketResponse create(@Valid @RequestBody CreateTicketRequest req, Authentication auth) {
        return TicketResponse.of(tickets.createAndTriage(req.subject(), req.body(), req.customerEmail(),
                req.orderNumber(), auth.getName()));
    }

    @GetMapping("/{id}")
    public TicketResponse get(@PathVariable Long id) {
        return TicketResponse.of(tickets.get(id));
    }

    @GetMapping
    @Operation(summary = "List tickets, optionally filtered by status")
    public Page<TicketResponse> list(@RequestParam(required = false) TicketStatus status,
                                     @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return tickets.list(status, pageable).map(TicketResponse::of);
    }

    @PostMapping("/{id}/retriage")
    @Operation(summary = "Run triage again, for example after the order status changed")
    public TicketResponse retriage(@PathVariable Long id) {
        return TicketResponse.of(tickets.retriage(id));
    }

    @PostMapping("/{id}/resolve")
    @Operation(summary = "Resolve a ticket; it is added to the knowledge base for future triage")
    public TicketResponse resolve(@PathVariable Long id, @Valid @RequestBody ResolveRequest req) {
        return TicketResponse.of(tickets.resolve(id, req.resolution()));
    }
}
