package com.hcms.fs.ms.ai.drug;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.http.StreamableHttpMcpTransport;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Looks up official US drug labels through the openFDA MCP server. The server has many more tools, but this
 * is the only place that calls it, so nothing but the name of a medicine ever leaves the hospital.
 */
public class DrugLabels implements AutoCloseable {

    /** What to read from a label. Prescription and over-the-counter labels name their sections differently. */
    public enum Topic {
        USES("indications_and_usage", "purpose"),
        WARNINGS("boxed_warning", "contraindications", "warnings_and_cautions", "warnings", "precautions",
                "do_not_use", "ask_doctor", "ask_doctor_or_pharmacist", "stop_use", "pregnancy",
                "pregnancy_or_breast_feeding"),
        SIDE_EFFECTS("boxed_warning", "adverse_reactions", "warnings", "stop_use"),
        INTERACTIONS("boxed_warning", "drug_interactions", "contraindications", "precautions", "warnings",
                "do_not_use", "ask_doctor_or_pharmacist");

        private final List<String> sections;

        Topic(String... sections) {
            this.sections = List.of(sections);
        }
    }

    /**
     * @param updated  the label's date, such as 2026-12-18
     * @param sections the text of each section that the label has, by its name
     * @param cut      the text was too long, so the end is missing
     */
    public record Label(
            String medicine, List<String> activeIngredients, String manufacturer, String updated, String source,
            Map<String, String> sections, boolean cut) {
    }

    /** The server, or openFDA behind it, did not answer. */
    public static class UnavailableException extends RuntimeException {

        UnavailableException(Throwable cause) {
            super(cause);
        }
    }

    private static final Logger logger = LoggerFactory.getLogger(DrugLabels.class);
    private static final String TOOL = "openfda_get_drug_label";
    private static final String SOURCE = "https://dailymed.nlm.nih.gov/dailymed/drugInfo.cfm?setid=";
    private static final int MOST_WORDS = 6;
    private static final int CANDIDATES = 100;
    private static final int MOST_TEXT = 24_000;

    private final ObjectMapper mapper = new ObjectMapper();
    private final Supplier<McpClient> connect;
    private McpClient client;

    /** @param url of the MCP server, or empty to leave this off */
    public DrugLabels(String url) {
        this(url.isBlank() ? null : () -> connect(url));
    }

    DrugLabels(Supplier<McpClient> connect) {
        this.connect = connect;
    }

    public boolean isOn() {
        return connect != null;
    }

    /**
     * Finds the label that fits best. Only searches generic names: the same brand name can be a different
     * medicine in another country.
     */
    public Optional<Label> find(String genericName, Topic topic) {
        // Leaves nothing that could change the meaning of the search.
        List<String> words = Arrays.stream(genericName.replaceAll("[^A-Za-z0-9-]", " ").trim().split("\\s+"))
                .filter(word -> !word.isEmpty() && !word.equalsIgnoreCase("and"))
                .limit(MOST_WORDS)
                .toList();
        if (words.isEmpty()) {
            return Optional.empty();
        }
        String search = words.stream()
                .map(word -> "openfda.generic_name:\"" + word + "\"")
                .collect(Collectors.joining(" AND "));
        // Asking for no more than the id keeps out the text of a hundred labels.
        JsonNode candidates = call(search, CANDIDATES, List.of("set_id"));
        // "metformin" also finds its combinations with other medicines, so take the fewest ingredients.
        return StreamSupport.stream(candidates.spliterator(), false)
                .min(Comparator.comparingInt(DrugLabels::ingredientCount)
                        .thenComparing(label -> !first(label, "product_type").contains("PRESCRIPTION"))
                        .thenComparing(label -> label.path("effective_time").asText(), Comparator.reverseOrder()))
                .map(best -> read(best.path("set_id").asText(), topic));
    }

    private Label read(String setId, Topic topic) {
        JsonNode label = call("set_id:\"" + setId + "\"", 1, topic.sections).path(0);
        if (label.isMissingNode()) {
            throw new UnavailableException(new IOException("The label that was just found is missing"));
        }
        Map<String, String> sections = new LinkedHashMap<>();
        int left = MOST_TEXT;
        boolean cut = false;
        for (String section : topic.sections) {
            String text = String.join("\n", texts(label.path(section))).trim();
            if (text.isEmpty()) {
                continue;
            }
            if (text.length() > left) {
                text = text.substring(0, left);
                cut = true;
            }
            left -= text.length();
            sections.put(section.replace('_', ' '), text);
        }
        String date = label.path("effective_time").asText();
        return new Label(
                first(label, "generic_name"), texts(label.path("openfda").path("substance_name")),
                first(label, "manufacturer_name"),
                date.matches("\\d{8}") ? date.replaceFirst("(....)(..)(..)", "$1-$2-$3") : "unknown",
                SOURCE + setId, sections, cut);
    }

    private JsonNode call(String search, int limit, List<String> sections) {
        McpClient connected = null;
        try {
            connected = client();
            var result = connected.executeTool(ToolExecutionRequest.builder()
                    .name(TOOL)
                    .arguments(mapper.writeValueAsString(
                            Map.of("search", search, "limit", limit, "sections", sections)))
                    .build());
            JsonNode labels = result.isError()
                    ? mapper.missingNode()
                    : mapper.readTree(result.resultText()).path("results");
            if (!labels.isArray()) {
                throw new IOException("The server did not answer with labels");
            }
            return labels;
        } catch (IOException | RuntimeException e) {
            logger.error("Drug label lookup failed: {}", e.toString());
            disconnect(connected);
            throw new UnavailableException(e);
        }
    }

    /** Connects when first needed, so ai-service starts and works without the server. */
    private synchronized McpClient client() {
        if (client == null) {
            client = connect.get();
        }
        return client;
    }

    /** The next lookup connects again. */
    private synchronized void disconnect(McpClient failed) {
        if (failed != null && failed == client) {
            client = null;
            try {
                failed.close();
            } catch (Exception e) {
                logger.warn("Could not close the connection to the drug label server: {}", e.toString());
            }
        }
    }

    @Override
    public synchronized void close() {
        disconnect(client);
    }

    private static McpClient connect(String url) {
        return DefaultMcpClient.builder()
                .transport(StreamableHttpMcpTransport.builder().url(url).build())
                .key("drug-info")
                .clientName("hospital-assistant")
                .initializationTimeout(Duration.ofSeconds(5))
                .toolExecutionTimeout(Duration.ofSeconds(15))
                .autoHealthCheck(false)
                .subscribeToToolListChanges(false)
                .subscribeToPromptListChanges(false)
                .subscribeToResourceListChanges(false)
                .logHandler(message -> { })
                .build();
    }

    private static int ingredientCount(JsonNode label) {
        int count = label.path("openfda").path("substance_name").size();
        return count == 0 ? Integer.MAX_VALUE : count;
    }

    private static String first(JsonNode label, String field) {
        return label.path("openfda").path(field).path(0).asText();
    }

    private static List<String> texts(JsonNode items) {
        List<String> texts = new ArrayList<>();
        items.forEach(item -> texts.add(item.asText()));
        return texts;
    }
}
