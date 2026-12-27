package com.hcms.fs.ms.payment.model;

import java.time.YearMonth;
import java.util.Map;

/**
 * What patients paid in one month. Amounts are in paise.
 *
 * @param total      everything paid, including testAmount
 * @param testAmount the part that was paid in demo mode, so no money moved
 * @param byMethod   the total for each method that was used
 */
public record MonthlySummary(
        YearMonth month, String currency, long total, int payments, long testAmount,
        Map<PaymentMethod, Long> byMethod) {
}
