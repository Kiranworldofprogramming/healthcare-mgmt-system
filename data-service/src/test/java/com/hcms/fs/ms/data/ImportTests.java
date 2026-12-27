package com.hcms.fs.ms.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hcms.fs.ms.data.config.DataConfig;
import com.hcms.fs.ms.data.file.Format;
import com.hcms.fs.ms.data.file.SampleWriter;
import com.hcms.fs.ms.data.load.AppointmentLoader;
import com.hcms.fs.ms.data.load.DoctorLoader;
import com.hcms.fs.ms.data.load.ImportService;
import com.hcms.fs.ms.data.load.ImportService.Outcome;
import com.hcms.fs.ms.data.load.ImportService.Result;
import com.hcms.fs.ms.data.load.ImportService.Upload;
import com.hcms.fs.ms.data.load.LoginLoader;
import com.hcms.fs.ms.data.load.MedicineLoader;
import com.hcms.fs.ms.data.load.PatientLoader;
import com.hcms.fs.ms.data.load.PaymentLoader;
import com.hcms.fs.ms.data.load.PrescriptionLoader;
import com.hcms.fs.ms.data.load.Records;
import com.hcms.fs.ms.data.load.SaleLoader;
import com.hcms.fs.ms.data.load.StockLoader;
import com.hcms.fs.ms.data.model.Medicine;
import com.hcms.fs.ms.data.model.Payment;
import com.hcms.fs.ms.data.model.PaymentStatus;
import com.hcms.fs.ms.data.model.Prescription;
import com.hcms.fs.ms.data.model.Sale;
import com.hcms.fs.ms.data.model.SaleStatus;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** Loads files into a real database. Set TEST_MONGO_URI to a throwaway MongoDB to run it. */
@EnabledIfEnvironmentVariable(named = "TEST_MONGO_URI", matches = ".+")
class ImportTests {

    private static final List<String> ALL = List.of("doctors", "patients", "logins", "medicines", "stock",
            "appointments", "prescriptions", "payments", "sales");
    private static final String DOCTORS = "firstName,lastName,email,phone,speciality,yearsOfExperience,status\n";

    private MongoClient client;
    private MongoTemplate mongo;
    private ImportService imports;

    @BeforeEach
    void start() {
        client = MongoClients.create(System.getenv("TEST_MONGO_URI"));
        var factory = new SimpleMongoClientDatabaseFactory(client, "test-" + UUID.randomUUID());
        mongo = DataConfig.template(
                factory, (MappingMongoConverter) new MongoTemplate(factory).getConverter());
        for (String role : List.of("ROLE_ADMIN", "ROLE_DOCTOR", "ROLE_PATIENT")) {
            mongo.getCollection("roles").insertOne(new Document("name", role));
        }
        var clock = DataFileTests.CLOCK;
        var records = new Records(mongo);
        imports = new ImportService(List.of(new DoctorLoader(records), new PatientLoader(records),
                new LoginLoader(records, mongo, new BCryptPasswordEncoder(4)), new MedicineLoader(records),
                new StockLoader(records, mongo), new AppointmentLoader(records, clock),
                new PrescriptionLoader(records, clock), new PaymentLoader(records, clock),
                new SaleLoader(records, mongo, clock)), clock);
    }

    @AfterEach
    void stop() {
        mongo.getDb().drop();
        client.close();
    }

    private static Upload sample(String name) throws IOException {
        try (var in = new ClassPathResource("samples/" + name + ".csv").getInputStream()) {
            return new Upload(name + ".csv", in.readAllBytes());
        }
    }

    private List<Result> loadSamples() throws IOException {
        List<Upload> uploads = new ArrayList<>();
        for (String name : ALL) {
            uploads.add(sample(name));
        }
        // The order that people choose them in must not matter.
        Collections.reverse(uploads);
        return imports.load(uploads, "admin");
    }

    private Result load(String csv) {
        return imports.load(List.of(new Upload("test.csv", csv.getBytes(StandardCharsets.UTF_8))), "admin").get(0);
    }

    private int stock() {
        return mongo.findAll(Medicine.class).stream()
                .flatMap(m -> m.batches().stream()).mapToInt(Medicine.Batch::quantity).sum();
    }

    @Test
    void loadsTheSamplesOnce() throws IOException {
        List<Result> results = loadSamples();
        assertEquals(ALL, results.stream().map(Result::kind).toList());
        for (Result r : results) {
            assertEquals(Outcome.LOADED, r.outcome(), r.toString());
            assertTrue(r.added() > 0 && r.skipped() == 0, r.toString());
        }

        int stock = stock();
        long payments = mongo.getCollection("payments").countDocuments();
        for (Result r : loadSamples()) {
            assertTrue(r.outcome() == Outcome.LOADED && r.added() == 0 && r.skipped() > 0, r.toString());
        }
        assertEquals(stock, stock());
        assertEquals(payments, mongo.getCollection("payments").countDocuments());
    }

    @Test
    void savesWhatTheOtherServicesExpect() throws IOException {
        loadSamples();
        Document visit = mongo.getCollection("appointments").find().first();
        assertNotNull(visit);
        assertFalse(visit.containsKey("_class"));
        // appointment-service finds visits by these.
        assertNotNull(visit.get("patient", Document.class).getString("_id"));
        assertNotNull(visit.get("doctor", Document.class).getString("_id"));
        Document user = mongo.getCollection("users").find().first();
        assertNotNull(user);
        assertTrue(new BCryptPasswordEncoder().matches("Demo#2026", user.getString("password")));
    }

    @Test
    void salesAgreeWithStockPrescriptionsAndBills() throws IOException {
        for (String name : ALL.subList(0, 8)) {
            imports.load(List.of(sample(name)), "admin");
        }
        int before = stock();
        assertEquals(Outcome.LOADED, imports.load(List.of(sample("sales")), "admin").get(0).outcome());

        List<Sale> sales = mongo.findAll(Sale.class);
        int sold = 0;
        int prescribed = 0;
        for (Sale sale : sales) {
            Payment bill = mongo.findAll(Payment.class).stream()
                    .filter(p -> sale.id().equals(p.saleId())).findFirst().orElseThrow();
            assertEquals(sale.total(), bill.amount());
            assertEquals(sale.status() == SaleStatus.CANCELLED, bill.status() == PaymentStatus.CANCELLED);
            assertEquals(sale.status() == SaleStatus.CANCELLED, bill.activeSaleId() == null);
            if (sale.status() == SaleStatus.CANCELLED) {
                continue;
            }
            int units = sale.lines().stream().mapToInt(Sale.Line::quantity).sum();
            assertEquals(units, sale.lines().stream()
                    .flatMap(l -> l.portions().stream()).mapToInt(Sale.Portion::quantity).sum());
            sold += units;
            prescribed += sale.prescriptionId() == null ? 0 : units;
        }
        assertEquals(before - sold, stock());
        assertEquals(prescribed, mongo.findAll(Prescription.class).stream()
                .flatMap(p -> p.items().stream()).mapToInt(Prescription.Item::supplied).sum());
    }

    @Test
    void refusesToSellMoreThanThereIs() throws IOException {
        for (String name : ALL.subList(0, 5)) {
            imports.load(List.of(sample(name)), "admin");
        }
        int before = stock();
        String head = "ref,appointmentRef,patientEmail,medicine,quantity,status,paymentMethod,soldAt\n";
        // There are 20, and the two orders together want 21.
        Result r = load(head + "X1,,om.prakash@example.com,Rehydemo 21 g,11,HANDED_OVER,CASH,TODAY-1 10:00\n"
                + "X2,,om.prakash@example.com,Rehydemo 21 g,10,HANDED_OVER,CASH,TODAY-1 10:00\n");
        assertEquals(List.of("Row 3, quantity: only 9 are in stock. Load stock first"), r.problems());
        r = load(head + "X3,,om.prakash@example.com,Amoxidemo 500 mg,1,HANDED_OVER,CASH,TODAY-1 10:00\n");
        assertEquals(List.of("Row 2, medicine: can only be sold on a prescription"), r.problems());
        assertEquals(before, stock());
        assertEquals(0, mongo.getCollection("medicine_sales").countDocuments());
    }

    @Test
    void loadsNothingFromAFileWithAProblem() {
        Result r = load(DOCTORS + "Asha,Menon,asha@example.com,1,ENT,5,AVAILABLE\n"
                + "Averyveryverylongname,,nonsense,1,ENT,-1,BUSY\n"
                + "Asha,Menon,ASHA@example.com,1,ENT,5,AVAILABLE\n");
        assertEquals(Outcome.FAILED, r.outcome());
        assertEquals(6, r.problems().size(), r.problems().toString());
        assertEquals(0, mongo.getCollection("doctors").countDocuments());
    }

    @Test
    void stopsAtTheFirstFileThatFails() throws IOException {
        var bad = new Upload("doctors.csv", (DOCTORS + "a,b,c,d,e,f,g").getBytes(StandardCharsets.UTF_8));
        List<Result> results = imports.load(List.of(sample("patients"), bad), "admin");
        assertEquals(List.of(Outcome.FAILED, Outcome.NOT_TRIED), results.stream().map(Result::outcome).toList());
        assertEquals(0, mongo.getCollection("patients").countDocuments());
    }

    @Test
    void saysWhichColumnsAreWrong() {
        Result r = load("firstName,lastName,email,phone,years\na,b,c,d,e");
        assertEquals(List.of("The columns do not match any file. The closest is patients", "Missing: age",
                "Not expected: years"), r.problems().stream().toList());
    }

    @Test
    void loadsAMixOfFormats() throws IOException {
        List<Upload> uploads = new ArrayList<>();
        Format[] formats = Format.values();
        for (int i = 0; i < ALL.size(); i++) {
            Format format = formats[i % formats.length];
            String name = ALL.get(i);
            uploads.add(new Upload(name + "." + format.extension(),
                    SampleWriter.write(format, name, sample(name).content())));
        }
        for (Result r : imports.load(uploads, "admin")) {
            assertEquals(Outcome.LOADED, r.outcome(), r.toString());
        }
        // The same records as in CSV, so there is nothing left to add.
        for (Result r : loadSamples()) {
            assertEquals(0, r.added(), r.toString());
        }
    }

    @Test
    void loadsSeveralTablesFromOneFile() {
        String json = """
                {"logins": [{"username": "asha", "email": "asha@example.com", "role": "doctor", "password": "Demo#2026"}],
                 "doctors": [{"firstName": "Asha", "lastName": "Menon", "email": "asha@example.com", "phone": "1",
                              "speciality": "ENT", "yearsOfExperience": 5, "status": "AVAILABLE"}]}""";
        List<Result> results = imports.load(
                List.of(new Upload("all.json", json.getBytes(StandardCharsets.UTF_8))), "admin");
        assertEquals(List.of("all.json (doctors)", "all.json (logins)"),
                results.stream().map(Result::fileName).toList());
        assertTrue(results.stream().allMatch(r -> r.added() == 1), results.toString());
    }

    @Test
    void cannotAddAnAdmin() throws IOException {
        imports.load(List.of(sample("doctors")), "admin");
        Result r = load("username,email,role,password\nboss,dr.asha.menon@example.com,ADMIN,Demo#2026");
        assertEquals(List.of("Row 2, role: must be one of DOCTOR, PATIENT"), r.problems());
        assertEquals(0, mongo.getCollection("users").countDocuments());
    }
}
