package com.hcms.fs.ms.pharmacy.config;

import com.hcms.fs.ms.pharmacy.client.AppointmentClient;
import com.hcms.fs.ms.pharmacy.client.PatientClient;
import com.hcms.fs.ms.pharmacy.client.PaymentClient;
import com.hcms.fs.ms.pharmacy.client.ServiceHttp;
import com.hcms.fs.ms.pharmacy.medicine.Medicine;
import com.hcms.fs.ms.pharmacy.medicine.MedicineService;
import com.hcms.fs.ms.pharmacy.prescription.Prescription;
import com.hcms.fs.ms.pharmacy.prescription.PrescriptionService;
import com.hcms.fs.ms.pharmacy.sale.Sale;
import com.hcms.fs.ms.pharmacy.sale.SaleService;
import com.hcms.fs.ms.pharmacy.store.MongoStore;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

@Configuration
public class PharmacyConfig {

    private final ServiceHttp http = new ServiceHttp();

    @Bean
    public MedicineService medicineService(
            MongoTemplate mongo, @Value("${clinic.timezone}") String timezone) {
        return new MedicineService(new MongoStore<>(mongo, Medicine.class), ZoneId.of(timezone));
    }

    @Bean
    public PrescriptionService prescriptionService(
            MongoTemplate mongo, MedicineService medicines,
            @Value("${services.appointment-url}") String appointmentUrl) {
        index(mongo, Prescription.class, "patientEmail");
        index(mongo, Prescription.class, "doctorEmail");
        return new PrescriptionService(new MongoStore<>(mongo, Prescription.class), medicines,
                new AppointmentClient(http, appointmentUrl));
    }

    @Bean
    public SaleService saleService(
            MongoTemplate mongo, MedicineService medicines, PrescriptionService prescriptions,
            @Value("${services.patient-url}") String patientUrl,
            @Value("${services.payment-url}") String paymentUrl) {
        index(mongo, Sale.class, "patientEmail");
        return new SaleService(new MongoStore<>(mongo, Sale.class), medicines, prescriptions,
                new PatientClient(http, patientUrl), new PaymentClient(http, paymentUrl));
    }

    private static void index(MongoTemplate mongo, Class<?> type, String field) {
        mongo.indexOps(type).ensureIndex(new Index(field, Sort.Direction.ASC));
    }
}
