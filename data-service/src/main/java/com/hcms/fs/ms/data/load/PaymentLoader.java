package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.optional;
import static com.hcms.fs.ms.data.load.Loader.Column.required;

import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Appointment;
import com.hcms.fs.ms.data.model.AppointmentStatus;
import com.hcms.fs.ms.data.model.Payment;
import com.hcms.fs.ms.data.model.PaymentMethod;
import com.hcms.fs.ms.data.model.PaymentStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Bills for appointments. Bills for medicines come from the sales file. */
@Component
@Order(8)
public class PaymentLoader implements Loader {

    private final Records records;
    private final Clock clock;

    public PaymentLoader(Records records, Clock clock) {
        this.records = records;
        this.clock = clock;
    }

    @Override
    public String name() {
        return "payments";
    }

    @Override
    public String about() {
        return "Bills for appointments. Medicines are billed by the sales file. "
                + "An appointment that has a bill is skipped.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("appointmentRef", "The ref of an appointment"),
                required("description", "Up to 100 characters"),
                required("amount", "Rupees, such as 499.50"),
                required("status", "PENDING, PAID or CANCELLED"),
                optional("method", "CARD, UPI or CASH. Only for PAID"),
                optional("paidAt", "Such as TODAY-3 11:30. Only for PAID"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        var appointments = records.by(Appointment.class, Appointment::id);
        var existing = records.by(Payment.class, Payment::appointmentId);
        var unique = new DataFile.Unique();
        Instant now = clock.instant();
        List<Payment> added = new ArrayList<>();
        int skipped = 0;
        for (Row row : file.rows()) {
            String ref = row.text("appointmentRef", 30);
            unique.check(row, "appointmentRef", ref);
            String description = row.text("description", 100);
            Long amount = row.rupees("amount");
            PaymentStatus status = row.choice("status", PaymentStatus.class);
            PaymentMethod method = null;
            Instant paidAt = null;
            if (status == PaymentStatus.PAID) {
                method = row.choice("method", PaymentMethod.class);
                var time = row.pastTime("paidAt");
                paidAt = time == null ? null : time.atZone(clock.getZone()).toInstant();
            } else if (status != null && !(row.isBlank("method") && row.isBlank("paidAt"))) {
                row.problem("status", "must be PAID if there is a method or paidAt");
            }
            if (!row.ok()) {
                continue;
            }
            String visitId = Loader.idFor("appointment", ref);
            if (existing.containsKey(visitId)) {
                skipped++;
                continue;
            }
            Appointment visit = appointments.get(visitId);
            if (visit == null) {
                row.problem("appointmentRef", "no appointment was loaded with this ref. Load appointments first");
                continue;
            }
            if (visit.status() == AppointmentStatus.REJECTED) {
                row.problem("appointmentRef", "this appointment is REJECTED, so it cannot be billed");
                continue;
            }
            Instant visited = visit.appointmentTime().atZone(clock.getZone()).toInstant();
            Instant billed = paidAt != null ? paidAt : visited.isBefore(now) ? visited : now;
            var subject = new Payment.Subject(visit.id(), null,
                    visit.appointmentTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                    visit.patient().name(), visit.patient().email(), visit.doctor().name());
            added.add(Payment.of(Loader.idFor("payment", ref), subject, description, amount, status, method,
                    admin, billed));
        }
        file.requireValid();
        records.insert(added);
        return new Loaded(added.size(), skipped);
    }
}
