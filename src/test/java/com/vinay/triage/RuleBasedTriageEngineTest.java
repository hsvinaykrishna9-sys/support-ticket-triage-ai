package com.vinay.triage;

import com.vinay.triage.ai.RuleBasedTriageEngine;
import com.vinay.triage.ai.SupportTools;
import com.vinay.triage.ai.TriageDecision;
import com.vinay.triage.domain.Category;
import com.vinay.triage.domain.Priority;
import com.vinay.triage.domain.Ticket;
import com.vinay.triage.repo.CustomerRepository;
import com.vinay.triage.repo.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RuleBasedTriageEngineTest {

    private final RuleBasedTriageEngine engine = new RuleBasedTriageEngine();

    private SupportTools tools() {
        OrderRepository orders = mock(OrderRepository.class);
        CustomerRepository customers = mock(CustomerRepository.class);
        when(orders.findByOrderNumberIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(customers.findByEmailIgnoreCase(anyString())).thenReturn(Optional.empty());
        return new SupportTools(orders, customers);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Charged twice|My card was charged twice for one order|BILLING|HIGH",
            "Where is my parcel|Tracking has not moved and the package has not arrived|SHIPPING|HIGH",
            "Refund please|I returned the item, when do I get my refund?|REFUND|MEDIUM",
            "Someone hacked me|There is an unauthorized order on my account|ACCOUNT|URGENT",
            "How do I change my password|Question about the login page|ACCOUNT|LOW",
    })
    void classifiesAndPrioritises(String subject, String body, Category category, Priority priority) {
        TriageDecision d = engine.triage(new Ticket(subject, body, "x@example.com", null, "t"), List.of(), tools());
        assertThat(d.category()).isEqualTo(category);
        assertThat(d.priority()).isEqualTo(priority);
        assertThat(d.draftReply()).contains("ShopSphere Support");
    }

    @Test
    void callsTheAccountToolEveryTimeAndTheOrderToolWhenAnOrderIsGiven() {
        SupportTools tools = tools();
        engine.triage(new Ticket("Late order", "Order is late", "x@example.com", "ORD-1", "t"), List.of(), tools);
        assertThat(tools.calls()).containsExactly("getOrderStatus(ORD-1)", "getAccountStatus(x@example.com)");
    }
}
