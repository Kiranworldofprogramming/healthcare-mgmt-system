package com.hcms.fs.ms.data.load;

import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Medicine;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/** Finds and saves records. */
@Component
public class Records {

    private final MongoTemplate mongo;

    public Records(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** Everything of one type. If two records have the same key, the first is used. */
    <T> Map<String, T> by(Class<T> type, Function<T, String> key) {
        Map<String, T> found = new HashMap<>();
        for (T record : mongo.findAll(type)) {
            String k = key.apply(record);
            if (k != null) {
                found.putIfAbsent(k.toLowerCase(), record);
            }
        }
        return found;
    }

    void insert(Collection<?> records) {
        if (!records.isEmpty()) {
            mongo.insertAll(records);
        }
    }

    /** Medicines by name and strength, such as "Demomol 500 mg", which is how files refer to them. */
    static class Medicines {
        private final Map<String, List<Medicine>> byLabel = new HashMap<>();

        Medicines(Records records) {
            for (Medicine medicine : records.mongo.findAll(Medicine.class)) {
                byLabel.computeIfAbsent(medicine.label().toLowerCase(), k -> new ArrayList<>()).add(medicine);
            }
        }

        /** Reports it and returns null if there is not exactly one. */
        Medicine find(Row row, String column) {
            String label = row.text(column, 131);
            if (label == null) {
                return null;
            }
            List<Medicine> found = byLabel.getOrDefault(label.toLowerCase(), List.of());
            if (found.size() == 1) {
                return found.get(0);
            }
            row.problem(column, found.isEmpty()
                    ? "there is no medicine \"" + label + "\". Write its name and strength, and load medicines first"
                    : "there is more than one \"" + label + "\", in different forms or pack sizes");
            return null;
        }
    }
}
