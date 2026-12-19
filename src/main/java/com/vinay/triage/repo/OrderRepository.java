package com.vinay.triage.repo;

import com.vinay.triage.domain.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {
    Optional<CustomerOrder> findByOrderNumberIgnoreCase(String orderNumber);

    List<CustomerOrder> findByCustomerEmailIgnoreCaseOrderByPlacedOnDesc(String email);
}
