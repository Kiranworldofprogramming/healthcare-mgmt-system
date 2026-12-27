package com.hcms.fs.ms.ai.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.hcms.fs.ms.ai.Caller;
import com.hcms.fs.ms.ai.Caller.Role;
import com.hcms.fs.ms.ai.assistant.AssistantService.Message;
import com.hcms.fs.ms.ai.config.AiModel;
import com.hcms.fs.ms.ai.drug.DrugLabels;
import com.hcms.fs.ms.ai.hospital.HospitalClient;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class DrugToolsTests {

    private final List<ChatRequest> requests = new ArrayList<>();

    /** Asks for a label if it can, and then answers. */
    private final ChatModel ai = new ChatModel() {
        @Override
        public ChatResponse doChat(ChatRequest request) {
            requests.add(request);
            boolean canAsk = requests.size() == 1 && toolNames().contains("drugLabel");
            return ChatResponse.builder().aiMessage(canAsk
                    ? AiMessage.from(ToolExecutionRequest.builder().id("1").name("drugLabel")
                            .arguments("{\"genericName\": \"aspirin\", \"topic\": \"INTERACTIONS\"}").build())
                    : AiMessage.from("Done")).build();
        }
    };

    private List<String> toolNames() {
        return requests.get(0).toolSpecifications().stream().map(ToolSpecification::name).toList();
    }

    @SuppressWarnings("unchecked")
    private String ask(Role role, String url) {
        requests.clear();
        AiModel model = mock(AiModel.class);
        when(model.ask(any())).thenAnswer(call -> call.<Function<ChatModel, Object>>getArgument(0).apply(ai));
        try (var labels = new DrugLabels(url)) {
            return new AssistantService(model, new HospitalClient("", "", "", ""), labels, ZoneId.of("Asia/Kolkata"))
                    .reply(new Caller("someone", "a@example.com", role, "token"), List.of(new Message(true, "Hello")))
                    .text();
        }
    }

    @Test
    void theChatGoesOnWhenLabelsCannotBeReached() {
        assertEquals("Done", ask(Role.ROLE_DOCTOR, "http://localhost:1/mcp"));
        var messages = requests.get(1).messages();
        var result = (ToolExecutionResultMessage) messages.get(messages.size() - 1);
        assertTrue(result.text().contains("do not answer from memory"), result.text());
    }

    @Test
    void onlyStaffHaveTheTool() {
        ask(Role.ROLE_ADMIN, "http://localhost:1/mcp");
        assertTrue(toolNames().containsAll(List.of("drugLabel", "findDoctors", "totalPayments")));
        ask(Role.ROLE_PATIENT, "http://localhost:1/mcp");
        assertFalse(toolNames().contains("drugLabel"));
        ask(Role.ROLE_DOCTOR, "");
        assertFalse(toolNames().contains("drugLabel"));
    }
}
