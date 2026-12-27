package com.hcms.fs.ms.payment;

import com.hcms.fs.ms.payment.AppointmentClient.Appointment;
import com.hcms.fs.ms.payment.PaymentStore.Settlement;
import com.hcms.fs.ms.payment.gateway.DemoGateway;
import com.hcms.fs.ms.payment.gateway.OnlineGateway;
import com.hcms.fs.ms.payment.model.MonthlySummary;
import com.hcms.fs.ms.payment.model.Payment;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import com.hcms.fs.ms.payment.model.PaymentStatus;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PaymentService {

    private static final Logger logger = LoggerFactory.getLogger(PaymentService.class);
    private static final Duration FOLLOW_UP = Duration.ofDays(3);

    /** Who is asking, taken from the login token. */
    public record Caller(String username, String email, boolean admin, String token) {
    }

    /** What the website needs to open the checkout. If the bill turns out to be paid, it skips that. */
    public record Checkout(String mode, String publicKey, String orderId, Payment bill) {
    }

    private final PaymentStore store;
    private final AppointmentClient appointments;
    private final OnlineGateway gateway;
    private final ZoneId clinicZone;

    public PaymentService(
            PaymentStore store, AppointmentClient appointments, OnlineGateway gateway, ZoneId clinicZone) {
        this.store = store;
        this.appointments = appointments;
        this.gateway = gateway;
        this.clinicZone = clinicZone;
    }

    public List<Payment> list(Caller caller) {
        return caller.admin() ? store.findAll() : store.findByPatientEmail(caller.email());
    }

    /** Adds up what was paid in a month, by the date of payment and not of the bill or the visit. */
    public MonthlySummary summary(YearMonth month) {
        List<Payment> paid = store.findPaidBetween(
                month.atDay(1).atStartOfDay(clinicZone).toInstant(),
                month.plusMonths(1).atDay(1).atStartOfDay(clinicZone).toInstant());
        Map<PaymentMethod, Long> byMethod = new EnumMap<>(PaymentMethod.class);
        paid.forEach(p -> byMethod.merge(p.method(), p.amount(), Long::sum));
        return new MonthlySummary(
                month, "INR", paid.stream().mapToLong(Payment::amount).sum(), paid.size(),
                paid.stream().filter(Payment::test).mapToLong(Payment::amount).sum(), byMethod);
    }

    public Payment createBill(
            String patientId, String appointmentId, String description, long amount, Caller caller) {
        Appointment appointment = appointments.find(patientId, appointmentId, caller.token())
                .orElseThrow(() -> new PaymentException(404, "Appointment not found"));
        if (appointment.status().equals("REJECTED")) {
            throw PaymentException.conflict("This appointment was cancelled, so it cannot be billed");
        }
        Payment bill = new Payment(
                UUID.randomUUID().toString(), appointmentId, appointmentId, null, null, appointment.time(),
                appointment.patientName(), appointment.patientEmail(), appointment.doctorName(),
                description.trim(), amount, "INR", PaymentStatus.PENDING,
                null, null, null, null, null, null, false, false, Instant.now(), null);
        if (!store.insert(bill)) {
            throw PaymentException.conflict("This appointment already has a bill");
        }
        return bill;
    }

    /** What pharmacy-service sends to bill a sale. */
    public record MedicineSale(
            String saleId, String patientName, String patientEmail, String doctorName, String description,
            long amount) {
    }

    /** Safe to repeat: if the sale already has a bill, that one is returned. */
    public Payment createMedicineBill(MedicineSale sale) {
        Payment bill = new Payment(
                UUID.randomUUID().toString(), null, null, sale.saleId(), sale.saleId(), null,
                sale.patientName(), sale.patientEmail(), sale.doctorName(),
                sale.description().trim(), sale.amount(), "INR", PaymentStatus.PENDING,
                null, null, null, null, null, null, false, false, Instant.now(), null);
        return store.insert(bill)
                ? bill
                : store.findActiveBySaleId(sale.saleId()).orElseThrow(PaymentService::changed);
    }

    /** The bill of a sale, unless it was cancelled. Checks first whether an online payment has arrived. */
    public Optional<Payment> findMedicineBill(String saleId) {
        return store.findActiveBySaleId(saleId).map(this::syncWithGateway);
    }

    public Payment recordCash(String id, Caller caller) {
        requireUnpaid(id);
        return settle(id, new Settlement(
                PaymentMethod.CASH, null, caller.username(), false, Instant.now()))
                .orElseThrow(PaymentService::changed);
    }

    public Payment cancel(String id) {
        requireUnpaid(id);
        return store.cancel(id).orElseThrow(PaymentService::changed);
    }

    /** Gets a bill ready for card or UPI. Reuses its order, so it cannot be paid twice. */
    public Checkout checkout(String id, PaymentMethod method, Caller caller) {
        if (method == PaymentMethod.CASH) {
            throw new PaymentException(400, "Cash is paid at the front desk");
        }
        Payment bill = syncWithGateway(find(id, caller));
        if (bill.status() == PaymentStatus.PAID) {
            return new Checkout(gateway.mode(), gateway.publicKey(), bill.gatewayOrderId(), bill);
        }
        bill = store.startCheckout(id, method, Instant.now()).orElseThrow(PaymentService::changed);
        if (!hasOrder(bill)) {
            String order = gateway.createOrder(bill);
            // If another window got here first, use the order that it saved.
            bill = store.replaceOrder(id, bill.gatewayOrderId(), order)
                    .or(() -> store.findById(id))
                    .filter(b -> b.status() == PaymentStatus.PENDING)
                    .orElseThrow(PaymentService::changed);
        }
        return new Checkout(gateway.mode(), gateway.publicKey(), bill.gatewayOrderId(), bill);
    }

    /** Checks with the gateway and returns the bill, which is still pending if no payment arrived. */
    public Payment confirm(String id, Caller caller) {
        return syncWithGateway(find(id, caller));
    }

    /** Completes a simulated payment. Only exists in demo mode. */
    public Payment payDemo(String id, Caller caller) {
        Payment bill = find(id, caller);
        if (!(gateway instanceof DemoGateway demo) || !hasOrder(bill)) {
            throw PaymentException.notFound();
        }
        demo.pay(bill.gatewayOrderId());
        return syncWithGateway(bill);
    }

    /** Catches online payments whose page was closed before the result came back. */
    public void followUp() {
        for (Payment bill : store.findCheckedOutSince(Instant.now().minus(FOLLOW_UP))) {
            try {
                if (bill.status() == PaymentStatus.PENDING) {
                    syncWithGateway(bill);
                } else if (hasOrder(bill) && bill.gatewayPaymentId() == null) {
                    // Closed by cash or cancelled, but an online payment may still have gone through.
                    gateway.findCompleted(bill).ifPresent(paid -> {
                        logger.warn("Bill {} needs a refund of online payment {}", bill.id(), paid.paymentId());
                        store.flagRefund(bill.id(), paid.paymentId());
                    });
                }
            } catch (RuntimeException e) {
                logger.error("Could not check the online payment for bill {}", bill.id(), e);
            }
        }
    }

    /** Patients can only reach their own bills. Others look as if they do not exist. */
    private Payment find(String id, Caller caller) {
        return store.findById(id)
                .filter(b -> caller.admin() || b.patientEmail().equals(caller.email()))
                .orElseThrow(PaymentException::notFound);
    }

    /** Checks for an online payment first, so cash is not taken for a bill that was already paid. */
    private void requireUnpaid(String id) {
        Payment bill = syncWithGateway(store.findById(id).orElseThrow(PaymentException::notFound));
        if (bill.status() == PaymentStatus.PAID) {
            throw PaymentException.conflict("This bill has already been paid");
        }
        if (bill.status() == PaymentStatus.CANCELLED) {
            throw PaymentException.conflict("This bill was cancelled");
        }
    }

    private Payment syncWithGateway(Payment bill) {
        if (bill.status() != PaymentStatus.PENDING || !hasOrder(bill)) {
            return bill;
        }
        return gateway.findCompleted(bill)
                .flatMap(paid -> settle(bill.id(), new Settlement(
                        paid.method(), paid.paymentId(), null, gateway instanceof DemoGateway, Instant.now()))
                        .or(() -> store.findById(bill.id())))
                .orElse(bill);
    }

    private Optional<Payment> settle(String id, Settlement settlement) {
        return store.settle(id, settlement, "R-" + id.substring(0, 8).toUpperCase(Locale.ROOT));
    }

    private boolean hasOrder(Payment bill) {
        return bill.gatewayOrderId() != null && gateway.owns(bill.gatewayOrderId());
    }

    private static PaymentException changed() {
        return PaymentException.conflict("This bill was just changed. Reload the page to see it.");
    }
}
