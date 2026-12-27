package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.required;

import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Patient;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(2)
public class PatientLoader implements Loader {

    private final Records records;

    public PatientLoader(Records records) {
        this.records = records;
    }

    @Override
    public String name() {
        return "patients";
    }

    @Override
    public String about() {
        return "Patient records. A patient whose email is already there is skipped.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("firstName", "Up to 15 characters"),
                required("lastName", "Up to 15 characters"),
                required("email", "Use @example.com for made-up people, so that no one gets their emails"),
                required("phone", ""),
                required("age", "0 to 100"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        var existing = records.by(Patient.class, Patient::email);
        var unique = new DataFile.Unique();
        List<Patient> added = new ArrayList<>();
        int skipped = 0;
        for (Row row : file.rows()) {
            var patient = new Patient(UUID.randomUUID().toString(), row.text("firstName", 15),
                    row.text("lastName", 15), row.email("email"), row.text("phone", 30),
                    row.integer("age", 0, 100));
            unique.check(row, "email", patient.email());
            if (patient.email() != null && existing.containsKey(patient.email())) {
                skipped++;
            } else {
                added.add(patient);
            }
        }
        file.requireValid();
        records.insert(added);
        return new Loaded(added.size(), skipped);
    }
}
