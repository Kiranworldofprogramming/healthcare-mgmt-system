package com.hcms.fs.ms.ai.config;

import com.hcms.fs.ms.ai.RateLimiter;
import com.hcms.fs.ms.ai.assistant.AssistantService;
import com.hcms.fs.ms.ai.document.DocumentService;
import com.hcms.fs.ms.ai.hospital.HospitalClient;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfig {

    @Bean
    public AiModel aiModel(
            @Value("${ai.model}") String model,
            @Value("${ai.api-key}") String apiKey,
            @Value("${ai.base-url}") String baseUrl) {
        return new AiModel(model, apiKey, baseUrl);
    }

    @Bean
    public HospitalClient hospitalClient(
            @Value("${hospital.doctor-url}") String doctorUrl,
            @Value("${hospital.patient-url}") String patientUrl,
            @Value("${hospital.appointment-url}") String appointmentUrl) {
        return new HospitalClient(doctorUrl, patientUrl, appointmentUrl);
    }

    @Bean
    public AssistantService assistantService(
            AiModel model, HospitalClient hospital, @Value("${clinic.timezone}") String timezone) {
        return new AssistantService(model, hospital, ZoneId.of(timezone));
    }

    @Bean
    public DocumentService documentService(AiModel model) {
        return new DocumentService(model);
    }

    @Bean
    public RateLimiter rateLimiter() {
        return new RateLimiter(10, 200);
    }
}
