package com.vinay.triage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vinay.triage.ai.SimilarTicket;
import com.vinay.triage.ai.SupportTools;
import com.vinay.triage.repo.CustomerRepository;
import com.vinay.triage.repo.OrderRepository;
import com.vinay.triage.service.KnowledgeBaseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Full application on the offline profile: H2, keyword engine, in-memory vector store. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("offline")
class ApiIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired KnowledgeBaseService knowledgeBase;
    @Autowired OrderRepository orders;
    @Autowired CustomerRepository customers;

    private String login(String user, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", user, "password", password))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("accessToken").asText();
    }

    @Test
    void endpointsRequireAToken() throws Exception {
        mvc.perform(get("/api/tickets")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"agent\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void agentCanTriageButCannotUseAdminEndpoints() throws Exception {
        String agent = login("agent", "agent-pass-123");

        String created = mvc.perform(post("/api/tickets").header("Authorization", agent)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "subject", "My order has not arrived",
                                "body", "Tracking for my parcel has not moved for days and the package has not arrived.",
                                "customerEmail", "ananya.k@example.com",
                                "orderNumber", "ORD-1002"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TRIAGED"))
                .andExpect(jsonPath("$.category").value("SHIPPING"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andReturn().getResponse().getContentAsString();
        JsonNode ticket = json.readTree(created);
        assertThat(ticket.get("toolsUsed").asText()).contains("getOrderStatus(ORD-1002)");
        assertThat(ticket.get("similarTicketIds").asText()).isNotBlank();
        assertThat(ticket.get("draftReply").asText()).contains("SHIPPED");

        mvc.perform(get("/api/admin/users").header("Authorization", agent)).andExpect(status().isForbidden());

        long id = ticket.get("id").asLong();
        mvc.perform(post("/api/tickets/" + id + "/resolve").header("Authorization", agent)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"Courier delivered after address fix\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    void adminCanManageUsersAndReindex() throws Exception {
        String admin = login("admin", "admin-pass-123");
        mvc.perform(get("/api/admin/users").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username=='agent')].role").value("AGENT"));
        mvc.perform(post("/api/admin/knowledge-base/reindex").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ticketsIndexed").isNumber());
    }

    @Test
    void retrievesSimilarResolvedTickets() {
        List<SimilarTicket> similar = knowledgeBase.findSimilar(
                "UPI payment shows failed but the money was debited from my bank", 3);
        assertThat(similar).hasSize(3);
        assertThat(similar.get(0).subject()).isEqualTo("UPI payment failed but money deducted");
        assertThat(similar.get(0).category()).isEqualTo("BILLING");
    }

    @Test
    void toolsReadLiveOrderAndAccountData() {
        SupportTools tools = new SupportTools(orders, customers);
        assertThat(tools.getOrderStatus("ord-1005")).containsEntry("status", "SHIPPED").containsEntry("carrier", "BlueDart");
        assertThat(tools.getOrderStatus("ORD-9999")).containsEntry("found", false);
        assertThat(tools.getAccountStatus("farah.s@example.com")).containsEntry("accountStatus", "PAST_DUE");
    }

    @Test
    void swaggerDocsArePublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/tickets']").exists());
    }
}
