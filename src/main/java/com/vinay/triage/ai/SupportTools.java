package com.vinay.triage.ai;

import com.vinay.triage.domain.Customer;
import com.vinay.triage.domain.CustomerOrder;
import com.vinay.triage.repo.CustomerRepository;
import com.vinay.triage.repo.OrderRepository;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Functions the model can call to read live order and account data instead of guessing.
 * One instance is created per triage so the calls made for that ticket can be recorded.
 */
public class SupportTools {

    private final OrderRepository orders;
    private final CustomerRepository customers;
    private final List<String> calls = Collections.synchronizedList(new ArrayList<>());

    public SupportTools(OrderRepository orders, CustomerRepository customers) {
        this.orders = orders;
        this.customers = customers;
    }

    @Tool(description = "Get the live status of an order: status, amount, carrier, tracking number, "
            + "placed date, expected delivery and delivered date. Use whenever the ticket mentions an order.")
    public Map<String, Object> getOrderStatus(
            @ToolParam(description = "Order number, for example ORD-1042") String orderNumber) {
        calls.add("getOrderStatus(" + orderNumber + ")");
        return orders.findByOrderNumberIgnoreCase(orderNumber.trim())
                .map(SupportTools::orderView)
                .orElseGet(() -> Map.of("found", false, "orderNumber", orderNumber));
    }

    @Tool(description = "Get the live account status of a customer by email: plan, account status, "
            + "customer since, and their five most recent orders.")
    public Map<String, Object> getAccountStatus(
            @ToolParam(description = "Customer email address") String customerEmail) {
        calls.add("getAccountStatus(" + customerEmail + ")");
        return customers.findByEmailIgnoreCase(customerEmail.trim())
                .map(this::accountView)
                .orElseGet(() -> Map.of("found", false, "email", customerEmail));
    }

    private Map<String, Object> accountView(Customer c) {
        List<Map<String, Object>> recent = orders.findByCustomerEmailIgnoreCaseOrderByPlacedOnDesc(c.getEmail())
                .stream().limit(5).map(SupportTools::orderView).toList();
        return Map.of(
                "found", true,
                "name", c.getName(),
                "plan", c.getPlan().name(),
                "accountStatus", c.getAccountStatus().name(),
                "customerSince", String.valueOf(c.getCustomerSince()),
                "recentOrders", recent);
    }

    private static Map<String, Object> orderView(CustomerOrder o) {
        return Map.of(
                "found", true,
                "orderNumber", o.getOrderNumber(),
                "status", o.getStatus().name(),
                "amountInr", o.getAmountInr(),
                "carrier", String.valueOf(o.getCarrier()),
                "trackingNumber", String.valueOf(o.getTrackingNumber()),
                "placedOn", String.valueOf(o.getPlacedOn()),
                "expectedDelivery", String.valueOf(o.getExpectedDelivery()),
                "deliveredOn", String.valueOf(o.getDeliveredOn()));
    }

    public List<String> calls() {
        return List.copyOf(calls);
    }
}
