package com.hcms.fs.ms.payment.config;

import com.hcms.fs.ms.payment.AppointmentClient;
import com.hcms.fs.ms.payment.JsonHttp;
import com.hcms.fs.ms.payment.PaymentService;
import com.hcms.fs.ms.payment.PaymentStore;
import com.hcms.fs.ms.payment.gateway.DemoGateway;
import com.hcms.fs.ms.payment.gateway.OnlineGateway;
import com.hcms.fs.ms.payment.gateway.RazorpayGateway;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentConfig {

    private final JsonHttp http = new JsonHttp();

    @Bean
    public OnlineGateway onlineGateway(
            @Value("${payment.mode}") String mode,
            @Value("${payment.razorpay.url}") String url,
            @Value("${payment.razorpay.key-id}") String keyId,
            @Value("${payment.razorpay.key-secret}") String keySecret) {
        return switch (mode) {
            case "demo" -> new DemoGateway();
            case "razorpay" -> new RazorpayGateway(http, url, keyId, keySecret);
            default -> throw new IllegalStateException("PAYMENT_MODE must be demo or razorpay, not " + mode);
        };
    }

    @Bean
    public AppointmentClient appointmentClient(@Value("${appointment.service.url}") String url) {
        return new AppointmentClient(http, url);
    }

    @Bean
    public PaymentService paymentService(
            PaymentStore store, AppointmentClient appointments, OnlineGateway gateway,
            @Value("${clinic.timezone}") String timezone) {
        return new PaymentService(store, appointments, gateway, ZoneId.of(timezone));
    }
}
