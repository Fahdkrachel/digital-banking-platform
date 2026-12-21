package com.krachelfahd.transaction.model;

import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.dto.TransactionDtos.View;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name="transaction_views")
public class TransactionView {
    @Id private String id;
    @Enumerated(EnumType.STRING) private TransactionType type;
    private String accountId;
    private String destinationAccountId;
    private String beneficiary;
    @Column(precision=19, scale=2) private BigDecimal amount;
    @Enumerated(EnumType.STRING) private Currency currency;
    @Column(precision=19, scale=2) private BigDecimal fees;
    private String reference;
    @Enumerated(EnumType.STRING) private TransactionStatus status;
    private String reason;
    private Instant createdAt;
    private Instant updatedAt;

    protected TransactionView() {}
    public TransactionView(Created e) {
        id=e.id(); type=e.type(); accountId=e.accountId(); destinationAccountId=e.destinationAccountId();
        beneficiary=e.beneficiary(); amount=e.amount(); currency=e.currency(); fees=e.fees();
        reference=e.reference(); status=TransactionStatus.PENDING; createdAt=e.at(); updatedAt=e.at();
    }
    public void transition(TransactionStatus next, String reason, Instant at) {
        status=next; this.reason=reason; updatedAt=at;
    }
    public View toResponse() { return new View(id,type,accountId,destinationAccountId,beneficiary,amount,currency,
            fees,reference,status,reason,createdAt,updatedAt); }
}
