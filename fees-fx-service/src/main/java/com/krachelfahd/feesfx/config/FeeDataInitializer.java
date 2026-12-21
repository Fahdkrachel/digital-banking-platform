package com.krachelfahd.feesfx.config;

import com.krachelfahd.feesfx.model.*;
import com.krachelfahd.feesfx.repository.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

@Component
public class FeeDataInitializer implements ApplicationRunner {
    private final FeeRuleRepository rules;
    private final ExchangeRateRepository rates;

    public FeeDataInitializer(FeeRuleRepository rules, ExchangeRateRepository rates) {
        this.rules = rules; this.rates = rates;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (Currency c : Currency.values()) {
            if (!rates.existsById(c)) {
                rates.save(new ExchangeRate(c, n(switch (c) {
                    case MAD -> "1"; case EUR -> "10.80"; case USD -> "9.90";
                })));
            }
            String suffix = "_" + c;
            add("INTERNAL" + suffix, FeeType.INTERNAL_TRANSFER, c, null, null, "0", "0", null, null);
            add("INCOMING" + suffix, FeeType.INCOMING_TRANSFER, c, null, null, "0", "0", null, null);
            add("ATM_KBANK" + suffix, FeeType.ATM_KBANK, c, null, null, "0", "0", null, null);
            add("CARD_DOMESTIC" + suffix, FeeType.CARD_DOMESTIC, c, null, null, "0", "0", null, null);
            add("INTERNATIONAL" + suffix, FeeType.INTERNATIONAL_TRANSFER, c, null, null, "0", "0.005",
                    switch (c) { case MAD -> "80"; case EUR -> "7.50"; case USD -> "8"; },
                    switch (c) { case MAD -> "400"; case EUR -> "37"; case USD -> "40"; });
            add("ATM_OTHER" + suffix, FeeType.ATM_OTHER_MOROCCAN_BANK, c, null, null,
                    switch (c) { case MAD -> "6"; case EUR -> "0.55"; case USD -> "0.60"; }, "0", null, null);
            add("ATM_ABROAD" + suffix, FeeType.ATM_ABROAD, c, null, null,
                    switch (c) { case MAD -> "25"; case EUR -> "2.30"; case USD -> "2.50"; }, "0.015", null, null);
            add("CARD_INT" + suffix, FeeType.CARD_INTERNATIONAL, c, null, null, "0", "0.015",
                    c == Currency.MAD ? "10" : "1", null);
            add("MONTHLY_ESSENTIEL" + suffix, FeeType.MONTHLY_ESSENTIEL, c, null, null,
                    c == Currency.MAD ? "20" : "2", "0", null, null);
            add("MONTHLY_PREMIUM" + suffix, FeeType.MONTHLY_PREMIUM, c, null, null,
                    switch (c) { case MAD -> "60"; case EUR -> "5"; case USD -> "6"; }, "0", null, null);
            add("MONTHLY_EPARGNE" + suffix, FeeType.MONTHLY_EPARGNE, c, null, null, "0", "0", null, null);
        }
        add("MONTHLY_PRO_MAD", FeeType.MONTHLY_PRO, Currency.MAD, null, null, "90", "0", null, null);
        add("NATIONAL_1", FeeType.NATIONAL_TRANSFER, Currency.MAD, null, "5000", "3", "0", null, null);
        add("NATIONAL_2", FeeType.NATIONAL_TRANSFER, Currency.MAD, "5000", "50000", "10", "0", null, null);
        add("NATIONAL_3", FeeType.NATIONAL_TRANSFER, Currency.MAD, "50000", null, "25", "0", null, null);
    }

    private void add(String code, FeeType type, Currency currency, String lower, String upper,
                     String fixed, String rate, String minimum, String maximum) {
        if (!rules.existsById(code)) {
            rules.save(new FeeRule(code, type, currency, n(lower), n(upper), n(fixed), n(rate), n(minimum), n(maximum)));
        }
    }
    private BigDecimal n(String value) { return value == null ? null : new BigDecimal(value); }
}
