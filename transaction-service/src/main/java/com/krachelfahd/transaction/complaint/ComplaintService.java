package com.krachelfahd.transaction.complaint;

import com.krachelfahd.transaction.complaint.ComplaintDtos.*;
import com.krachelfahd.transaction.domain.ComplaintMessages;
import com.krachelfahd.transaction.model.TransactionStatus;
import com.krachelfahd.transaction.service.TransactionService;
import org.axonframework.eventhandling.gateway.EventGateway;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;

@Service
@Transactional
public class ComplaintService {
    private final ComplaintRepository complaints;
    private final TransactionService transactions;
    private final EventGateway events;
    private final BusinessCalendar calendar;
    public ComplaintService(ComplaintRepository complaints,TransactionService transactions,EventGateway events,BusinessCalendar calendar) {
        this.complaints=complaints; this.transactions=transactions; this.events=events; this.calendar=calendar;
    }
    public View open(Open request) {
        var transaction=transactions.get(request.transactionId());
        if (complaints.existsByTransactionId(request.transactionId())) throw conflict("Réclamation déjà enregistrée");
        Instant now=Instant.now();
        Complaint c=complaints.save(new Complaint("REC-"+UUID.randomUUID(),transaction.id(),transaction.accountId(),
                request.description(),now,calendar.addDays(now,2),calendar.addDays(now,15)));
        events.publish(new ComplaintMessages.Opened(c.getId(),c.getTransactionId(),c.getAccountId(),now));
        return ComplaintDtos.from(c);
    }
    public View review(String id) {
        Complaint c=locked(id);
        try { c.startReview(); } catch (IllegalStateException e) { throw conflict(e.getMessage()); }
        return ComplaintDtos.from(c);
    }
    public View decide(String id,Decision decision,boolean accepted) {
        Complaint c=locked(id);
        if (c.getStatus()!=ComplaintStatus.IN_REVIEW) throw conflict("Examen préalable requis");
        if (accepted) {
            var t=transactions.get(c.getTransactionId());
            if (t.status()!=TransactionStatus.COMPLETED || t.updatedAt()==null
                    || Instant.now().isAfter(t.updatedAt().plus(Duration.ofDays(30))))
                throw conflict("Inversion impossible pour ce statut ou hors délai");
            transactions.reverse(c.getTransactionId(),decision.reason());
        }
        Instant now=Instant.now();
        c.decide(accepted,decision.reason(),decision.reviewer(),now);
        events.publish(new ComplaintMessages.Decided(c.getId(),c.getTransactionId(),c.getAccountId(),accepted,decision.reason(),now));
        return ComplaintDtos.from(c);
    }
    @Transactional(readOnly=true)
    public View get(String id) { return ComplaintDtos.from(complaints.findById(id).orElseThrow(() -> missing())); }
    @Transactional(readOnly=true)
    public List<View> list() { return complaints.findAll().stream().map(ComplaintDtos::from).toList(); }
    private Complaint locked(String id) { return complaints.findForUpdate(id).orElseThrow(() -> missing()); }
    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND,"Dossier introuvable"); }
    private ResponseStatusException conflict(String s) { return new ResponseStatusException(HttpStatus.CONFLICT,s); }
}
