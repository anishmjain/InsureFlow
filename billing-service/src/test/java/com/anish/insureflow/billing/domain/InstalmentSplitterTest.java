package com.anish.insureflow.billing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InstalmentSplitterTest {

    @Test
    void putsTheRemainderOnTheFirstInstalment() {
        // given
        BigDecimal premium = new BigDecimal("10000.00");

        // when
        List<BigDecimal> amounts = InstalmentSplitter.split(premium, 12);

        // then
        assertThat(amounts).hasSize(12);
        assertThat(amounts.getFirst()).isEqualByComparingTo("833.37");
        assertThat(amounts.subList(1, 12)).allSatisfy(
                amount -> assertThat(amount).isEqualByComparingTo("833.33"));
    }

    /** The rule that must always hold. The awkward amounts are where a wrong split shows up. */
    @ParameterizedTest(name = "{0} over {1}")
    @CsvSource({
            "12000.00, 12",
            "10000.00, 12",
            "9999.99, 4",
            "100.01, 12",
            "0.05, 12",
            "0.00, 12",
            "100.00, 1"
    })
    void addsUpToThePremiumExactly(BigDecimal premium, int count) {
        List<BigDecimal> amounts = InstalmentSplitter.split(premium, count);

        BigDecimal sum = amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo(premium);
    }

    @ParameterizedTest(name = "{0} over {1}")
    @CsvSource({"10000.00, 12", "20000.00, 12", "0.05, 12", "100.01, 4"})
    void neverMakesTheFirstInstalmentTheSmallest(BigDecimal premium, int count) {
        List<BigDecimal> amounts = InstalmentSplitter.split(premium, count);

        assertThat(amounts.getFirst()).isGreaterThanOrEqualTo(amounts.getLast());
    }
}