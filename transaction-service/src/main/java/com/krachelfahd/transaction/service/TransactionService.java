package com.krachelfahd.transaction.service;

import com.krachelfahd.transaction.client.*;
import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.dto.TransactionDtos.*;
import com.krachelfahd.transaction.model.*;
import com.krachelfahd.transaction.repository.TransactionViewRepository;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.List;

@Service
public class TransactionService {
    private final CommandGateway commands;
    private final TransactionViewRepository views;
    private final AccountClient accounts;
    private final FeesFxClient fees;
    private final PartnerQueryService partnerQueries;
    public TransactionService(CommandGateway commands, TransactionViewRepository views,
                              AccountClient accounts, FeesFxClient fees, PartnerQueryService partnerQueries) {
        this.commands=commands; this.views=views; this.accounts=accounts; this.fees=fees;
        this.partnerQueries=partnerQueries;
    }
    public String create(com.krachelfahd.transaction.dto.TransactionDtos.Create request) {
        var account=partnerQueries.account(request.accountId());
        if (!"ACTIF".equals(account.status())) throw bad("Compte inactif");
        if (!request.currency().name().equals(account.currency())) throw bad("Devise du compte incompatible");
        boolean transfer=request.type()==TransactionType.INTERNAL_TRANSFER
                || request.type()==TransactionType.NATIONAL_TRANSFER || request.type()==TransactionType.INTERNATIONAL_TRANSFER;
        AccountClient.Account destination=null;
        if (transfer && request.type()==TransactionType.INTERNAL_TRANSFER) {
            if (request.destinationAccountId()==null || request.destinationAccountId().equals(request.accountId()))
                throw bad("Compte destinataire distinct requis");
            destination=partnerQueries.account(request.destinationAccountId());
            if (!"ACTIF".equals(destination.status())) throw bad("Destinataire inactif");
        } else if (transfer && (request.beneficiary()==null || request.beneficiary().isBlank())) {
            throw bad("Bénéficiaire requis");
        }
        if ("EPARGNE_PLUS".equals(account.type()) && request.type()!=TransactionType.CASH_DEPOSIT
                && request.type()!=TransactionType.INTERNAL_TRANSFER) throw bad("Opération non autorisée sur épargne");
        String feeType=switch(request.type()) {
            case INTERNAL_TRANSFER -> "INTERNAL_TRANSFER";
            case NATIONAL_TRANSFER -> "NATIONAL_TRANSFER";
            case INTERNATIONAL_TRANSFER -> "INTERNATIONAL_TRANSFER";
            case CARD_PAYMENT -> "CARD_DOMESTIC";
            case CASH_WITHDRAWAL -> "ATM_KBANK";
            case CASH_DEPOSIT, DIRECT_DEBIT -> "INCOMING_TRANSFER";
        };
        BigDecimal fee=partnerQueries.calculate(new FeesFxClient.FeeRequest(feeType,request.amount(),
                request.currency().name())).fee();
        boolean debit=request.type()!=TransactionType.CASH_DEPOSIT;
        if (debit && account.availableBalance().compareTo(request.amount().add(fee))<0)
            throw bad("Solde disponible insuffisant");
        String id="TXN-"+UUID.randomUUID();
        BigDecimal amountMad=convert(request.amount(),request.currency().name(),"MAD");
        BigDecimal destinationAmount=destination==null ? null : convert(request.amount(),request.currency().name(),destination.currency());
        String counterparty=destination==null ? request.beneficiary() : destination.id();
        partnerQueries.assess(new KGuardClient.Request(id,request.accountId(),counterparty,request.type().name(),
                amountMad,null,null));
        accounts.reserve(new AccountClient.Reserve(id,request.accountId(),destination==null ? null : destination.id(),
                counterparty,request.type().name(),request.currency().name(),destination==null ? null : destination.currency(),
                request.amount(),fee,amountMad,destinationAmount,!debit,request.duplicateConfirmed()));
        try {
            commands.sendAndWait(new com.krachelfahd.transaction.domain.TransactionMessages.Create(id, request.type(),
                request.accountId(),request.destinationAccountId(),request.beneficiary(),request.amount(),
                request.currency(),fee,request.reference(),Instant.now()));
        } catch (org.axonframework.commandhandling.CommandExecutionException ex) {
            accounts.transition(id,"FAILED");
            throw ex;
        }
        return id;
    }
    private BigDecimal convert(BigDecimal amount,String from,String to) {
        return from.equals(to) ? amount : partnerQueries.convert(new FeesFxClient.ConversionRequest(amount,from,to)).convertedAmount();
    }
    public void complete(String id) {
        var risk=partnerQueries.risk(id);
        if (!"NORMAL".equals(risk.reviewStatus()) && !"APPROVED".equals(risk.reviewStatus()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Validation K-Guard requise");
        commands.sendAndWait(new Complete(id,Instant.now()));
    }
    public void fail(String id,String reason) { commands.sendAndWait(new Fail(id,reason,Instant.now())); }
    public void cancel(String id,String reason) { commands.sendAndWait(new Cancel(id,reason,Instant.now())); }
    public void reverse(String id,String reason) { commands.sendAndWait(new Reverse(id,reason,Instant.now())); }
    public View get(String id) { return views.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND,"Transaction introuvable")).toResponse(); }
    public List<View> list(String accountId) {
        return (accountId==null ? views.findAll() : views.findByAccountId(accountId))
                .stream().map(v -> v.toResponse()).toList();
    }
    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);
    }
}
