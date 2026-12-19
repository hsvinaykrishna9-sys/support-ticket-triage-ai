package com.vinay.triage.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "orders")
public class CustomerOrder {

    public enum Status { PLACED, SHIPPED, DELIVERED, CANCELLED, REFUNDED, RETURN_REQUESTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String orderNumber;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amountInr;

    private String carrier;
    private String trackingNumber;
    private LocalDate placedOn;
    private LocalDate expectedDelivery;
    private LocalDate deliveredOn;

    protected CustomerOrder() {
    }

    public CustomerOrder(String orderNumber, Customer customer, Status status, BigDecimal amountInr, String carrier,
                         String trackingNumber, LocalDate placedOn, LocalDate expectedDelivery, LocalDate deliveredOn) {
        this.orderNumber = orderNumber;
        this.customer = customer;
        this.status = status;
        this.amountInr = amountInr;
        this.carrier = carrier;
        this.trackingNumber = trackingNumber;
        this.placedOn = placedOn;
        this.expectedDelivery = expectedDelivery;
        this.deliveredOn = deliveredOn;
    }

    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public Customer getCustomer() { return customer; }
    public Status getStatus() { return status; }
    public BigDecimal getAmountInr() { return amountInr; }
    public String getCarrier() { return carrier; }
    public String getTrackingNumber() { return trackingNumber; }
    public LocalDate getPlacedOn() { return placedOn; }
    public LocalDate getExpectedDelivery() { return expectedDelivery; }
    public LocalDate getDeliveredOn() { return deliveredOn; }
}
