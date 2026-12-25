package com.hcms.fs.ms.pharmacy.medicine;

import com.hcms.fs.ms.pharmacy.AppException;
import com.hcms.fs.ms.pharmacy.store.Entity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * A medicine that the pharmacy sells, with its stock. The batches are kept inside it, so that one save
 * changes all of its stock at once.
 *
 * @param name         the brand name
 * @param genericName  the salt or salts in it
 * @param packSize     units in one pack, such as 10 for a strip of 10 tablets, or 1 for a bottle
 * @param reorderLevel warn when this many units or fewer are left
 * @param active       false once the pharmacy stops selling it
 */
@Document("medicines")
public record Medicine(
        @Id String id,
        long version,
        String name,
        String genericName,
        String strength,
        Form form,
        int packSize,
        String manufacturer,
        boolean prescriptionOnly,
        int reorderLevel,
        boolean active,
        List<Batch> batches) implements Entity<Medicine> {

    /** Units taken from one batch. */
    public record Portion(String batchId, String batchNumber, String expiry, long mrp, int quantity) {
    }

    @Override
    public Medicine withVersion(long version) {
        return new Medicine(id, version, name, genericName, strength, form, packSize, manufacturer,
                prescriptionOnly, reorderLevel, active, batches);
    }

    Medicine withBatches(List<Batch> batches) {
        return new Medicine(id, version, name, genericName, strength, form, packSize, manufacturer,
                prescriptionOnly, reorderLevel, active, List.copyOf(batches));
    }

    public String label() {
        return name + " " + strength;
    }

    /** The same salt, strength and form, so it does the same as the other one. */
    public boolean isEquivalentTo(Medicine other) {
        return form == other.form
                && plain(genericName).equals(plain(other.genericName))
                && plain(strength).equals(plain(other.strength));
    }

    /** Units that can be sold in the given month. */
    public int available(String month) {
        return usable(month).stream().mapToInt(Batch::quantity).sum();
    }

    /** The MRP of the pack that would be sold next. */
    public Optional<Long> price(String month) {
        return usable(month).stream().findFirst().map(Batch::mrp);
    }

    /** Chooses which batches to sell from: those that expire first. */
    public List<Portion> choose(int quantity, String month) {
        List<Portion> portions = new ArrayList<>();
        int needed = quantity;
        for (Batch batch : usable(month)) {
            int taken = Math.min(needed, batch.quantity());
            if (taken > 0) {
                portions.add(new Portion(batch.id(), batch.number(), batch.expiry(), batch.mrp(), taken));
                needed -= taken;
            }
        }
        if (needed > 0) {
            throw AppException.conflict("Only " + (quantity - needed) + " of " + label() + " are in stock");
        }
        return portions;
    }

    /** The price of some units in paise. Rounded down, so that part of a pack never costs more than its MRP. */
    public long cost(List<Portion> portions) {
        return portions.stream().mapToLong(p -> p.mrp() * p.quantity() / packSize).sum();
    }

    Medicine take(List<Portion> portions) {
        return move(portions, -1);
    }

    Medicine putBack(List<Portion> portions) {
        return move(portions, 1);
    }

    private Medicine move(List<Portion> portions, int direction) {
        return withBatches(batches.stream()
                .map(b -> b.add(direction * portions.stream()
                        .filter(p -> p.batchId().equals(b.id()))
                        .mapToInt(Portion::quantity)
                        .sum()))
                .toList());
    }

    private List<Batch> usable(String month) {
        return batches.stream()
                .filter(b -> b.isUsable(month))
                .sorted(Comparator.comparing(Batch::expiry))
                .toList();
    }

    /** Ignores spaces and capitals, so that "500 mg" and "500MG" are the same. */
    private static String plain(String text) {
        return text.toLowerCase().replaceAll("\\s+", "");
    }
}
