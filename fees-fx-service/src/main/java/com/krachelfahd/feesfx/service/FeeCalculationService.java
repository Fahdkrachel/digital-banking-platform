package com.krachelfahd.feesfx.service;

import com.krachelfahd.feesfx.dto.FxDtos.*;
import com.krachelfahd.feesfx.model.*;
import com.krachelfahd.feesfx.repository.FeeRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@Transactional(readOnly = true)
public class FeeCalculationService {
    private final FeeRuleRepository rules;
    private final CurrencyConversionService conversion;
    public FeeCalculationService(FeeRuleRepository rules, CurrencyConversionService conversion) {
        this.rules = rules; this.conversion = conversion;
    }
    public FeeResponse calculate(FeeRequest request) {
        // Les tranches nationales sont exprimées en MAD.
        Currency ruleCurrency = request.type() == FeeType.NATIONAL_TRANSFER ? Currency.MAD : request.currency();
        BigDecimal ruleAmount = conversion.convert(request.amount(), request.currency(), ruleCurrency);
        FeeRule rule = rules.findByTypeAndCurrency(request.type(), ruleCurrency).stream()
                .filter(r -> r.matches(ruleAmount)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Aucun tarif applicable"));
        BigDecimal fee = rule.getFixedFee().add(ruleAmount.multiply(rule.getRate()));
        if (rule.getMinimum() != null) fee = fee.max(rule.getMinimum());
        if (rule.getMaximum() != null) fee = fee.min(rule.getMaximum());
        fee = fee.setScale(2, RoundingMode.HALF_UP);
        fee = conversion.convert(fee, ruleCurrency, request.currency());
        return new FeeResponse(rule.getCode(), request.type(), request.currency(), request.amount(), fee,
                request.amount().add(fee).setScale(2, RoundingMode.HALF_UP));
    }
}
