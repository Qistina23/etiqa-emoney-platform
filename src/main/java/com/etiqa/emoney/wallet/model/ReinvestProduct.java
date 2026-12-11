package com.etiqa.emoney.wallet.model;

import java.math.BigDecimal;

/**
 * An Etiqa product the customer can reinvest wallet funds into (UC-008).
 *
 * @param code         product code
 * @param name         product name
 * @param category     Takaful / Insurance / Investment-linked
 * @param description  short marketing description
 * @param minAmount    minimum reinvestment amount
 * @param eligibility  ELIGIBLE, NOT_ELIGIBLE or PENDING_INFO (UC-009 outcome)
 * @param eligibilityNote explanation shown to the customer
 * @param icon         bootstrap icon name
 */
public record ReinvestProduct(
        String code,
        String name,
        String category,
        String description,
        BigDecimal minAmount,
        String eligibility,
        String eligibilityNote,
        String icon) {

    public String formattedMin() {
        return "RM" + Money.format(minAmount);
    }

    public boolean isEligible() {
        return "ELIGIBLE".equals(eligibility);
    }
}
