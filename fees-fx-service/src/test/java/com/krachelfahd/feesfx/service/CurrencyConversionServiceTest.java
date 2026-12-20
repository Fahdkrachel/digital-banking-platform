package com.krachelfahd.feesfx.service;

import com.krachelfahd.feesfx.model.Currency;
import com.krachelfahd.feesfx.model.ExchangeRate;
import com.krachelfahd.feesfx.repository.ExchangeRateRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CurrencyConversionServiceTest {

    @Mock
    private ExchangeRateRepository rates;

    @InjectMocks
    private CurrencyConversionService service;

    @Test
    void convert_sameCurrencyRoundsHalfUpWithoutRepositoryLookup() {
        BigDecimal result = service.convert(new BigDecimal("10.125"), Currency.MAD, Currency.MAD);

        assertThat(result).isEqualTo(new BigDecimal("10.13"));
        verifyNoInteractions(rates);
    }

    @Test
    void convert_eurToMad() {
        when(rates.findById(Currency.EUR)).thenReturn(Optional.of(new ExchangeRate(Currency.EUR, new BigDecimal("10.80"))));
        when(rates.findById(Currency.MAD)).thenReturn(Optional.of(new ExchangeRate(Currency.MAD, BigDecimal.ONE)));

        BigDecimal result = service.convert(new BigDecimal("100.00"), Currency.EUR, Currency.MAD);

        assertThat(result).isEqualTo(new BigDecimal("1080.00"));
    }

    @Test
    void convert_madToEurRoundsHalfUp() {
        when(rates.findById(Currency.MAD)).thenReturn(Optional.of(new ExchangeRate(Currency.MAD, BigDecimal.ONE)));
        when(rates.findById(Currency.EUR)).thenReturn(Optional.of(new ExchangeRate(Currency.EUR, new BigDecimal("10.80"))));

        BigDecimal result = service.convert(new BigDecimal("100.00"), Currency.MAD, Currency.EUR);

        assertThat(result).isEqualTo(new BigDecimal("9.26"));
    }

    @Test
    void convert_eurToUsdViaMad() {
        when(rates.findById(Currency.EUR)).thenReturn(Optional.of(new ExchangeRate(Currency.EUR, new BigDecimal("10.80"))));
        when(rates.findById(Currency.USD)).thenReturn(Optional.of(new ExchangeRate(Currency.USD, new BigDecimal("9.90"))));

        BigDecimal result = service.convert(new BigDecimal("100.00"), Currency.EUR, Currency.USD);

        assertThat(result).isEqualTo(new BigDecimal("109.09"));
    }

    @Test
    void convert_throwsWhenSourceRateMissing() {
        when(rates.findById(Currency.EUR)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.convert(new BigDecimal("50.00"), Currency.EUR, Currency.MAD))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EUR");
    }

    @Test
    void convert_throwsWhenTargetRateMissing() {
        when(rates.findById(Currency.MAD)).thenReturn(Optional.of(new ExchangeRate(Currency.MAD, BigDecimal.ONE)));
        when(rates.findById(Currency.USD)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.convert(new BigDecimal("50.00"), Currency.MAD, Currency.USD))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("USD");
    }
}
