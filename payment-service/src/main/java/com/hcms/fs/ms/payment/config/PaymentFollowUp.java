package com.hcms.fs.ms.payment.config;

import com.hcms.fs.ms.payment.PaymentService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PaymentFollowUp {

    private final PaymentService payments;

    public PaymentFollowUp(PaymentService payments) {
        this.payments = payments;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT5M")
    public void run() {
        payments.followUp();
    }
}
