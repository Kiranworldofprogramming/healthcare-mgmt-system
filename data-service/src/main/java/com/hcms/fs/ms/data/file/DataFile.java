package com.hcms.fs.ms.data.file;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * One table from an uploaded file, whatever its format. Problems collect here, so that all of them can be
 * shown at once.
 */
public class DataFile {

    private static final int MOST_ROWS = 1000;

    private final String name;
    private final Clock clock;
    private final List<String> columns = new ArrayList<>();
    private final Set<String> known = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    private final List<Row> rows = new ArrayList<>();
    private final List<String> problems = new ArrayList<>();

    /** @param name tells the tables of one file apart */
    DataFile(String name, Clock clock) {
        this.name = name;
        this.clock = clock;
    }

    /** Sets the column names, for formats that have them in a row of their own. */
    void header(List<String> names) {
        for (String column : names) {
            if (!known.add(column) && !column.isEmpty()) {
                throw new BadFileException("There are two columns with the name " + column);
            }
            columns.add(column);
        }
        // Spreadsheets often have empty columns at the end.
        while (!columns.isEmpty() && columns.get(columns.size() - 1).isEmpty()) {
            columns.remove(columns.size() - 1);
        }
        if (columns.isEmpty() || columns.contains("")) {
            throw new BadFileException("Every column needs a name in the first row");
        }
    }

    /**
     * Adds a row whose values are in the order of the columns.
     *
     * @param place where to find it, such as "Row 5"
     */
    void add(String place, List<String> values) {
        List<String> trimmed = values.stream().map(String::trim).toList();
        if (trimmed.stream().allMatch(String::isEmpty)) {
            return;
        }
        Map<String, String> named = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (int i = 0; i < Math.min(trimmed.size(), columns.size()); i++) {
            named.put(columns.get(i), trimmed.get(i));
        }
        Row row = add(place, named);
        if (trimmed.stream().skip(columns.size()).anyMatch(v -> !v.isEmpty())) {
            row.problem("has more values than there are columns. Check the separators");
        }
    }

    /** Starts a record that names its own values, as in JSON. Finish it with {@link Fields#done}. */
    Fields record(String place) {
        return new Fields(place);
    }

    class Fields {
        private final String place;
        private final Map<String, String> values = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private final List<String> bad = new ArrayList<>();

        private Fields(String place) {
            this.place = place;
        }

        /** @param value null if it is not a single value, but a list or another record */
        void put(String column, String value) {
            if (values.putIfAbsent(column, value == null ? "" : value.trim()) != null) {
                bad.add(column + ": is there more than once");
            } else if (value == null) {
                bad.add(column + ": must be a single value");
            }
            if (known.add(column)) {
                columns.add(column);
            }
        }

        void done() {
            if (bad.isEmpty() && values.values().stream().allMatch(String::isEmpty)) {
                return;
            }
            add(place, values);
            bad.forEach(problem -> problems.add(place + ", " + problem));
        }
    }

    private Row add(String place, Map<String, String> values) {
        if (rows.size() == MOST_ROWS) {
            throw new BadFileException("A file can have at most " + MOST_ROWS + " rows. Split this one.");
        }
        Row row = new Row(place, values, clock, problems);
        rows.add(row);
        return row;
    }

    void problem(String text) {
        problems.add(text);
    }

    public String name() {
        return name;
    }

    public List<String> columns() {
        return columns;
    }

    public List<Row> rows() {
        return rows;
    }

    /** Rows that belong together because they have the same value in a column, in the order of the file. */
    public Map<String, List<Row>> rowsBy(String column, int max) {
        Map<String, List<Row>> groups = new LinkedHashMap<>();
        for (Row row : rows) {
            String key = row.text(column, max);
            if (key != null) {
                groups.computeIfAbsent(key.toLowerCase(), k -> new ArrayList<>()).add(row);
            }
        }
        return groups;
    }

    /** Reports rows after the first whose value differs from it. They may also leave it blank. */
    public static void requireSame(List<Row> group, String... columns) {
        Row first = group.get(0);
        for (Row row : group.subList(1, group.size())) {
            for (String column : columns) {
                String value = row.raw(column);
                if (!value.isEmpty() && !value.equalsIgnoreCase(first.raw(column))) {
                    row.problem(column, "must match " + first.place().toLowerCase() + ", or be blank");
                }
            }
        }
    }

    /** Remembers keys, to report a row that repeats an earlier one. */
    public static class Unique {
        private final Set<String> seen = new HashSet<>();

        public void check(Row row, String column, String key) {
            if (key != null && !seen.add(key.toLowerCase())) {
                row.problem(column, "is in this file more than once");
            }
        }
    }

    /** Call this before saving anything, so that a table is loaded completely or not at all. */
    public void requireValid() {
        if (rows.isEmpty()) {
            throw new BadFileException("There are no records in this file");
        }
        if (!problems.isEmpty()) {
            throw new BadFileException(problems);
        }
    }
}
