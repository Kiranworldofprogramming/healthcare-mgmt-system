package com.hcms.fs.ms.payment.gateway;

import com.hcms.fs.ms.payment.model.Payment;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DemoGateway implements OnlineGateway {

    private static final String PREFIX = "demo_";

    private final Set<String> paidOrders = ConcurrentHashMap.newKeySet();

    public void pay(String orderId) {
        paidOrders.add(orderId);
    }

    @Override
    public String mode() {
        return "demo";
    }

    @Override
    public String publicKey() {
        return null;
    }

    @Override
    public String createOrder(Payment bill) {
        return PREFIX + UUID.randomUUID();
    }

    @Override
    public boolean owns(String orderId) {
        return orderId.startsWith(PREFIX);
    }

    @Override
    public Optional<Completed> findCompleted(Payment bill) {
        return paidOrders.contains(bill.gatewayOrderId())
                ? Optional.of(new Completed("test_" + UUID.randomUUID(), bill.method()))
                : Optional.empty();
    }
}
