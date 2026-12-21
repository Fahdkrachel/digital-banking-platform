package com.krachelfahd.account.service;

import com.krachelfahd.account.dto.MovementDtos.*;
import com.krachelfahd.account.model.*;
import com.krachelfahd.account.model.AccountMovement.State;
import com.krachelfahd.account.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
@Transactional
public class MovementService {
    private static final ZoneId BANK_ZONE=ZoneId.of("Africa/Casablanca");
    private final AccountRepository accounts;
    private final AccountMovementRepository movements;
    public MovementService(AccountRepository accounts, AccountMovementRepository movements) {
        this.accounts=accounts; this.movements=movements;
    }
    public Result reserve(Reserve r) {
        // Le verrou du compte sérialise les réservations concurrentes de ce compte.
        BankAccount source=lock(r.accountId());
        var existing=movements.findById(r.transactionId());
        if (existing.isPresent()) {
            AccountMovement m=existing.get();
            if (!m.getAccountId().equals(r.accountId()) || m.getAmount().compareTo(r.amount())!=0
                    || m.getFees().compareTo(r.fees())!=0 || !m.getOperationType().equals(r.operationType()))
                throw conflict("Identifiant déjà utilisé");
            return result(m);
        }
        active(source);
        if (source.getCurrency()!=r.currency()) throw bad("Devise incompatible");
        boolean internal="INTERNAL_TRANSFER".equals(r.operationType());
        if (internal) {
            if (r.destinationAccountId()==null || r.destinationAccountId().equals(r.accountId())
                    || r.destinationAmount()==null || r.destinationCurrency()==null) throw bad("Destinataire requis");
            BankAccount destination=accounts.findById(r.destinationAccountId()).orElseThrow(() -> conflict("Destinataire introuvable"));
            active(destination);
            if (destination.getCurrency()!=r.destinationCurrency()) throw bad("Devise du destinataire incompatible");
            if (source.getType()==AccountType.EPARGNE_PLUS &&
                    (!source.getCustomer().getId().equals(destination.getCustomer().getId())
                     || destination.getType()==AccountType.EPARGNE_PLUS)) throw bad("Transfert épargne interdit");
        }
        if (source.getType()==AccountType.EPARGNE_PLUS && !r.credit() && !internal) throw bad("Débit épargne interdit");
        LocalDate day=LocalDate.now(BANK_ZONE);
        var today=movements.findByAccountIdAndBusinessDate(r.accountId(),day);
        String group=limitGroup(r.operationType());
        if (!r.credit()) {
            if (!source.canDebit(r.amount().add(r.fees()))) throw conflict("Solde disponible insuffisant");
            BigDecimal limit=switch(group) {
                case "TRANSFER" -> source.getTransferLimit();
                case "CARD" -> source.getCardLimit();
                case "CASH" -> source.getWithdrawalLimit();
                default -> null;
            };
            BigDecimal used=today.stream().filter(m -> !m.isCredit()
                    && (m.getState()==State.PENDING || m.getState()==State.COMPLETED || m.getState()==State.REVERSED)
                    && limitGroup(m.getOperationType()).equals(group))
                    .map(AccountMovement::getAmountMad).reduce(BigDecimal.ZERO,BigDecimal::add);
            if (limit!=null && used.add(r.amountMad()).compareTo(limit)>0) throw conflict("PLAFOND_DEPASSE");
            if (group.equals("TRANSFER") && !r.duplicateConfirmed() && r.counterparty()!=null) {
                Instant now=Instant.now();
                boolean duplicate=movements.findByAccountIdAndCreatedAtAfter(r.accountId(),now.minusSeconds(600)).stream()
                    .anyMatch(m -> limitGroup(m.getOperationType()).equals("TRANSFER")
                        && (m.getState()==State.PENDING || m.getState()==State.COMPLETED)
                        && m.getCurrency()==r.currency() && m.getAmount().compareTo(r.amount())==0
                        && r.counterparty().equalsIgnoreCase(m.getCounterparty())
                        && !m.getCreatedAt().isBefore(now.minusSeconds(600))
                        && !m.getCreatedAt().isAfter(now));
                if (duplicate) throw conflict("DOUBLON_SUSPECTE");
            }
            source.reserve(r.amount().add(r.fees()));
        }
        AccountMovement m=new AccountMovement(r.transactionId(),r.accountId(),r.destinationAccountId(),
                r.counterparty(),r.operationType(),r.currency(),r.destinationCurrency(),r.amount(),r.fees(),
                r.amountMad(),r.destinationAmount(),r.credit(),day,Instant.now());
        movements.save(m);
        return result(m);
    }
    public Result transition(String id, State next) {
        AccountMovement initial=movements.findById(id).orElseThrow(() -> conflict("Mouvement introuvable"));
        // Toujours verrouiller les comptes dans le même ordre.
        TreeMap<String,BankAccount> locked=new TreeMap<>();
        TreeSet<String> ids=new TreeSet<>();
        ids.add(initial.getAccountId());
        if (initial.getDestinationAccountId()!=null) ids.add(initial.getDestinationAccountId());
        for (String accountId:ids) locked.put(accountId,lock(accountId));
        AccountMovement m=movements.findById(id).orElseThrow();
        if (m.getState()==next) return result(m);
        if (m.getState()==State.REVERSED && next==State.COMPLETED) return result(m);
        BankAccount source=locked.get(m.getAccountId());
        BankAccount dest=locked.get(m.getDestinationAccountId()==null ? "" : m.getDestinationAccountId());
        BigDecimal total=m.getAmount().add(m.getFees());
        if (next==State.COMPLETED && m.getState()==State.PENDING) {
            if (m.isCredit()) source.credit(m.getAmount());
            else { source.release(total); source.debit(total); }
            if (dest!=null) dest.credit(m.getDestinationAmount());
        } else if ((next==State.FAILED || next==State.CANCELLED) && m.getState()==State.PENDING) {
            if (!m.isCredit()) source.release(total);
        } else if (next==State.REVERSED && m.getState()==State.COMPLETED) {
            if (dest!=null) dest.debit(m.getDestinationAmount());
            if (m.isCredit()) source.debit(m.getAmount());
            else source.credit(total);
        } else throw conflict("Transition du mouvement interdite");
        m.transition(next);
        return result(m);
    }
    private BankAccount lock(String id) { return accounts.findForUpdate(id).orElseThrow(() -> conflict("Compte introuvable")); }
    private void active(BankAccount a) { if (a.getStatus()!=AccountStatus.ACTIF) throw conflict("Compte clôturé"); }
    private String limitGroup(String type) {
        return switch(type) {
            case "INTERNAL_TRANSFER","NATIONAL_TRANSFER","INTERNATIONAL_TRANSFER" -> "TRANSFER";
            case "CARD_PAYMENT" -> "CARD";
            case "CASH_WITHDRAWAL" -> "CASH";
            default -> "OTHER";
        };
    }
    private Result result(AccountMovement m) { return new Result(m.getTransactionId(),m.getState().name()); }
    private ResponseStatusException conflict(String s) { return new ResponseStatusException(HttpStatus.CONFLICT,s); }
    private ResponseStatusException bad(String s) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,s); }
}
