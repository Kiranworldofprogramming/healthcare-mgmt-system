package com.hcms.fs.ms.data.model;

import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The same fields as in pharmacy-service. The version goes up with every change. */
@Document("medicines")
public record Medicine(
        @Id String id, long version, String name, String genericName, String strength, Form form, int packSize,
        String manufacturer, boolean prescriptionOnly, int reorderLevel, boolean active, List<Batch> batches) {

    /**
     * @param expiry   such as 2027-06
     * @param mrp      in paise for one pack
     * @param quantity in units, such as tablets
     */
    public record Batch(@Id String id, String number, String expiry, long mrp, int quantity) {
    }

    public String label() {
        return name + " " + strength;
    }
}
