package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.optional;
import static com.hcms.fs.ms.data.load.Loader.Column.required;

import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Appointment;
import com.hcms.fs.ms.data.model.AppointmentStatus;
import com.hcms.fs.ms.data.model.Medicine;
import com.hcms.fs.ms.data.model.Prescription;
import com.hcms.fs.ms.data.model.Prescription.Item;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** One row for each medicine. Rows for the same appointment make one prescription. */
@Component
@Order(7)
public class PrescriptionLoader implements Loader {

    private static final int MOST_ITEMS = 15;

    private final Records records;
    private final Clock clock;

    public PrescriptionLoader(Records records, Clock clock) {
        this.records = records;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "prescriptions";
    }

    @Override
    public String about() {
        return "One row for each medicine. Rows with the same appointmentRef become one prescription.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("appointmentRef", "The ref of a CONFIRMED or COMPLETED appointment"),
                required("medicine", "Its name and strength, such as Demomol 500 mg"),
                required("directions", "Such as 1 tablet twice a day after food"),
                required("days", "1 to 365"),
                required("quantity", "In units, 1 to 2000"),
                required("substituteAllowed", "yes or no"),
                optional("advice", "Only needed in the first row of a prescription"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        var medicines = new Records.Medicines(records);
        var appointments = records.by(Appointment.class, Appointment::id);
        var existing = records.by(Prescription.class, Prescription::id);
        Instant now = clock.instant();
        List<Prescription> added = new ArrayList<>();
        int skipped = 0;
        for (var group : file.rowsBy("appointmentRef", 30).entrySet()) {
            List<Row> rows = group.getValue();
            Row first = rows.get(0);
            DataFile.requireSame(rows, "advice");
            String advice = first.optional("advice", 300);
            var unique = new DataFile.Unique();
            List<Item> items = new ArrayList<>();
            for (Row row : rows) {
                Medicine medicine = medicines.find(row, "medicine");
                String directions = row.text("directions", 200);
                Integer days = row.integer("days", 1, 365);
                Integer quantity = row.integer("quantity", 1, 2000);
                Boolean substitute = row.yesOrNo("substituteAllowed");
                if (row.ok()) {
                    unique.check(row, "medicine", medicine.id());
                    if (!medicine.active()) {
                        row.problem("medicine", "is no longer sold");
                    }
                    items.add(new Item(medicine.id(), medicine.label(), medicine.genericName(), directions,
                            days, quantity, 0, substitute));
                }
            }
            if (rows.size() > MOST_ITEMS) {
                first.problem("appointmentRef", "a prescription can have at most " + MOST_ITEMS + " medicines");
            }

            String id = Loader.idFor("prescription", group.getKey());
            if (existing.containsKey(id)) {
                skipped++;
                continue;
            }
            Appointment visit = appointments.get(Loader.idFor("appointment", group.getKey()));
            if (visit == null) {
                first.problem("appointmentRef", "no appointment was loaded with this ref. Load appointments first");
                continue;
            }
            if (visit.status() != AppointmentStatus.CONFIRMED && visit.status() != AppointmentStatus.COMPLETED) {
                first.problem("appointmentRef", "this appointment is " + visit.status()
                        + ", so nothing can be prescribed");
            }
            Instant visited = visit.appointmentTime().atZone(clock.getZone()).toInstant();
            added.add(new Prescription(id, 0, visit.id(), visit.patient().name(), visit.patient().email(),
                    visit.doctor().name(), visit.doctor().email(), items, advice, false,
                    visited.isBefore(now) ? visited : now));
        }
        file.requireValid();
        records.insert(added);
        return new Loaded(added.size(), skipped);
    }
}
