package com.hcms.fs.ms.data.file;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.yaml.snakeyaml.error.MarkedYAMLException;

/** The kinds of file that can be uploaded, told apart by the end of the name. */
public enum Format {
    EXCEL("Excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ExcelReader::read,
            "xlsx", "xls"),
    CSV("CSV", "text/csv", (content, clock) -> DelimitedReader.read(content, ',', clock), "csv"),
    TSV("TSV", "text/tab-separated-values", (content, clock) -> DelimitedReader.read(content, '\t', clock),
            "tsv", "tab"),
    JSON("JSON", "application/json", JsonReader::read, "json"),
    JSON_LINES("JSON Lines", "application/x-ndjson", JsonReader::readLines, "jsonl", "ndjson"),
    YAML("YAML", "application/yaml", YamlReader::read, "yaml", "yml"),
    MARKDOWN("Markdown", "text/markdown", MarkdownReader::read, "md", "markdown"),
    XML("XML", "application/xml", XmlReader::read, "xml");

    interface Reader {
        List<DataFile> read(byte[] content, Clock clock) throws Exception;
    }

    private final String label;
    private final String mediaType;
    private final Reader reader;
    private final List<String> extensions;

    Format(String label, String mediaType, Reader reader, String... extensions) {
        this.label = label;
        this.mediaType = mediaType;
        this.reader = reader;
        this.extensions = List.of(extensions);
    }

    public String mediaType() {
        return mediaType;
    }

    public String extension() {
        return extensions.get(0);
    }

    /** Reads every table in a file. There is always at least one. */
    public static List<DataFile> read(String fileName, byte[] content, Clock clock) {
        Format format = of(fileName);
        List<DataFile> tables;
        try {
            tables = format.reader.read(content, clock);
        } catch (BadFileException e) {
            throw e;
        } catch (Exception e) {
            // Each library has its own exceptions.
            String reason = e.getMessage() == null ? "" : ": " + summary(e);
            throw new BadFileException("This is not a valid " + format.label + " file" + reason);
        }
        if (tables.isEmpty()) {
            throw new BadFileException("There are no records in this file");
        }
        return tables;
    }

    /** YAML's message has several lines, with the place in the first and the problem in the middle. */
    private static String summary(Exception e) {
        if (e instanceof MarkedYAMLException yaml && yaml.getProblemMark() != null) {
            return yaml.getProblem() + " on line " + (yaml.getProblemMark().getLine() + 1);
        }
        return e.getMessage().lines().findFirst().orElse("");
    }

    private static Format of(String fileName) {
        String name = fileName == null ? "" : fileName.toLowerCase();
        String extension = name.substring(name.lastIndexOf('.') + 1);
        for (Format format : values()) {
            if (name.contains(".") && format.extensions.contains(extension)) {
                return format;
            }
        }
        throw new BadFileException("The name must end in " + Arrays.stream(values())
                .flatMap(f -> f.extensions.stream()).map(e -> "." + e).collect(Collectors.joining(", ")));
    }

    static String text(byte[] content) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            // Excel starts UTF-8 files with an invisible mark.
            text = text.startsWith("\uFEFF") ? text.substring(1) : text;
            if (text.isBlank()) {
                throw new BadFileException("This file is empty");
            }
            return text;
        } catch (CharacterCodingException e) {
            throw new BadFileException("This file is not UTF-8. In Excel, save it as \"CSV UTF-8\" or a workbook.");
        }
    }
}
