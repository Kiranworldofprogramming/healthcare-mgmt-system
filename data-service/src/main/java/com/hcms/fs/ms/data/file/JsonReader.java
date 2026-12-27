package com.hcms.fs.ms.data.file;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads JSON, and JSON Lines, which has one record on each line. */
final class JsonReader {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            // Otherwise the last one would win without a word.
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            // Keeps 499.50 exact.
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    private JsonReader() {
    }

    static List<DataFile> read(byte[] content, Clock clock) throws JsonProcessingException {
        return RecordTree.read(plain(MAPPER.readTree(Format.text(content))), clock);
    }

    static List<DataFile> readLines(byte[] content, Clock clock) {
        var file = new DataFile("records", clock);
        List<String> lines = Format.text(content).lines().toList();
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            String place = "Line " + (i + 1);
            try {
                RecordTree.add(file, place, plain(MAPPER.readTree(lines.get(i))));
            } catch (JsonProcessingException e) {
                throw new BadFileException(place + " is not valid JSON: " + e.getOriginalMessage());
            }
        }
        return List.of(file);
    }

    private static Object plain(JsonNode node) {
        if (node.isObject()) {
            Map<String, Object> map = new LinkedHashMap<>();
            node.properties().forEach(e -> map.put(e.getKey(), plain(e.getValue())));
            return map;
        }
        if (node.isArray()) {
            List<Object> list = new ArrayList<>();
            node.forEach(item -> list.add(plain(item)));
            return list;
        }
        if (node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isNumber()) {
            BigDecimal number = node.decimalValue();
            // Written out in full, 1e999999999 would fill the memory.
            return Math.abs((long) number.scale()) > 50 ? number.toString() : number.toPlainString();
        }
        return node.asText();
    }
}
