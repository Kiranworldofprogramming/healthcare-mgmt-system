package com.hcms.fs.ms.ai.hospital;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Map;

/**
 * What patients paid in one month, added up by payment-service. Amounts are in paise.
 *
 * @param testAmount the part of the total that was paid in demo mode, so no money moved
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MonthlyPayments(
        String currency, long total, int payments, long testAmount, Map<String, Long> byMethod) {
}
