package com.krachelfahd.kguard.service;

import com.krachelfahd.kguard.dto.RiskDtos.*;
import com.krachelfahd.kguard.model.*;
import com.krachelfahd.kguard.repository.RiskAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.List;

@Service
@Transactional
public class RiskAssessmentService {
    private final RiskAssessmentRepository repository;
    private final RiskScoringService scoring;
    public RiskAssessmentService(RiskAssessmentRepository repository,RiskScoringService scoring) {
        this.repository=repository; this.scoring=scoring;
    }
    public Assessment assess(Assess request) {
        var existing=repository.findById(request.transactionId());
        if (existing.isPresent()) {
            RiskAssessment a=existing.get();
            if (!a.getAccountId().equals(request.accountId()) || a.getAmountMad().compareTo(request.amountMad())!=0
                    || !a.getOperationType().equals(request.operationType()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Identifiant déjà utilisé");
            return response(a);
        }
        Instant now=Instant.now();
        var history=repository.findByAccountIdAndCreatedAtAfter(request.accountId(),now.minus(Duration.ofDays(90)));
        var score=scoring.score(request,history,now);
        return response(repository.save(new RiskAssessment(request.transactionId(),request.accountId(),request.beneficiary(),
                request.operationType(),request.amountMad(),score.value(),score.signals(),now)));
    }
    @Transactional(readOnly=true)
    public Assessment get(String id) { return response(find(id)); }
    @Transactional(readOnly=true)
    public List<Assessment> list() { return repository.findAll().stream().map(this::response).toList(); }
    @Transactional(readOnly=true)
    public List<Assessment> pending() {
        return repository.findByReviewStatus(ReviewStatus.AWAITING_REVIEW).stream().map(this::response).toList();
    }
    public Assessment review(String id,Review review,boolean clientConfirmation) {
        RiskAssessment a=find(id);
        try { a.review(review.approved(),review.reason(),clientConfirmation); }
        catch (IllegalStateException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT,ex.getMessage()); }
        return response(a);
    }
    private RiskAssessment find(String id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Évaluation introuvable"));
    }
    private Assessment response(RiskAssessment a) {
        return new Assessment(a.getTransactionId(),a.getAccountId(),a.getBeneficiary(),a.getOperationType(),a.getAmountMad(),
                a.getScore(),a.getLevel(),a.getReviewStatus(),a.getSignals(),a.getCreatedAt(),a.getReviewedAt(),a.getReviewReason());
    }
}
