package com.krachelfahd.feesfx.service;

import com.krachelfahd.feesfx.dto.FxDtos.FeeRequest;
import com.krachelfahd.feesfx.dto.FxDtos.FeeResponse;
import com.krachelfahd.feesfx.model.Currency;
import com.krachelfahd.feesfx.model.FeeRule;
import com.krachelfahd.feesfx.model.FeeType;
import com.krachelfahd.feesfx.repository.FeeRuleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeeCalculationServiceTest {

    @Mock
    private FeeRuleRepository rules;

    @Mock
    private CurrencyConversionService conversion;

    @InjectMocks
    private FeeCalculationService service;

    @Test
    void calculate_fixedFeeOnly() {
        BigDecimal amount = new BigDecimal("500.00");
        BigDecimal expectedFee = new BigDecimal("6.00");
        FeeRule rule = new FeeRule(
                "ATM_OTHER_MAD", FeeType.ATM_OTHER_MOROCCAN_BANK, Currency.MAD,
                null, null, new BigDecimal("6"), BigDecimal.ZERO, null, null
        );
        when(conversion.convert(amount, Currency.MAD, Currency.MAD)).thenReturn(amount);
        when(rules.findByTypeAndCurrency(FeeType.ATM_OTHER_MOROCCAN_BANK, Currency.MAD)).thenReturn(List.of(rule));
        when(conversion.convert(expectedFee, Currency.MAD, Currency.MAD)).thenReturn(expectedFee);

        FeeResponse response = service.calculate(new FeeRequest(FeeType.ATM_OTHER_MOROCCAN_BANK, amount, Currency.MAD));

        assertThat(response.ruleCode()).isEqualTo("ATM_OTHER_MAD");
        assertThat(response.fee()).isEqualByComparingTo("6.00");
        assertThat(response.total()).isEqualByComparingTo("506.00");
    }

    @Test
    void calculate_percentageFeeWithinMinAndMax() {
        BigDecimal amount = new BigDecimal("20000.00");
        BigDecimal expectedFee = new BigDecimal("100.00");
        FeeRule rule = new FeeRule(
                "INTERNATIONAL_MAD", FeeType.INTERNATIONAL_TRANSFER, Currency.MAD,
                null, null, BigDecimal.ZERO, new BigDecimal("0.005"),
                new BigDecimal("80"), new BigDecimal("400")
        );
        when(conversion.convert(amount, Currency.MAD, Currency.MAD)).thenReturn(amount);
        when(rules.findByTypeAndCurrency(FeeType.INTERNATIONAL_TRANSFER, Currency.MAD)).thenReturn(List.of(rule));
        when(conversion.convert(expectedFee, Currency.MAD, Currency.MAD)).thenReturn(expectedFee);

        FeeResponse response = service.calculate(new FeeRequest(FeeType.INTERNATIONAL_TRANSFER, amount, Currency.MAD));

        assertThat(response.fee()).isEqualByComparingTo("100.00");
        assertThat(response.total()).isEqualByComparingTo("20100.00");
    }

    @Test
    void calculate_appliesMinimumFeeWhenComputedFeeIsLower() {
        BigDecimal amount = new BigDecimal("1000.00");
        BigDecimal expectedFee = new BigDecimal("80.00");
        FeeRule rule = new FeeRule(
                "INTERNATIONAL_MAD", FeeType.INTERNATIONAL_TRANSFER, Currency.MAD,
                null, null, BigDecimal.ZERO, new BigDecimal("0.005"),
                new BigDecimal("80"), new BigDecimal("400")
        );
        when(conversion.convert(amount, Currency.MAD, Currency.MAD)).thenReturn(amount);
        when(rules.findByTypeAndCurrency(FeeType.INTERNATIONAL_TRANSFER, Currency.MAD)).thenReturn(List.of(rule));
        when(conversion.convert(expectedFee, Currency.MAD, Currency.MAD)).thenReturn(expectedFee);

        FeeResponse response = service.calculate(new FeeRequest(FeeType.INTERNATIONAL_TRANSFER, amount, Currency.MAD));

        assertThat(response.fee()).isEqualByComparingTo("80.00");
        assertThat(response.total()).isEqualByComparingTo("1080.00");
    }

    @Test
    void calculate_appliesMaximumFeeWhenComputedFeeIsHigher() {
        BigDecimal amount = new BigDecimal("100000.00");
        BigDecimal expectedFee = new BigDecimal("400.00");
        FeeRule rule = new FeeRule(
                "INTERNATIONAL_MAD", FeeType.INTERNATIONAL_TRANSFER, Currency.MAD,
                null, null, BigDecimal.ZERO, new BigDecimal("0.005"),
                new BigDecimal("80"), new BigDecimal("400")
        );
        when(conversion.convert(amount, Currency.MAD, Currency.MAD)).thenReturn(amount);
        when(rules.findByTypeAndCurrency(FeeType.INTERNATIONAL_TRANSFER, Currency.MAD)).thenReturn(List.of(rule));
        when(conversion.convert(expectedFee, Currency.MAD, Currency.MAD)).thenReturn(expectedFee);

        FeeResponse response = service.calculate(new FeeRequest(FeeType.INTERNATIONAL_TRANSFER, amount, Currency.MAD));

        assertThat(response.fee()).isEqualByComparingTo("400.00");
        assertThat(response.total()).isEqualByComparingTo("100400.00");
    }

    @Test
    void calculate_fixedPlusPercentageFeeRoundedHalfUp() {
        BigDecimal amount = new BigDecimal("1000.33");
        // 25 + 1000.33 * 0.015 = 40.00495 -> 40.00
        BigDecimal expectedFee = new BigDecimal("40.00");
        FeeRule rule = new FeeRule(
                "ATM_ABROAD_MAD", FeeType.ATM_ABROAD, Currency.MAD,
                null, null, new BigDecimal("25"), new BigDecimal("0.015"), null, null
        );
        when(conversion.convert(amount, Currency.MAD, Currency.MAD)).thenReturn(amount);
        when(rules.findByTypeAndCurrency(FeeType.ATM_ABROAD, Currency.MAD)).thenReturn(List.of(rule));
        when(conversion.convert(expectedFee, Currency.MAD, Currency.MAD)).thenReturn(expectedFee);

        FeeResponse response = service.calculate(new FeeRequest(FeeType.ATM_ABROAD, amount, Currency.MAD));

        assertThat(response.fee()).isEqualByComparingTo("40.00");
        assertThat(response.total()).isEqualByComparingTo("1040.33");
    }

    @Test
    void calculate_nationalTransferInEurUsesMadBracketsAndConvertsFeeBack() {
        BigDecimal eurAmount = new BigDecimal("1000.00");
        BigDecimal madAmount = new BigDecimal("10800.00");
        BigDecimal madFee = new BigDecimal("10.00");
        BigDecimal eurFee = new BigDecimal("0.93");

        FeeRule tier1 = new FeeRule("NATIONAL_1", FeeType.NATIONAL_TRANSFER, Currency.MAD,
                null, new BigDecimal("5000"), new BigDecimal("3"), BigDecimal.ZERO, null, null);
        FeeRule tier2 = new FeeRule("NATIONAL_2", FeeType.NATIONAL_TRANSFER, Currency.MAD,
                new BigDecimal("5000"), new BigDecimal("50000"), new BigDecimal("10"), BigDecimal.ZERO, null, null);

        when(conversion.convert(eurAmount, Currency.EUR, Currency.MAD)).thenReturn(madAmount);
        when(rules.findByTypeAndCurrency(FeeType.NATIONAL_TRANSFER, Currency.MAD)).thenReturn(List.of(tier1, tier2));
        when(conversion.convert(madFee, Currency.MAD, Currency.EUR)).thenReturn(eurFee);

        FeeResponse response = service.calculate(new FeeRequest(FeeType.NATIONAL_TRANSFER, eurAmount, Currency.EUR));

        assertThat(response.ruleCode()).isEqualTo("NATIONAL_2");
        assertThat(response.currency()).isEqualTo(Currency.EUR);
        assertThat(response.fee()).isEqualByComparingTo("0.93");
        assertThat(response.total()).isEqualByComparingTo("1000.93");
    }

    @Test
    void calculate_throwsIllegalArgumentExceptionWhenNoRuleMatches() {
        BigDecimal amount = new BigDecimal("100.00");
        when(conversion.convert(amount, Currency.EUR, Currency.EUR)).thenReturn(amount);
        when(rules.findByTypeAndCurrency(FeeType.MONTHLY_PRO, Currency.EUR)).thenReturn(List.of());

        assertThatThrownBy(() -> service.calculate(new FeeRequest(FeeType.MONTHLY_PRO, amount, Currency.EUR)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Aucun tarif applicable");
    }
}
