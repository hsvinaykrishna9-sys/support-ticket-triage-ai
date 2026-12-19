package com.vinay.triage;

import com.vinay.triage.ai.LlmTriageEngine;
import com.vinay.triage.ai.SimilarTicket;
import com.vinay.triage.ai.SupportTools;
import com.vinay.triage.ai.TriageDecision;
import com.vinay.triage.domain.Category;
import com.vinay.triage.domain.Priority;
import com.vinay.triage.domain.Ticket;
import com.vinay.triage.repo.CustomerRepository;
import com.vinay.triage.repo.OrderRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Checks the Spring AI wiring (prompt, RAG context, tools, structured output) with a mocked model. */
class LlmTriageEngineTest {

    @Test
    void sendsSimilarTicketsAndToolsAndParsesStructuredOutput() {
        ChatModel model = mock(ChatModel.class);
        when(model.getDefaultOptions()).thenReturn(ToolCallingChatOptions.builder().build());
        String json = """
                {"category":"SHIPPING","priority":"HIGH",
                 "reasoning":"ORD-1002 is SHIPPED and past its expected delivery date.",
                 "draftReply":"Hi Ananya, your order ORD-1002 is with Delhivery... ShopSphere Support"}
                """;
        when(model.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(json)))));

        LlmTriageEngine engine = new LlmTriageEngine(ChatClient.builder(model));
        Ticket ticket = new Ticket("Order late", "My order has not arrived", "ananya.k@example.com", "ORD-1002", "agent");
        List<SimilarTicket> similar = List.of(new SimilarTicket(7L, "Order not delivered yet", "SHIPPING", "HIGH",
                "Courier held parcel at hub", 0.91));
        SupportTools tools = new SupportTools(mock(OrderRepository.class), mock(CustomerRepository.class));

        TriageDecision decision = engine.triage(ticket, similar, tools);

        assertThat(decision.category()).isEqualTo(Category.SHIPPING);
        assertThat(decision.priority()).isEqualTo(Priority.HIGH);

        ArgumentCaptor<Prompt> prompt = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(prompt.capture());
        String sent = prompt.getValue().getContents();
        assertThat(sent).contains("ORD-1002").contains("#7 [SHIPPING/HIGH] Order not delivered yet")
                .contains("getOrderStatus");
        ToolCallingChatOptions options = (ToolCallingChatOptions) prompt.getValue().getOptions();
        assertThat(options.getToolCallbacks()).extracting(cb -> cb.getToolDefinition().name())
                .containsExactlyInAnyOrder("getOrderStatus", "getAccountStatus");
    }
}
