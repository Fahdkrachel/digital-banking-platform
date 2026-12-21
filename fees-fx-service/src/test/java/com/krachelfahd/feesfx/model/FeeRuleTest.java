package com.krachelfahd.feesfx.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class FeeRuleTest {

    @Test
    void matches_returnsTrueForAnyAmountWhenUnbounded() {
        FeeRule rule = new FeeRule(
                "FLAT", FeeType.INTERNAL_TRANSFER, Currency.MAD,
                null, null, BigDecimal.ZERO, BigDecimal.ZERO, null, null
        );

        assertThat(rule.matches(BigDecimal.ZERO)).isTrue();
        assertThat(rule.matches(new BigDecimal("1000000.00"))).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "0.00, true",
            "5000.00, true",
            "5000.01, false"
    })
    void matches_respectsUpperInclusiveBoundOnly(BigDecimal amount, boolean expected) {
        FeeRule rule = new FeeRule(
                "NATIONAL_1", FeeType.NATIONAL_TRANSFER, Currency.MAD,
                null, new BigDecimal("5000"), new BigDecimal("3"), BigDecimal.ZERO, null, null
        );

        assertThat(rule.matches(amount)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "5000.00, false",
            "5000.01, true",
            "50000.00, true",
            "50000.01, false"
    })
    void matches_respectsBothLowerExclusiveAndUpperInclusiveBounds(BigDecimal amount, boolean expected) {
        FeeRule rule = new FeeRule(
                "NATIONAL_2", FeeType.NATIONAL_TRANSFER, Currency.MAD,
                new BigDecimal("5000"), new BigDecimal("50000"), new BigDecimal("10"), BigDecimal.ZERO, null, null
        );

        assertThat(rule.matches(amount)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "50000.00, false",
            "50000.01, true",
            "250000.00, true"
    })
    void matches_respectsLowerExclusiveBoundOnly(BigDecimal amount, boolean expected) {
        FeeRule rule = new FeeRule(
                "NATIONAL_3", FeeType.NATIONAL_TRANSFER, Currency.MAD,
                new BigDecimal("50000"), null, new BigDecimal("25"), BigDecimal.ZERO, null, null
        );

        assertThat(rule.matches(amount)).isEqualTo(expected);
    }
}
