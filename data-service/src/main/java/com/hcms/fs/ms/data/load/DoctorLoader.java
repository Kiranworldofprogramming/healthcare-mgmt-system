package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.required;

import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Doctor;
import com.hcms.fs.ms.data.model.DoctorStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class DoctorLoader implements Loader {

    private final Records records;

    public DoctorLoader(Records records) {
        this.records = records;
    }

    @Override
    public String name() {
        return "doctors";
    }

    @Override
    public String about() {
        return "Doctor records. A doctor whose email is already there is skipped.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("firstName", "Up to 15 characters"),
                required("lastName", "Up to 15 characters"),
                required("email", "Use @example.com for made-up people, so that no one gets their emails"),
                required("phone", ""),
                required("speciality", ""),
                required("yearsOfExperience", ""),
                required("status", "AVAILABLE, NOT_AVAILABLE or DISABLED"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        var existing = records.by(Doctor.class, Doctor::email);
        var unique = new DataFile.Unique();
        List<Doctor> added = new ArrayList<>();
        int skipped = 0;
        for (Row row : file.rows()) {
            var doctor = new Doctor(UUID.randomUUID().toString(), row.text("firstName", 15),
                    row.text("lastName", 15), row.email("email"), row.text("phone", 30),
                    row.text("speciality", 200), row.integer("yearsOfExperience", 0, 80),
                    row.choice("status", DoctorStatus.class));
            unique.check(row, "email", doctor.email());
            if (doctor.email() != null && existing.containsKey(doctor.email())) {
                skipped++;
            } else {
                added.add(doctor);
            }
        }
        file.requireValid();
        records.insert(added);
        return new Loaded(added.size(), skipped);
    }
}
