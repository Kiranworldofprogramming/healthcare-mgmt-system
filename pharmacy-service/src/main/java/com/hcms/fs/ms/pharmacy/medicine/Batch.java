package com.hcms.fs.ms.pharmacy.medicine;

/**
 * Packs that arrived together. The price is here because the MRP is printed on each pack, so it can differ
 * between batches.
 *
 * @param expiry   the last month in which it may be used, such as 2027-06
 * @param mrp      in paise for one pack, including tax
 * @param quantity in units, such as tablets or bottles
 */
public record Batch(String id, String number, String expiry, long mrp, int quantity) {

    /** @param month such as 2026-12 */
    public boolean isUsable(String month) {
        return quantity > 0 && expiry.compareTo(month) >= 0;
    }

    Batch add(int change) {
        return new Batch(id, number, expiry, mrp, quantity + change);
    }
}
