package com.krachelfahd.transaction.complaint;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ComplaintTest {

    private static final Instant T0 = Instant.parse("2026-01-10T10:00:00Z");
    private static final Instant ACK_DUE = Instant.parse("2026-01-13T10:00:00Z");
    private static final Instant DEC_DUE = Instant.parse("2026-01-30T10:00:00Z");

    private Complaint newOpenComplaint() {
        return new Complaint("REC-1", "TXN-1", "ACC-1", "Montant débité en double", T0, ACK_DUE, DEC_DUE);
    }

    @Test
    void constructor_initializesOpenStatusAndDeadlines() {
        Complaint c = newOpenComplaint();

        assertThat(c.getId()).isEqualTo("REC-1");
        assertThat(c.getTransactionId()).isEqualTo("TXN-1");
        assertThat(c.getAccountId()).isEqualTo("ACC-1");
        assertThat(c.getDescription()).isEqualTo("Montant débité en double");
        assertThat(c.getStatus()).isEqualTo(ComplaintStatus.OPEN);
        assertThat(c.getCreatedAt()).isEqualTo(T0);
        assertThat(c.getAcknowledgmentDueAt()).isEqualTo(ACK_DUE);
        assertThat(c.getDecisionDueAt()).isEqualTo(DEC_DUE);
    }

    @Test
    void startReview_transitionsOpenToInReviewAndRejectsOtherStatuses() {
        Complaint c = newOpenComplaint();
        c.startReview();
        assertThat(c.getStatus()).isEqualTo(ComplaintStatus.IN_REVIEW);

        assertThatThrownBy(c::startReview)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("déjà pris en charge");

        c.decide(true, "Justifié", "analyste-1", T0.plusSeconds(60));
        assertThatThrownBy(c::startReview)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void decide_acceptsOrRejectsWhenInReviewAndRejectsInvalidTransitions() {
        Complaint open = newOpenComplaint();
        assertThatThrownBy(() -> open.decide(true, "ok", "analyste-1", T0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Examen préalable requis");

        Complaint accepted = newOpenComplaint();
        accepted.startReview();
        Instant reviewedAt = T0.plusSeconds(120);
        accepted.decide(true, "Erreur confirmée", "analyste-1", reviewedAt);
        assertThat(accepted.getStatus()).isEqualTo(ComplaintStatus.ACCEPTED);
        assertThat(accepted.getDecisionReason()).isEqualTo("Erreur confirmée");
        assertThat(accepted.getReviewer()).isEqualTo("analyste-1");
        assertThat(accepted.getReviewedAt()).isEqualTo(reviewedAt);

        assertThatThrownBy(() -> accepted.decide(false, "changement", "analyste-2", reviewedAt))
                .isInstanceOf(IllegalStateException.class);

        Complaint rejected = newOpenComplaint();
        rejected.startReview();
        rejected.decide(false, "Opération légitime", "analyste-2", reviewedAt);
        assertThat(rejected.getStatus()).isEqualTo(ComplaintStatus.REJECTED);
    }
}
