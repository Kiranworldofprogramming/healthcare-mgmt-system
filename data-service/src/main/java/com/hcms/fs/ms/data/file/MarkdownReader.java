package com.hcms.fs.ms.data.file;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Reads every table in a Markdown document. A table is named after the heading above it. */
final class MarkdownReader {

    /** The line under the column names, such as | --- | :---: | */
    private static final Pattern DIVIDER = Pattern.compile("\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)*\\|?");
    private static final Pattern HEADING = Pattern.compile("#{1,6}\\s+(.*?)\\s*#*");

    private MarkdownReader() {
    }

    static List<DataFile> read(byte[] content, Clock clock) {
        List<String> lines = Format.text(content).lines().map(String::trim).toList();
        List<DataFile> files = new ArrayList<>();
        String heading = null;
        String fence = null;
        DataFile table = null;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (fence != null) {
                // A table inside a code block is only an example.
                fence = line.startsWith(fence) ? null : fence;
                continue;
            }
            var title = HEADING.matcher(line);
            boolean code = line.startsWith("```") || line.startsWith("~~~");
            if (line.isEmpty() || code || title.matches()) {
                table = null;
                fence = code ? line.substring(0, 3) : null;
                heading = title.matches() ? title.group(1) : heading;
            } else if (table != null) {
                table.add("Line " + (i + 1), cells(line));
            } else if (line.contains("|") && i + 1 < lines.size() && DIVIDER.matcher(lines.get(i + 1)).matches()) {
                table = new DataFile(heading == null ? "table " + (files.size() + 1) : heading, clock);
                table.header(cells(line));
                files.add(table);
                i++;
            }
        }
        if (files.isEmpty()) {
            throw new BadFileException("There is no table in this file. Its columns must be separated by |");
        }
        return files;
    }

    private static List<String> cells(String line) {
        List<String> cells = new ArrayList<>();
        var cell = new StringBuilder();
        for (int i = line.startsWith("|") ? 1 : 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length() && isPunctuation(line.charAt(i + 1))) {
                // Such as \| for a bar inside a value.
                cell.append(line.charAt(++i));
            } else if (c == '|') {
                cells.add(cell.toString().trim());
                cell.setLength(0);
            } else {
                cell.append(c);
            }
        }
        if (!cell.toString().isBlank()) {
            cells.add(cell.toString().trim());
        }
        return cells;
    }

    static boolean isPunctuation(char c) {
        return c > ' ' && c < 127 && !Character.isLetterOrDigit(c);
    }
}
