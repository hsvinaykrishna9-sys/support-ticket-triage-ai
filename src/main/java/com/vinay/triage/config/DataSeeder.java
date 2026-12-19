package com.vinay.triage.config;

import com.vinay.triage.domain.AppUser;
import com.vinay.triage.domain.Customer;
import com.vinay.triage.domain.Customer.AccountStatus;
import com.vinay.triage.domain.Customer.Plan;
import com.vinay.triage.domain.CustomerOrder;
import com.vinay.triage.domain.CustomerOrder.Status;
import com.vinay.triage.domain.Role;
import com.vinay.triage.repo.AppUserRepository;
import com.vinay.triage.repo.CustomerRepository;
import com.vinay.triage.repo.OrderRepository;
import com.vinay.triage.service.KnowledgeBaseService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Seeds synthetic customers, orders, demo users and the resolved-ticket knowledge base on first start. */
@Component
public class DataSeeder implements ApplicationRunner {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DataSeeder.class);

    private final CustomerRepository customers;
    private final OrderRepository orders;
    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final KnowledgeBaseService knowledgeBase;
    private final String agentPassword;
    private final String adminPassword;

    public DataSeeder(CustomerRepository customers, OrderRepository orders, AppUserRepository users,
                      PasswordEncoder encoder, KnowledgeBaseService knowledgeBase,
                      @Value("${app.seed.agent-password}") String agentPassword,
                      @Value("${app.seed.admin-password}") String adminPassword) {
        this.customers = customers;
        this.orders = orders;
        this.users = users;
        this.encoder = encoder;
        this.knowledgeBase = knowledgeBase;
        this.agentPassword = agentPassword;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (users.count() == 0) {
            users.save(new AppUser("agent", encoder.encode(agentPassword), Role.AGENT));
            users.save(new AppUser("admin", encoder.encode(adminPassword), Role.ADMIN));
        }
        if (customers.count() == 0) {
            seedCustomersAndOrders();
        }
        try {
            knowledgeBase.seedIfEmpty();
        } catch (RuntimeException ex) {
            // e.g. the embedding API is unreachable or the key is wrong: start anyway, an admin can
            // load the knowledge base later with POST /api/admin/knowledge-base/reindex.
            log.warn("Could not seed the knowledge base: {}", ex.getMessage());
        }
    }

    private void seedCustomersAndOrders() {
        LocalDate today = LocalDate.now();
        Customer ananya = customers.save(new Customer("ananya.k@example.com", "Ananya Kulkarni", Plan.PRO, AccountStatus.ACTIVE, LocalDate.of(2023, 5, 2)));
        Customer rahul = customers.save(new Customer("rahul.verma@example.com", "Rahul Verma", Plan.FREE, AccountStatus.ACTIVE, LocalDate.of(2025, 1, 14)));
        Customer zenith = customers.save(new Customer("ops@zenithretail.example.com", "Zenith Retail (Ops)", Plan.ENTERPRISE, AccountStatus.ACTIVE, LocalDate.of(2022, 8, 30)));
        Customer farah = customers.save(new Customer("farah.s@example.com", "Farah Siddiqui", Plan.PRO, AccountStatus.PAST_DUE, LocalDate.of(2024, 3, 9)));
        Customer arjun = customers.save(new Customer("arjun.n@example.com", "Arjun Nair", Plan.FREE, AccountStatus.SUSPENDED, LocalDate.of(2025, 7, 21)));

        orders.save(new CustomerOrder("ORD-1001", ananya, Status.DELIVERED, new BigDecimal("2499.00"), "BlueDart", "BD77812", today.minusDays(20), today.minusDays(15), today.minusDays(16)));
        orders.save(new CustomerOrder("ORD-1002", ananya, Status.SHIPPED, new BigDecimal("1299.00"), "Delhivery", "DLV55120", today.minusDays(9), today.minusDays(3), null));
        orders.save(new CustomerOrder("ORD-1003", rahul, Status.PLACED, new BigDecimal("899.00"), null, null, today.minusDays(1), today.plusDays(4), null));
        orders.save(new CustomerOrder("ORD-1004", rahul, Status.REFUNDED, new BigDecimal("3499.00"), "Ekart", "EK90211", today.minusDays(30), today.minusDays(25), today.minusDays(24)));
        orders.save(new CustomerOrder("ORD-1005", zenith, Status.SHIPPED, new BigDecimal("184500.00"), "BlueDart", "BD80001", today.minusDays(6), today.plusDays(1), null));
        orders.save(new CustomerOrder("ORD-1006", farah, Status.RETURN_REQUESTED, new BigDecimal("5999.00"), "Delhivery", "DLV60002", today.minusDays(14), today.minusDays(9), today.minusDays(10)));
        orders.save(new CustomerOrder("ORD-1007", arjun, Status.CANCELLED, new BigDecimal("749.00"), null, null, today.minusDays(5), today.minusDays(1), null));
    }
}
