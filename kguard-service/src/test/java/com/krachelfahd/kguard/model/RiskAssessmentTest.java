package com.krachelfahd.kguard.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RiskAssessmentTest {

    private RiskAssessment assessment(int score) {
        return new RiskAssessment(
                "TXN-1", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), score, "signals", Instant.parse("2026-01-15T12:00:00Z")
        );
    }

    @ParameterizedTest
    @CsvSource({
            "0, LOW, NORMAL",
            "29, LOW, NORMAL",
            "30, MODERATE, AWAITING_CONFIRMATION",
            "69, MODERATE, AWAITING_CONFIRMATION",
            "70, HIGH, AWAITING_REVIEW",
            "100, HIGH, AWAITING_REVIEW"
    })
    void constructor_classifiesLevelAndReviewStatusByScore(int score, RiskLevel level, ReviewStatus status) {
        RiskAssessment a = assessment(score);

        assertThat(a.getScore()).isEqualTo(score);
        assertThat(a.getLevel()).isEqualTo(level);
        assertThat(a.getReviewStatus()).isEqualTo(status);
        assertThat(a.getReviewedAt()).isNull();
        assertThat(a.getReviewReason()).isNull();
    }

    @Test
    void review_moderateCanBeApprovedOrRejectedByClient() {
        RiskAssessment approved = assessment(40);
        approved.review(true, "Confirmé par SMS", true);
        assertThat(approved.getReviewStatus()).isEqualTo(ReviewStatus.APPROVED);
        assertThat(approved.getReviewReason()).isEqualTo("Confirmé par SMS");
        assertThat(approved.getReviewedAt()).isNotNull();

        RiskAssessment rejected = assessment(50);
        rejected.review(false, "Opération non reconnue", true);
        assertThat(rejected.getReviewStatus()).isEqualTo(ReviewStatus.REJECTED);
    }

    @Test
    void review_highCanBeApprovedOrRejectedByAnalyst() {
        RiskAssessment approved = assessment(80);
        approved.review(true, "Vérifié par analyste", false);
        assertThat(approved.getReviewStatus()).isEqualTo(ReviewStatus.APPROVED);

        RiskAssessment rejected = assessment(90);
        rejected.review(false, "Fraude suspectée", false);
        assertThat(rejected.getReviewStatus()).isEqualTo(ReviewStatus.REJECTED);
    }

    @Test
    void review_rejectsWrongActorOrAlreadyProcessed() {
        RiskAssessment normal = assessment(10);
        assertThatThrownBy(() -> normal.review(true, "ok", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("déjà traité");

        RiskAssessment high = assessment(75);
        assertThatThrownBy(() -> high.review(true, "ok", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("analyste");

        RiskAssessment moderate = assessment(45);
        assertThatThrownBy(() -> moderate.review(true, "ok", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("client");

        moderate.review(true, "ok", true);
        assertThatThrownBy(() -> moderate.review(false, "change", true))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("déjà traité");
    }
}
