package com.hcms.fs.ms.ai.drug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hcms.fs.ms.ai.drug.DrugLabels.Topic;
import com.hcms.fs.ms.ai.drug.DrugLabels.UnavailableException;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.service.tool.ToolExecutionResult;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

class DrugLabelsTests {

    private final McpClient client = mock(McpClient.class);
    private final List<String> calls = new ArrayList<>();
    private int connections;
    private final DrugLabels labels = new DrugLabels(() -> {
        connections++;
        return client;
    });

    private void answer(String... results) {
        var left = new ArrayList<>(List.of(results));
        when(client.executeTool(any(ToolExecutionRequest.class))).thenAnswer(call -> {
            calls.add(call.<ToolExecutionRequest>getArgument(0).arguments());
            return ToolExecutionResult.builder().resultText("{\"results\": [" + left.remove(0) + "]}").build();
        });
    }

    private static String candidate(String id, String type, String date, String substances) {
        return """
                {"set_id": "%s", "effective_time": "%s", "openfda": {"product_type": ["%s"], "substance_name": %s}}"""
                .formatted(id, date, type, substances);
    }

    @Test
    void picksTheNewestPrescriptionLabelWithTheFewestIngredients() {
        answer(String.join(",",
                candidate("combination", "HUMAN PRESCRIPTION DRUG", "20261220", "[\"SITAGLIPTIN\", \"METFORMIN\"]"),
                "{\"set_id\": \"unknown\", \"effective_time\": \"20261221\"}",
                candidate("otc", "HUMAN OTC DRUG", "20261219", "[\"METFORMIN\"]"),
                candidate("old", "HUMAN PRESCRIPTION DRUG", "20200101", "[\"METFORMIN\"]"),
                candidate("best", "HUMAN PRESCRIPTION DRUG", "20261218", "[\"METFORMIN\"]")), """
                {"set_id": "best", "effective_time": "20261218", "drug_interactions": ["7 One", "Two"],
                "openfda": {"generic_name": ["METFORMIN"], "manufacturer_name": ["Maker"],
                "substance_name": ["METFORMIN"]}}""");
        var label = labels.find("metformin", Topic.INTERACTIONS).orElseThrow();
        assertTrue(calls.get(1).contains("set_id:\\\"best\\\""), calls.get(1));
        assertEquals("2026-12-18", label.updated());
        assertEquals("{drug interactions=7 One\nTwo}", label.sections().toString());
        assertFalse(label.cut());
        assertTrue(label.source().endsWith("setid=best"));
    }

    @Test
    void sendsOnlyPlainWords() {
        answer("");
        assertTrue(labels.find("amoxicillin and \"clavulanate\") OR x:*", Topic.USES).isEmpty());
        assertTrue(calls.get(0).contains("openfda.generic_name:\\\"amoxicillin\\\" AND "
                + "openfda.generic_name:\\\"clavulanate\\\" AND openfda.generic_name:\\\"OR\\\" AND "
                + "openfda.generic_name:\\\"x\\\""), calls.get(0));
        assertTrue(labels.find("\"*\"", Topic.USES).isEmpty());
        assertEquals(1, calls.size());
    }

    @Test
    void saysWhenTextIsCut() {
        answer(candidate("a", "HUMAN OTC DRUG", "20261219", "[\"X\"]"),
                "{\"set_id\": \"a\", \"purpose\": [\"" + "x".repeat(30_000) + "\"]}");
        var label = labels.find("x", Topic.USES).orElseThrow();
        assertTrue(label.cut());
        assertEquals(24_000, label.sections().get("purpose").length());
    }

    @Test
    void connectsAgainAfterAFailure() throws Exception {
        when(client.executeTool(any(ToolExecutionRequest.class)))
                .thenThrow(new RuntimeException("gone"))
                .thenReturn(ToolExecutionResult.builder().isError(true).resultText("timeout").build())
                .thenReturn(ToolExecutionResult.builder().resultText("{\"results\": []}").build());
        assertThrows(UnavailableException.class, () -> labels.find("aspirin", Topic.USES));
        verify(client).close();
        assertThrows(UnavailableException.class, () -> labels.find("aspirin", Topic.USES));
        assertTrue(labels.find("aspirin", Topic.USES).isEmpty());
        assertEquals(3, connections);
    }

    @Test
    void failsClearlyWithoutAServer() {
        try (var none = new DrugLabels("http://localhost:1/mcp")) {
            assertThrows(UnavailableException.class, () -> none.find("aspirin", Topic.USES));
        }
        assertFalse(new DrugLabels("").isOn());
    }

    /** Set TEST_DRUG_INFO_URL to a running openFDA MCP server to run this. It needs the internet. */
    @Test
    @EnabledIfEnvironmentVariable(named = "TEST_DRUG_INFO_URL", matches = ".+")
    void readsRealLabels() {
        try (var real = new DrugLabels(System.getenv("TEST_DRUG_INFO_URL"))) {
            var warfarin = real.find("warfarin", Topic.INTERACTIONS).orElseThrow();
            assertTrue(warfarin.sections().get("drug interactions").toLowerCase().contains("aspirin"));
            assertEquals(1, real.find("metformin", Topic.WARNINGS).orElseThrow().activeIngredients().size());
            assertEquals(2, real.find("amoxicillin and clavulanate", Topic.SIDE_EFFECTS).orElseThrow()
                    .activeIngredients().size());
            assertFalse(real.find("aspirin", Topic.INTERACTIONS).orElseThrow().sections().isEmpty());
            assertTrue(real.find("nosuchdrug", Topic.USES).isEmpty());
        }
    }
}
