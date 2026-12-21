package com.krachelfahd.kguard.service;

import com.krachelfahd.kguard.dto.RiskDtos.Assess;
import com.krachelfahd.kguard.model.RiskAssessment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RiskScoringServiceTest {

    private final RiskScoringService scoring = new RiskScoringService();

    private Instant casablancaTime(int hour) {
        return ZonedDateTime.of(2026, 1, 15, hour, 0, 0, 0, ZoneId.of("Africa/Casablanca")).toInstant();
    }

    private RiskAssessment historyItem(String id, String beneficiary, String amount, Instant at) {
        return new RiskAssessment(id, "ACC-1", beneficiary, "NATIONAL_TRANSFER",
                new BigDecimal(amount), 10, "", at);
    }

    @Test
    void score_returnsZeroWhenNoSignalTriggered() {
        Instant now = casablancaTime(12);
        List<RiskAssessment> history = List.of(
                historyItem("H1", "Salma", "1000.00", now.minusSeconds(7200))
        );
        Assess request = new Assess("TXN-1", "ACC-1", "salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), "Casablanca", "casablanca");

        RiskScoringService.Score score = scoring.score(request, history, now);

        assertThat(score.value()).isZero();
        assertThat(score.signals()).isEmpty();
    }

    @Test
    void score_adds20ForNewBeneficiary() {
        Instant now = casablancaTime(12);
        Assess request = new Assess("TXN-1", "ACC-1", "Nouveau Client", "NATIONAL_TRANSFER",
                new BigDecimal("500.00"), null, null);

        RiskScoringService.Score score = scoring.score(request, List.of(), now);

        assertThat(score.value()).isEqualTo(20);
        assertThat(score.signals()).contains("Nouveau bénéficiaire +20");
    }

    @Test
    void score_adds30ForPossibleDuplicateWithin10Minutes() {
        Instant now = casablancaTime(12);
        List<RiskAssessment> history = List.of(
                historyItem("H1", "Salma", "1000.00", now.minusSeconds(600))
        );
        Assess request = new Assess("TXN-2", "ACC-1", "salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), null, null);

        RiskScoringService.Score score = scoring.score(request, history, now);

        assertThat(score.value()).isEqualTo(30);
        assertThat(score.signals()).contains("Doublon possible REG-009 +30");
    }

    @Test
    void score_doesNotFlagDuplicateOutside10MinutesOrNonTransfer() {
        Instant now = casablancaTime(12);
        List<RiskAssessment> history = List.of(
                historyItem("H1", "Salma", "1000.00", now.minusSeconds(601))
        );
        Assess oldTransfer = new Assess("TXN-2", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), null, null);
        assertThat(scoring.score(oldTransfer, history, now).value()).isZero();

        List<RiskAssessment> recent = List.of(
                historyItem("H2", "Salma", "1000.00", now.minusSeconds(60))
        );
        Assess cardPayment = new Assess("TXN-3", "ACC-1", "Salma", "CARD_PAYMENT",
                new BigDecimal("1000.00"), null, null);
        assertThat(scoring.score(cardPayment, recent, now).value()).isZero();
    }

    @Test
    void score_adds20ForHighAmountAnd35ForVeryHighAmount() {
        Instant now = casablancaTime(12);

        RiskScoringService.Score high = scoring.score(
                new Assess("TXN-1", "ACC-1", null, "CASH_DEPOSIT", new BigDecimal("10000.00"), null, null),
                List.of(), now);
        assertThat(high.value()).isEqualTo(20);
        assertThat(high.signals()).contains("Montant élevé +20");

        RiskScoringService.Score veryHigh = scoring.score(
                new Assess("TXN-2", "ACC-1", null, "CASH_DEPOSIT", new BigDecimal("50000.00"), null, null),
                List.of(), now);
        assertThat(veryHigh.value()).isEqualTo(35);
        assertThat(veryHigh.signals()).contains("Montant très élevé +35");
    }

    @Test
    void score_adds20WhenAmountExceedsThreeTimesHistoryAverage() {
        Instant now = casablancaTime(12);
        List<RiskAssessment> history = List.of(
                historyItem("H1", "Salma", "100.00", now.minusSeconds(3600)),
                historyItem("H2", "Salma", "100.00", now.minusSeconds(7200))
        );

        RiskScoringService.Score atLimit = scoring.score(
                new Assess("TXN-1", "ACC-1", "Salma", "NATIONAL_TRANSFER", new BigDecimal("300.00"), null, null),
                history, now);
        assertThat(atLimit.value()).isZero();

        RiskScoringService.Score aboveLimit = scoring.score(
                new Assess("TXN-2", "ACC-1", "Salma", "NATIONAL_TRANSFER", new BigDecimal("300.01"), null, null),
                history, now);
        assertThat(aboveLimit.value()).isEqualTo(20);
        assertThat(aboveLimit.signals()).contains("Écart aux montants habituels +20");
    }

    @Test
    void score_adds20ForThreeOrMoreRecentOperations() {
        Instant now = casablancaTime(12);
        List<RiskAssessment> history = List.of(
                historyItem("H1", "Salma", "500.00", now.minusSeconds(599)),
                historyItem("H2", "Salma", "500.00", now.minusSeconds(300)),
                historyItem("H3", "Salma", "500.00", now.minusSeconds(60))
        );

        RiskScoringService.Score score = scoring.score(
                new Assess("TXN-4", "ACC-1", "Salma", "NATIONAL_TRANSFER", new BigDecimal("400.00"), null, null),
                history, now);

        assertThat(score.value()).isEqualTo(20);
        assertThat(score.signals()).contains("Opérations rapprochées +20");
    }

    @Test
    void score_adds10ForUnusualCasablancaHourAnd15ForUnusualLocation() {
        List<RiskAssessment> history = List.of(
                historyItem("H1", "Salma", "500.00", casablancaTime(12))
        );
        Assess request = new Assess("TXN-1", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("500.00"), "Paris", "Casablanca");

        RiskScoringService.Score lateNight = scoring.score(request, history, casablancaTime(23));
        assertThat(lateNight.value()).isEqualTo(25);
        assertThat(lateNight.signals()).contains("Horaire inhabituel +10", "Localisation inhabituelle +15");

        RiskScoringService.Score earlyMorning = scoring.score(request, history, casablancaTime(5));
        assertThat(earlyMorning.value()).isEqualTo(25);
    }

    @Test
    void score_capsTotalAt100() {
        Instant now = casablancaTime(2);
        List<RiskAssessment> history = List.of(
                historyItem("H1", "Autre", "100.00", now.minusSeconds(100)),
                historyItem("H2", "Autre", "100.00", now.minusSeconds(200)),
                historyItem("H3", "Autre", "100.00", now.minusSeconds(300))
        );
        Assess request = new Assess("TXN-1", "ACC-1", "Nouveau", "NATIONAL_TRANSFER",
                new BigDecimal("60000.00"), "Londres", "Casablanca");

        RiskScoringService.Score score = scoring.score(request, history, now);

        assertThat(score.value()).isEqualTo(100);
    }
}
