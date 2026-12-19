package com.vinay.triage.repo;

import com.vinay.triage.domain.Ticket;
import com.vinay.triage.domain.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    List<Ticket> findByStatus(TicketStatus status);

    long countByStatus(TicketStatus status);

    Page<Ticket> findByStatus(TicketStatus status, Pageable pageable);
}
