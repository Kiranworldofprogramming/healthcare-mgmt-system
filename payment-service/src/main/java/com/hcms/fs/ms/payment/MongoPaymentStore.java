package com.hcms.fs.ms.payment;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import com.hcms.fs.ms.payment.model.Payment;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import com.hcms.fs.ms.payment.model.PaymentStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
public class MongoPaymentStore implements PaymentStore {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final MongoTemplate mongo;

    public MongoPaymentStore(MongoTemplate mongo) {
        this.mongo = mongo;
        var indexes = mongo.indexOps(Payment.class);
        indexes.createIndex(new Index("activeAppointmentId", Sort.Direction.ASC).unique().sparse());
        indexes.createIndex(new Index("activeSaleId", Sort.Direction.ASC).unique().sparse());
        indexes.createIndex(new Index("patientEmail", Sort.Direction.ASC));
        indexes.createIndex(new Index("checkoutStartedAt", Sort.Direction.ASC).sparse());
        indexes.createIndex(new Index("paidAt", Sort.Direction.ASC).sparse());
    }

    @Override
    public boolean insert(Payment bill) {
        try {
            mongo.insert(bill);
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public Optional<Payment> findById(String id) {
        return Optional.ofNullable(mongo.findById(id, Payment.class));
    }

    @Override
    public Optional<Payment> findActiveBySaleId(String saleId) {
        return Optional.ofNullable(mongo.findOne(query(where("activeSaleId").is(saleId)), Payment.class));
    }

    @Override
    public List<Payment> findAll() {
        return mongo.find(new Query().with(NEWEST_FIRST), Payment.class);
    }

    @Override
    public List<Payment> findByPatientEmail(String email) {
        return mongo.find(query(where("patientEmail").is(email)).with(NEWEST_FIRST), Payment.class);
    }

    @Override
    public List<Payment> findPaidBetween(Instant from, Instant to) {
        return mongo.find(
                query(where("status").is(PaymentStatus.PAID).and("paidAt").gte(from).lt(to)), Payment.class);
    }

    @Override
    public List<Payment> findCheckedOutSince(Instant since) {
        return mongo.find(query(where("checkoutStartedAt").gte(since)), Payment.class);
    }

    @Override
    public Optional<Payment> startCheckout(String id, PaymentMethod method, Instant at) {
        return update(pending(id), new Update().set("method", method).set("checkoutStartedAt", at));
    }

    @Override
    public Optional<Payment> replaceOrder(String id, String expectedOrderId, String newOrderId) {
        // Comparing with null also matches a bill that has no order yet.
        return update(pending(id).and("gatewayOrderId").is(expectedOrderId),
                new Update().set("gatewayOrderId", newOrderId));
    }

    @Override
    public Optional<Payment> settle(String id, Settlement settlement, String receiptNumber) {
        return update(pending(id), new Update()
                .set("status", PaymentStatus.PAID)
                .set("method", settlement.method())
                .set("gatewayPaymentId", settlement.gatewayPaymentId())
                .set("receivedBy", settlement.receivedBy())
                .set("test", settlement.test())
                .set("paidAt", settlement.paidAt())
                .set("receiptNumber", receiptNumber));
    }

    @Override
    public Optional<Payment> cancel(String id) {
        return update(pending(id),
                new Update().set("status", PaymentStatus.CANCELLED)
                        .unset("activeAppointmentId").unset("activeSaleId"));
    }

    @Override
    public void flagRefund(String id, String gatewayPaymentId) {
        update(where("_id").is(id),
                new Update().set("refundDue", true).set("gatewayPaymentId", gatewayPaymentId));
    }

    private static Criteria pending(String id) {
        return where("_id").is(id).and("status").is(PaymentStatus.PENDING);
    }

    private Optional<Payment> update(Criteria criteria, Update change) {
        return Optional.ofNullable(mongo.findAndModify(
                query(criteria), change, FindAndModifyOptions.options().returnNew(true), Payment.class));
    }
}
