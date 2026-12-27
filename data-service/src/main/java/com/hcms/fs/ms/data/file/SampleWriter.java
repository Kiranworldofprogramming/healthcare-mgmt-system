package com.hcms.fs.ms.data.file;

import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import org.apache.commons.csv.CSVFormat;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/** Turns a sample CSV file into the other formats, so that only one copy has to be kept. */
public final class SampleWriter {

    private SampleWriter() {
    }

    /** @param name such as doctors */
    public static byte[] write(Format format, String name, byte[] csv) throws IOException {
        if (format == Format.CSV) {
            return csv;
        }
        List<List<String>> table = new ArrayList<>();
        try (var parser = CSVFormat.DEFAULT.parse(new StringReader(Format.text(csv)))) {
            parser.forEach(record -> table.add(record.toList()));
        }
        List<String> columns = table.get(0);
        List<List<String>> rows = table.subList(1, table.size());
        return switch (format) {
            case EXCEL -> excel(name, table);
            case TSV -> bytes(CSVFormat.DEFAULT.builder().setDelimiter('\t').get(), table);
            case JSON -> JsonMapper.builder().build().writerWithDefaultPrettyPrinter()
                    .writeValueAsBytes(records(columns, rows));
            case JSON_LINES -> {
                var lines = new StringBuilder();
                for (var record : records(columns, rows)) {
                    lines.append(JsonMapper.builder().build().writeValueAsString(record)).append('\n');
                }
                yield utf8(lines.toString());
            }
            case YAML -> {
                var options = new DumperOptions();
                options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
                options.setSplitLines(false);
                yield utf8(new Yaml(options).dump(records(columns, rows)));
            }
            case MARKDOWN -> {
                List<List<String>> lines = new ArrayList<>(table);
                lines.add(1, Collections.nCopies(columns.size(), "---"));
                yield utf8("# " + name + "\n\n" + lines.stream()
                        .map(row -> row.stream().map(v -> v.replace("\\", "\\\\").replace("|", "\\|"))
                                .collect(Collectors.joining(" | ", "| ", " |\n")))
                        .collect(Collectors.joining()));
            }
            case XML -> xml(name, records(columns, rows));
            case CSV -> csv;
        };
    }

    /** Leaves blank values out, and writes numbers as numbers. */
    private static List<Map<String, Object>> records(List<String> columns, List<List<String>> rows) {
        List<Map<String, Object>> records = new ArrayList<>();
        for (List<String> row : rows) {
            Map<String, Object> record = new LinkedHashMap<>();
            for (int i = 0; i < columns.size(); i++) {
                if (!row.get(i).isEmpty()) {
                    record.put(columns.get(i), value(row.get(i)));
                }
            }
            records.add(record);
        }
        return records;
    }

    private static Object value(String text) {
        if (!isNumber(text)) {
            return text;
        }
        // YAML would write a whole BigDecimal as 18.0.
        return text.contains(".") ? new BigDecimal(text) : (Object) Long.valueOf(text);
    }

    private static boolean isNumber(String value) {
        return value.matches("(0|[1-9]\\d{0,8})(\\.\\d+)?");
    }

    private static byte[] excel(String name, List<List<String>> table) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet(name);
            for (int r = 0; r < table.size(); r++) {
                var row = sheet.createRow(r);
                for (int c = 0; c < table.get(r).size(); c++) {
                    String value = table.get(r).get(c);
                    if (isNumber(value)) {
                        row.createCell(c).setCellValue(Double.parseDouble(value));
                    } else if (!value.isEmpty()) {
                        row.createCell(c).setCellValue(value);
                    }
                }
            }
            for (int c = 0; c < table.get(0).size(); c++) {
                int longest = 0;
                for (List<String> row : table) {
                    longest = Math.max(longest, row.get(c).length());
                }
                // In 256ths of a character.
                sheet.setColumnWidth(c, Math.min(longest + 3, 60) * 256);
            }
            sheet.createFreezePane(0, 1);
            workbook.write(bytes);
        }
        return bytes.toByteArray();
    }

    private static byte[] xml(String name, List<Map<String, Object>> records) throws IOException {
        // "stock" has no plural to shorten.
        String single = name.endsWith("s") ? name.substring(0, name.length() - 1) : "batch";
        var bytes = new ByteArrayOutputStream();
        try {
            var xml = XMLOutputFactory.newFactory().createXMLStreamWriter(bytes, "UTF-8");
            xml.writeStartDocument("UTF-8", "1.0");
            xml.writeCharacters("\n");
            xml.writeStartElement(name);
            for (var record : records) {
                xml.writeCharacters("\n  ");
                xml.writeStartElement(single);
                for (var value : record.entrySet()) {
                    xml.writeCharacters("\n    ");
                    xml.writeStartElement(value.getKey());
                    xml.writeCharacters(String.valueOf(value.getValue()));
                    xml.writeEndElement();
                }
                xml.writeCharacters("\n  ");
                xml.writeEndElement();
            }
            xml.writeCharacters("\n");
            xml.writeEndElement();
            xml.writeEndDocument();
            xml.close();
        } catch (XMLStreamException e) {
            throw new IOException(e);
        }
        return bytes.toByteArray();
    }

    private static byte[] bytes(CSVFormat format, List<List<String>> table) throws IOException {
        var text = new StringBuilder();
        try (var printer = format.print(text)) {
            printer.printRecords(table);
        }
        return utf8(text.toString());
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }
}
