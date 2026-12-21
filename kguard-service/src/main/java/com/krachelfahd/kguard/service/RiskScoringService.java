package com.krachelfahd.kguard.service;

import com.krachelfahd.kguard.dto.RiskDtos.Assess;
import com.krachelfahd.kguard.model.RiskAssessment;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class RiskScoringService {
    public record Score(int value,String signals) {}
    public Score score(Assess request,List<RiskAssessment> history,Instant now) {
        List<String> signals=new ArrayList<>();
        int score=0;
        if (request.beneficiary()!=null && !request.beneficiary().isBlank() &&
                history.stream().noneMatch(h -> request.beneficiary().equalsIgnoreCase(h.getBeneficiary()))) {
            score+=20; signals.add("Nouveau bénéficiaire +20");
        }
        if (request.operationType().endsWith("TRANSFER") && request.beneficiary()!=null && history.stream()
                .anyMatch(h -> request.beneficiary().equalsIgnoreCase(h.getBeneficiary())
                        && request.amountMad().compareTo(h.getAmountMad())==0
                        && !h.getCreatedAt().isBefore(now.minusSeconds(600))
                        && !h.getCreatedAt().isAfter(now))) {
            score+=30; signals.add("Doublon possible REG-009 +30");
        }
        if (request.amountMad().compareTo(new BigDecimal("50000"))>=0) {
            score+=35; signals.add("Montant très élevé +35");
        } else if (request.amountMad().compareTo(new BigDecimal("10000"))>=0) {
            score+=20; signals.add("Montant élevé +20");
        }
        if (!history.isEmpty()) {
            BigDecimal sum=history.stream().map(RiskAssessment::getAmountMad).reduce(BigDecimal.ZERO,BigDecimal::add);
            if (request.amountMad().multiply(BigDecimal.valueOf(history.size())).compareTo(sum.multiply(BigDecimal.valueOf(3)))>0) {
                score+=20; signals.add("Écart aux montants habituels +20");
            }
        }
        if (history.stream().filter(h -> !h.getCreatedAt().isBefore(now.minusSeconds(600))
                && !h.getCreatedAt().isAfter(now)).count()>=3) {
            score+=20; signals.add("Opérations rapprochées +20");
        }
        int hour=now.atZone(ZoneId.of("Africa/Casablanca")).getHour();
        if (hour<6 || hour>=23) { score+=10; signals.add("Horaire inhabituel +10"); }
        if (request.location()!=null && request.usualLocation()!=null &&
                !request.location().equalsIgnoreCase(request.usualLocation())) {
            score+=15; signals.add("Localisation inhabituelle +15");
        }
        return new Score(Math.min(100,score),String.join("; ",signals));
    }
}
