package com.anish.insureflow.billing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Splits a premium into instalments that add up to it exactly. */
public final class InstalmentSplitter {

    private InstalmentSplitter() {
    }

    public static List<BigDecimal> split(BigDecimal total, int count) {
        // Rounded down, so the instalments can never add up to more than the total.
        BigDecimal base = total.divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
        // The first takes whatever rounding left over. It equals base when nothing is.
        BigDecimal first = total.subtract(base.multiply(BigDecimal.valueOf(count - 1)));

        List<BigDecimal> amounts = new ArrayList<>();
        amounts.add(first);
        for (int i = 1; i < count; i++) {
            amounts.add(base);
        }
        return amounts;
    }
}
