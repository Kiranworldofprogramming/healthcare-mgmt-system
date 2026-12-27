package com.hcms.fs.ms.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import org.springframework.cloud.circuitbreaker.resilience4j.ReactiveResilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class CircuitBreakerConfiguration {

    // The gateway uses the reactive factory. Settings for the other one are ignored.
    @Bean
    public Customizer<ReactiveResilience4JCircuitBreakerFactory> circuitBreakers() {
        return factory -> {
            factory.configureDefault(id -> config(id, Duration.ofSeconds(10)));
            // These wait for other services, and payments also for Razorpay.
            factory.configure(b -> settings(b, Duration.ofSeconds(45)), "payment", "pharmacy");
            // An AI model on this computer can take minutes, and so can a large file of logins.
            factory.configure(b -> settings(b, Duration.ofMinutes(5)), "ai", "rag", "data");
        };
    }

    private static Resilience4JConfigBuilder.Resilience4JCircuitBreakerConfiguration config(
            String id, Duration timeout) {
        var builder = new Resilience4JConfigBuilder(id);
        settings(builder, timeout);
        return builder.build();
    }

    private static void settings(Resilience4JConfigBuilder builder, Duration timeout) {
        builder.timeLimiterConfig(TimeLimiterConfig.custom().timeoutDuration(timeout).build())
                .circuitBreakerConfig(CircuitBreakerConfig.custom()
                        .failureRateThreshold(50)
                        .slidingWindowSize(10)
                        .minimumNumberOfCalls(5)
                        .waitDurationInOpenState(Duration.ofSeconds(5))
                        .build());
    }
}
