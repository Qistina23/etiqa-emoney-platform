package com.etiqa.emoney.wallet.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;

/**
 * Small helper for formatting Ringgit amounts consistently across the wallet UI.
 */
public final class Money {

    private Money() {
    }

    public static String format(BigDecimal amount) {
        if (amount == null) {
            return "0.00";
        }
        DecimalFormat df = new DecimalFormat("#,##0.00");
        return df.format(amount.abs().setScale(2, RoundingMode.HALF_UP));
    }

    /** Signed format used in transaction lists, e.g. "+RM300.00" / "-RM100.00". */
    public static String signed(BigDecimal amount) {
        if (amount == null) {
            return "RM0.00";
        }
        String sign = amount.signum() < 0 ? "-" : "+";
        return sign + "RM" + format(amount);
    }
}
