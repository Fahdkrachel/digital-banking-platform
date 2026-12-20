package com.krachelfahd.feesfx.config;

import com.krachelfahd.feesfx.model.Currency;
import com.krachelfahd.feesfx.model.ExchangeRate;
import com.krachelfahd.feesfx.model.FeeRule;
import com.krachelfahd.feesfx.repository.ExchangeRateRepository;
import com.krachelfahd.feesfx.repository.FeeRuleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeeDataInitializerTest {

    @Mock
    private FeeRuleRepository rules;

    @Mock
    private ExchangeRateRepository rates;

    @InjectMocks
    private FeeDataInitializer initializer;

    @Test
    void run_seedsAllRatesAndRulesWhenRepositoriesAreEmpty() {
        when(rates.existsById(any(Currency.class))).thenReturn(false);
        when(rules.existsById(anyString())).thenReturn(false);

        initializer.run(new DefaultApplicationArguments());

        verify(rates, times(3)).save(any(ExchangeRate.class));
        // 11 rules x 3 currencies + MONTHLY_PRO_MAD + 3 national tiers = 37
        verify(rules, times(37)).save(any(FeeRule.class));
    }

    @Test
    void run_doesNotOverwriteExistingRatesAndRules() {
        when(rates.existsById(any(Currency.class))).thenReturn(true);
        when(rules.existsById(anyString())).thenReturn(true);

        initializer.run(new DefaultApplicationArguments());

        verify(rates, never()).save(any(ExchangeRate.class));
        verify(rules, never()).save(any(FeeRule.class));
    }
}
