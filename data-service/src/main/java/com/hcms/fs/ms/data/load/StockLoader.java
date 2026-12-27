package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.required;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Medicine;
import com.hcms.fs.ms.data.model.Medicine.Batch;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/** Adds batches to medicines. */
@Component
@Order(5)
public class StockLoader implements Loader {

    private record NewBatch(String medicineId, Batch batch) {
    }

    private final Records records;
    private final MongoTemplate mongo;

    public StockLoader(Records records, MongoTemplate mongo) {
        this.records = records;
        this.mongo = mongo;
    }

    @Override
    public String name() {
        return "stock";
    }

    @Override
    public String about() {
        return "Batches of medicines that are already loaded. A batch number the medicine already has is skipped.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("medicine", "Its name and strength, such as Demomol 500 mg"),
                required("batchNumber", ""),
                required("expiry", "Such as 2027-06, or MONTH+6"),
                required("mrp", "Rupees for one pack"),
                required("quantity", "In units, such as tablets, not packs"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        var medicines = new Records.Medicines(records);
        var unique = new DataFile.Unique();
        List<NewBatch> added = new ArrayList<>();
        int skipped = 0;
        for (Row row : file.rows()) {
            Medicine medicine = medicines.find(row, "medicine");
            String number = row.text("batchNumber", 30);
            String expiry = row.month("expiry");
            Long mrp = row.rupees("mrp");
            Integer quantity = row.integer("quantity", 1, 100_000);
            if (!row.ok()) {
                continue;
            }
            unique.check(row, "batchNumber", medicine.id() + number);
            if (medicine.batches().stream().anyMatch(b -> b.number().equalsIgnoreCase(number))) {
                skipped++;
            } else {
                added.add(new NewBatch(medicine.id(),
                        new Batch(UUID.randomUUID().toString(), number, expiry, mrp, quantity)));
            }
        }
        file.requireValid();
        for (NewBatch b : added) {
            // The version makes pharmacy-service notice the change if it is saving the medicine right now.
            mongo.updateFirst(query(where("_id").is(b.medicineId())),
                    new Update().push("batches", b.batch()).inc("version", 1), Medicine.class);
        }
        return new Loaded(added.size(), skipped);
    }
}
