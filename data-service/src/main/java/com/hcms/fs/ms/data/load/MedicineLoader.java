package com.hcms.fs.ms.data.load;

import static com.hcms.fs.ms.data.load.Loader.Column.required;

import com.hcms.fs.ms.data.file.DataFile;
import com.hcms.fs.ms.data.file.Row;
import com.hcms.fs.ms.data.model.Form;
import com.hcms.fs.ms.data.model.Medicine;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(4)
public class MedicineLoader implements Loader {

    private final Records records;

    public MedicineLoader(Records records) {
        this.records = records;
    }

    @Override
    public String name() {
        return "medicines";
    }

    @Override
    public String about() {
        return "What the pharmacy sells, without stock. "
                + "The same name, strength, form and pack size is skipped.";
    }

    @Override
    public List<Column> columns() {
        return List.of(
                required("name", "The brand name"),
                required("genericName", "The salt or salts in it"),
                required("strength", "Such as 500 mg"),
                required("form", "TABLET, CAPSULE, SYRUP, INJECTION, CREAM, DROPS, INHALER or OTHER"),
                required("packSize", "Units in one pack, such as 10 for a strip, or 1 for a bottle"),
                required("manufacturer", ""),
                required("prescriptionOnly", "yes or no"),
                required("reorderLevel", "Warn when this many units or fewer are left"),
                required("active", "yes, or no if it is no longer sold"));
    }

    @Override
    public Loaded load(DataFile file, String admin) {
        var existing = records.by(Medicine.class, MedicineLoader::key);
        var unique = new DataFile.Unique();
        List<Medicine> added = new ArrayList<>();
        int skipped = 0;
        for (Row row : file.rows()) {
            String name = row.text("name", 80);
            String genericName = row.text("genericName", 150);
            String strength = row.text("strength", 50);
            Form form = row.choice("form", Form.class);
            Integer packSize = row.integer("packSize", 1, 1000);
            String manufacturer = row.text("manufacturer", 80);
            Boolean prescriptionOnly = row.yesOrNo("prescriptionOnly");
            Integer reorderLevel = row.integer("reorderLevel", 0, 100_000);
            Boolean active = row.yesOrNo("active");
            if (!row.ok()) {
                continue;
            }
            var medicine = new Medicine(UUID.randomUUID().toString(), 0, name, genericName, strength, form,
                    packSize, manufacturer, prescriptionOnly, reorderLevel, active, List.of());
            unique.check(row, "name", key(medicine));
            if (existing.containsKey(key(medicine))) {
                skipped++;
            } else {
                added.add(medicine);
            }
        }
        file.requireValid();
        records.insert(added);
        return new Loaded(added.size(), skipped);
    }

    private static String key(Medicine m) {
        return (m.name() + "|" + m.strength().replaceAll("\\s+", "") + "|" + m.form() + "|" + m.packSize())
                .toLowerCase();
    }
}
