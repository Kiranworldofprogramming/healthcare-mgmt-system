package com.hcms.fs.ms.payment;

import static com.hcms.fs.ms.payment.Bills.bill;
import static com.hcms.fs.ms.payment.Bills.medicineBill;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hcms.fs.ms.payment.model.Payment;
import com.hcms.fs.ms.payment.model.PaymentMethod;
import com.hcms.fs.ms.payment.model.PaymentStatus;
import com.mongodb.client.MongoClients;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;

/** Checks the real queries. Set TEST_MONGO_URI to a throwaway MongoDB to run it. */
@EnabledIfEnvironmentVariable(named = "TEST_MONGO_URI", matches = ".+")
class MongoPaymentStoreTests {

    @Test
    void aSaleHasOneBillUntilItIsCancelled() {
        withStore(store -> {
            assertTrue(store.insert(medicineBill("a", "s1")));
            assertFalse(store.insert(medicineBill("b", "s1")));
            // Bills without a sale, or without an appointment, do not get in each other's way.
            assertTrue(store.insert(medicineBill("c", "s2")));
            assertTrue(store.insert(bill("d", PaymentStatus.PENDING, null, 1, false, null)));
            assertTrue(store.insert(bill("e", PaymentStatus.PENDING, null, 1, false, null)));
            assertEquals("a", store.findActiveBySaleId("s1").orElseThrow().id());

            store.cancel("a");
            assertTrue(store.findActiveBySaleId("s1").isEmpty());
            assertTrue(store.insert(medicineBill("b", "s1")));
        });
    }


    @Test
    void findsOnlyBillsPaidInTheRange() {
        withStore(store -> {
            String start = "2026-11-30T18:30:00Z";
            String end = "2026-12-31T18:30:00Z";
            store.insert(bill("before", PaymentStatus.PAID, PaymentMethod.CASH, 1, false, "2026-11-30T18:29:59Z"));
            store.insert(bill("first", PaymentStatus.PAID, PaymentMethod.CASH, 2, false, start));
            store.insert(bill("last", PaymentStatus.PAID, PaymentMethod.UPI, 3, false, "2026-12-31T18:29:59Z"));
            store.insert(bill("after", PaymentStatus.PAID, PaymentMethod.CASH, 4, false, end));
            store.insert(bill("pending", PaymentStatus.PENDING, null, 5, false, null));
            assertEquals(5, store.findPaidBetween(Instant.parse(start), Instant.parse(end)).stream()
                    .mapToLong(Payment::amount).sum());
        });
    }

    private static void withStore(Consumer<PaymentStore> test) {
        try (var client = MongoClients.create(System.getenv("TEST_MONGO_URI"))) {
            var mongo = new MongoTemplate(client, "test-" + UUID.randomUUID());
            try {
                test.accept(new MongoPaymentStore(mongo));
            } finally {
                mongo.getDb().drop();
            }
        }
    }
}
