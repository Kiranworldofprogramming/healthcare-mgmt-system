package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.optional;
import static com.hcms.fs.ms.data.load.Loader.Column.required;

import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Appointment;
import com.hcms.fs.ms.data.model.AppointmentStatus;
import com.hcms.fs.ms.data.model.Doctor;
import com.hcms.fs.ms.data.model.Patient;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(6)
public class AppointmentLoader implements Loader {

    private final Records records;
    private final Clock clock;

    public AppointmentLoader(Records records, Clock clock) {
        this.records = records;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "appointments";
    }

    @Override
    public String about() {
        return "Past and future visits. No emails are sent for them. A ref that was loaded before is skipped.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("ref", "Any name you choose, such as A001. Other files use it"),
                required("patientEmail", ""),
                required("doctorEmail", ""),
                required("time", "Such as 2026-12-19 11:00, or TODAY+3 11:00"),
                required("status", "PENDING, CONFIRMED, REJECTED or COMPLETED"),
                required("notes", "Why the patient is coming, up to 200 characters"),
                optional("doctorComments", "Up to 200 characters"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        var doctors = records.by(Doctor.class, Doctor::email);
        var patients = records.by(Patient.class, Patient::email);
        var existing = records.by(Appointment.class, Appointment::id);
        var unique = new DataFile.Unique();
        LocalDateTime now = LocalDateTime.now(clock);
        List<Appointment> added = new ArrayList<>();
        int skipped = 0;
        for (Row row : file.rows()) {
            String ref = row.text("ref", 30);
            unique.check(row, "ref", ref);
            String patientEmail = row.email("patientEmail");
            String doctorEmail = row.email("doctorEmail");
            LocalDateTime time = row.time("time");
            AppointmentStatus status = row.choice("status", AppointmentStatus.class);
            String notes = row.text("notes", 200);
            String comments = row.optional("doctorComments", 200);
            if (!row.ok()) {
                continue;
            }
            String id = Loader.idFor("appointment", ref);
            if (existing.containsKey(id)) {
                skipped++;
                continue;
            }
            Patient patient = patients.get(patientEmail);
            Doctor doctor = doctors.get(doctorEmail);
            if (patient == null) {
                row.problem("patientEmail", "there is no patient with this email. Load patients first");
            }
            if (doctor == null) {
                row.problem("doctorEmail", "there is no doctor with this email. Load doctors first");
            }
            if (status == AppointmentStatus.COMPLETED && time.isAfter(now)) {
                row.problem("status", "a visit in the future cannot be COMPLETED");
            }
            added.add(new Appointment(id, patient, doctor, time, status, notes, comments));
        }
        file.requireValid();
        records.insert(added);
        return new Loaded(added.size(), skipped);
    }
}
