package com.hcms.fs.ms.data.file;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Finds the records in JSON and YAML, which are alike: a list of records, or several lists by name. */
final class RecordTree {

    private RecordTree() {
    }

    /** @param root made of maps, lists, strings and nulls */
    static List<DataFile> read(Object root, Clock clock) {
        if (root instanceof List<?> list) {
            return List.of(table("records", list, clock));
        }
        if (root instanceof Map<?, ?> map && !map.isEmpty()
                && map.values().stream().allMatch(List.class::isInstance)) {
            List<DataFile> files = new ArrayList<>();
            map.forEach((name, list) -> files.add(table(String.valueOf(name), (List<?>) list, clock)));
            return files;
        }
        throw new BadFileException(
                "This must be a list of records, or several lists with a name, such as doctors and patients");
    }

    private static DataFile table(String name, List<?> list, Clock clock) {
        var file = new DataFile(name, clock);
        for (int i = 0; i < list.size(); i++) {
            add(file, "Record " + (i + 1), list.get(i));
        }
        return file;
    }

    static void add(DataFile file, String place, Object record) {
        if (!(record instanceof Map<?, ?> values)) {
            throw new BadFileException(place + " must be a record with names and values");
        }
        var fields = file.record(place);
        values.forEach((name, value) -> fields.put(String.valueOf(name),
                value == null ? "" : isSingle(value) ? value.toString() : null));
        fields.done();
    }

    private static boolean isSingle(Object value) {
        return value instanceof String || value instanceof Number || value instanceof Boolean;
    }
}
