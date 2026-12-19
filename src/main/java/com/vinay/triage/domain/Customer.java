package com.vinay.triage.domain;

import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "customers")
public class Customer {

    public enum Plan { FREE, PRO, ENTERPRISE }

    public enum AccountStatus { ACTIVE, PAST_DUE, SUSPENDED, CLOSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Plan plan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus accountStatus;

    private LocalDate customerSince;

    protected Customer() {
    }

    public Customer(String email, String name, Plan plan, AccountStatus accountStatus, LocalDate customerSince) {
        this.email = email;
        this.name = name;
        this.plan = plan;
        this.accountStatus = accountStatus;
        this.customerSince = customerSince;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getName() { return name; }
    public Plan getPlan() { return plan; }
    public AccountStatus getAccountStatus() { return accountStatus; }
    public LocalDate getCustomerSince() { return customerSince; }
}
