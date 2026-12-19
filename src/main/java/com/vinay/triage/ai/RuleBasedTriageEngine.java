package com.vinay.triage.ai;

import com.vinay.triage.domain.Category;
import com.vinay.triage.domain.Priority;
import com.vinay.triage.domain.Ticket;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Keyword-based fallback used when no LLM key is configured (offline demo, tests).
 * It follows the same contract as the LLM engine, including calling the tools.
 */
@Component
@ConditionalOnProperty(name = "triage.engine", havingValue = "rules")
public class RuleBasedTriageEngine implements TriageEngine {

    private static final Map<Category, List<String>> KEYWORDS = new LinkedHashMap<>();

    static {
        KEYWORDS.put(Category.REFUND, List.of("refund", "money back", "return", "chargeback", "reimburse"));
        KEYWORDS.put(Category.BILLING, List.of("charged", "invoice", "payment", "billing", "bill", "card declined",
                "double charge", "twice", "upi", "gst"));
        KEYWORDS.put(Category.SHIPPING, List.of("delivery", "delivered", "shipped", "tracking", "courier", "package",
                "parcel", "not arrived", "delayed", "shipping"));
        KEYWORDS.put(Category.ACCOUNT, List.of("login", "log in", "password", "locked", "account", "otp", "2fa",
                "suspended", "email change"));
        KEYWORDS.put(Category.TECHNICAL, List.of("error", "bug", "crash", "not loading", "app", "website",
                "500", "slow", "blank page"));
    }

    private static final List<String> URGENT = List.of("fraud", "unauthorized", "unauthorised", "hacked",
            "security", "stolen", "did not make this");
    private static final List<String> HIGH = List.of("charged twice", "double charge", "locked out", "lost",
            "still not", "overdue", "urgent", "asap", "not arrived");
    private static final List<String> LOW = List.of("how do i", "how can i", "question", "feature request",
            "suggestion", "feedback");

    @Override
    public TriageDecision triage(Ticket ticket, List<SimilarTicket> similarTickets, SupportTools tools) {
        String text = ticket.searchText().toLowerCase(Locale.ROOT);
        Category category = classify(text, similarTickets);
        Priority priority = prioritise(text);

        String facts = "";
        if (ticket.getOrderNumber() != null && !ticket.getOrderNumber().isBlank()) {
            Map<String, Object> order = tools.getOrderStatus(ticket.getOrderNumber());
            if (Boolean.TRUE.equals(order.get("found"))) {
                facts = " Order %s is currently %s.".formatted(order.get("orderNumber"), order.get("status"));
            }
        }
        Map<String, Object> account = tools.getAccountStatus(ticket.getCustomerEmail());
        if ("ENTERPRISE".equals(account.get("plan")) && priority.ordinal() < Priority.URGENT.ordinal()) {
            priority = Priority.values()[priority.ordinal() + 1];
        }

        String reasoning = "Keyword rules matched %s; priority %s.%s".formatted(category, priority, facts);
        String reply = """
                Hi,

                Thanks for reaching out about "%s". We have logged it with our %s team.%s
                We will get back to you with an update shortly.

                ShopSphere Support""".formatted(ticket.getSubject(), category.name().toLowerCase(Locale.ROOT), facts);
        return new TriageDecision(category, priority, reasoning, reply);
    }

    static Category classify(String text, List<SimilarTicket> similar) {
        Map<Category, Long> scores = new EnumMap<>(Category.class);
        KEYWORDS.forEach((cat, words) -> scores.put(cat, words.stream().filter(text::contains).count()));
        return scores.entrySet().stream()
                .filter(e -> e.getValue() > 0)
                .max(Map.Entry.<Category, Long>comparingByValue())
                .map(Map.Entry::getKey)
                .orElseGet(() -> majorityCategory(similar));
    }

    private static Category majorityCategory(List<SimilarTicket> similar) {
        return similar.stream()
                .collect(Collectors.groupingBy(SimilarTicket::category, Collectors.counting()))
                .entrySet().stream()
                .max(Comparator.comparing(Map.Entry::getValue))
                .map(e -> Category.valueOf(e.getKey()))
                .orElse(Category.OTHER);
    }

    static Priority prioritise(String text) {
        Function<List<String>, Boolean> any = words -> words.stream().anyMatch(text::contains);
        if (any.apply(URGENT)) return Priority.URGENT;
        if (any.apply(HIGH)) return Priority.HIGH;
        if (any.apply(LOW)) return Priority.LOW;
        return Priority.MEDIUM;
    }

    @Override
    public String name() {
        return "rules";
    }
}
