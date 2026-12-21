package com.krachelfahd.transaction.service;

import com.krachelfahd.transaction.client.AccountClient;
import com.krachelfahd.transaction.client.FeesFxClient;
import com.krachelfahd.transaction.client.KGuardClient;
import com.krachelfahd.transaction.domain.TransactionMessages.*;
import com.krachelfahd.transaction.dto.TransactionDtos.Create;
import com.krachelfahd.transaction.dto.TransactionDtos.View;
import com.krachelfahd.transaction.model.*;
import com.krachelfahd.transaction.repository.TransactionViewRepository;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private CommandGateway commands;

    @Mock
    private TransactionViewRepository views;

    @Mock
    private AccountClient accounts;

    @Mock
    private FeesFxClient fees;

    @Mock
    private PartnerQueryService partnerQueries;

    @InjectMocks
    private TransactionService service;

    private AccountClient.Account account(String id, String type, String currency, String status, String available) {
        return new AccountClient.Account(
                id, "1", type, currency, status,
                new BigDecimal(available), new BigDecimal("20000.00"),
                new BigDecimal("10000.00"), new BigDecimal("3000.00")
        );
    }

    private void assertStatus(Runnable action, HttpStatus expectedStatus) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(expectedStatus);
    }

    private void stubFee(String feeType, String amount, String currency, String fee) {
        when(partnerQueries.calculate(new FeesFxClient.FeeRequest(feeType, new BigDecimal(amount), currency)))
                .thenReturn(new FeesFxClient.FeeResponse("RULE", new BigDecimal(fee), new BigDecimal(amount).add(new BigDecimal(fee))));
    }

    // --- create : nominal cases ---

    @Test
    void create_internalTransferSameCurrencyReservesAndDispatchesCommand() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "1000.00"));
        when(partnerQueries.account("ACC-2")).thenReturn(account("ACC-2", "ESSENTIEL", "MAD", "ACTIF", "200.00"));
        stubFee("INTERNAL_TRANSFER", "300.00", "MAD", "0.00");

        String id = service.create(new Create(
                TransactionType.INTERNAL_TRANSFER, "ACC-1", "ACC-2", null,
                new BigDecimal("300.00"), Currency.MAD, "REF-1", false
        ));

        assertThat(id).startsWith("TXN-");
        ArgumentCaptor<KGuardClient.Request> riskCaptor = ArgumentCaptor.forClass(KGuardClient.Request.class);
        ArgumentCaptor<AccountClient.Reserve> reserveCaptor = ArgumentCaptor.forClass(AccountClient.Reserve.class);
        InOrder order = inOrder(partnerQueries, accounts, commands);
        order.verify(partnerQueries).assess(riskCaptor.capture());
        order.verify(accounts).reserve(reserveCaptor.capture());
        order.verify(commands).sendAndWait(any(com.krachelfahd.transaction.domain.TransactionMessages.Create.class));

        assertThat(riskCaptor.getValue().transactionId()).isEqualTo(id);
        assertThat(riskCaptor.getValue().accountId()).isEqualTo("ACC-1");
        assertThat(riskCaptor.getValue().beneficiary()).isEqualTo("ACC-2");
        assertThat(riskCaptor.getValue().operationType()).isEqualTo("INTERNAL_TRANSFER");
        assertThat(riskCaptor.getValue().amountMad()).isEqualByComparingTo("300.00");

        assertThat(reserveCaptor.getValue().transactionId()).isEqualTo(id);
        assertThat(reserveCaptor.getValue().destinationAccountId()).isEqualTo("ACC-2");
        assertThat(reserveCaptor.getValue().counterparty()).isEqualTo("ACC-2");
        assertThat(reserveCaptor.getValue().amountMad()).isEqualByComparingTo("300.00");
        assertThat(reserveCaptor.getValue().destinationAmount()).isEqualByComparingTo("300.00");
        assertThat(reserveCaptor.getValue().credit()).isFalse();

        ArgumentCaptor<com.krachelfahd.transaction.domain.TransactionMessages.Create> cmdCaptor =
                ArgumentCaptor.forClass(com.krachelfahd.transaction.domain.TransactionMessages.Create.class);
        verify(commands).sendAndWait(cmdCaptor.capture());
        assertThat(cmdCaptor.getValue().id()).isEqualTo(id);
        assertThat(cmdCaptor.getValue().fees()).isEqualByComparingTo("0.00");
    }

    @Test
    void create_internalTransferCrossCurrencyConvertsToMadAndDestinationCurrency() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "PREMIUM", "EUR", "ACTIF", "500.00"));
        when(partnerQueries.account("ACC-2")).thenReturn(account("ACC-2", "PREMIUM", "USD", "ACTIF", "100.00"));
        stubFee("INTERNAL_TRANSFER", "100.00", "EUR", "0.00");
        when(partnerQueries.convert(new FeesFxClient.ConversionRequest(new BigDecimal("100.00"), "EUR", "MAD")))
                .thenReturn(new FeesFxClient.ConversionResponse(new BigDecimal("1080.00")));
        when(partnerQueries.convert(new FeesFxClient.ConversionRequest(new BigDecimal("100.00"), "EUR", "USD")))
                .thenReturn(new FeesFxClient.ConversionResponse(new BigDecimal("109.09")));

        service.create(new Create(
                TransactionType.INTERNAL_TRANSFER, "ACC-1", "ACC-2", null,
                new BigDecimal("100.00"), Currency.EUR, "REF-FX", true
        ));

        ArgumentCaptor<KGuardClient.Request> riskCaptor = ArgumentCaptor.forClass(KGuardClient.Request.class);
        verify(partnerQueries).assess(riskCaptor.capture());
        assertThat(riskCaptor.getValue().amountMad()).isEqualByComparingTo("1080.00");

        ArgumentCaptor<AccountClient.Reserve> captor = ArgumentCaptor.forClass(AccountClient.Reserve.class);
        verify(accounts).reserve(captor.capture());
        assertThat(captor.getValue().amountMad()).isEqualByComparingTo("1080.00");
        assertThat(captor.getValue().destinationAmount()).isEqualByComparingTo("109.09");
        assertThat(captor.getValue().destinationCurrency()).isEqualTo("USD");
        assertThat(captor.getValue().duplicateConfirmed()).isTrue();
    }

    @Test
    void create_nationalTransferWithBeneficiaryUsesNationalFee() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "1000.00"));
        stubFee("NATIONAL_TRANSFER", "500.00", "MAD", "3.00");

        service.create(new Create(
                TransactionType.NATIONAL_TRANSFER, "ACC-1", null, "Salma",
                new BigDecimal("500.00"), Currency.MAD, "REF-NAT", false
        ));

        ArgumentCaptor<AccountClient.Reserve> captor = ArgumentCaptor.forClass(AccountClient.Reserve.class);
        verify(accounts).reserve(captor.capture());
        assertThat(captor.getValue().destinationAccountId()).isNull();
        assertThat(captor.getValue().destinationAmount()).isNull();
        assertThat(captor.getValue().counterparty()).isEqualTo("Salma");
        assertThat(captor.getValue().fees()).isEqualByComparingTo("3.00");
    }

    @Test
    void create_cashDepositOnSavingsAccountSkipsBalanceCheckAndSetsCreditTrue() {
        when(partnerQueries.account("ACC-SAV")).thenReturn(account("ACC-SAV", "EPARGNE_PLUS", "MAD", "ACTIF", "0.00"));
        stubFee("INCOMING_TRANSFER", "200.00", "MAD", "0.00");

        service.create(new Create(
                TransactionType.CASH_DEPOSIT, "ACC-SAV", null, null,
                new BigDecimal("200.00"), Currency.MAD, "REF-DEP", false
        ));

        ArgumentCaptor<AccountClient.Reserve> captor = ArgumentCaptor.forClass(AccountClient.Reserve.class);
        verify(accounts).reserve(captor.capture());
        assertThat(captor.getValue().credit()).isTrue();
    }

    @Test
    void create_mapsFeeTypesForCardWithdrawalAndDirectDebit() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "1000.00"));
        stubFee("CARD_DOMESTIC", "50.00", "MAD", "0.00");
        stubFee("ATM_KBANK", "100.00", "MAD", "0.00");
        stubFee("INCOMING_TRANSFER", "80.00", "MAD", "0.00");

        service.create(new Create(TransactionType.CARD_PAYMENT, "ACC-1", null, "Shop",
                new BigDecimal("50.00"), Currency.MAD, "R1", false));
        service.create(new Create(TransactionType.CASH_WITHDRAWAL, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, "R2", false));
        service.create(new Create(TransactionType.DIRECT_DEBIT, "ACC-1", null, "Utility",
                new BigDecimal("80.00"), Currency.MAD, "R3", false));

        verify(commands, times(3)).sendAndWait(any(com.krachelfahd.transaction.domain.TransactionMessages.Create.class));
    }

    // --- create : validation errors ---

    @Test
    void create_rejectsInactiveAccount() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "CLOTURE", "1000.00"));

        assertStatus(() -> service.create(new Create(
                TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, "REF-1", false
        )), HttpStatus.BAD_REQUEST);
        verify(partnerQueries, never()).assess(any());
        verifyNoInteractions(accounts, commands);
    }

    @Test
    void create_rejectsIncompatibleCurrency() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "1000.00"));

        assertStatus(() -> service.create(new Create(
                TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.EUR, "REF-1", false
        )), HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_rejectsInternalTransferWithMissingOrSameDestination() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "1000.00"));

        assertStatus(() -> service.create(new Create(
                TransactionType.INTERNAL_TRANSFER, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, "REF-1", false
        )), HttpStatus.BAD_REQUEST);
        assertStatus(() -> service.create(new Create(
                TransactionType.INTERNAL_TRANSFER, "ACC-1", "ACC-1", null,
                new BigDecimal("100.00"), Currency.MAD, "REF-2", false
        )), HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_rejectsInternalTransferToInactiveDestination() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "1000.00"));
        when(partnerQueries.account("ACC-2")).thenReturn(account("ACC-2", "ESSENTIEL", "MAD", "CLOTURE", "0.00"));

        assertStatus(() -> service.create(new Create(
                TransactionType.INTERNAL_TRANSFER, "ACC-1", "ACC-2", null,
                new BigDecimal("100.00"), Currency.MAD, "REF-1", false
        )), HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_rejectsExternalTransferWithoutBeneficiary() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "1000.00"));

        assertStatus(() -> service.create(new Create(
                TransactionType.NATIONAL_TRANSFER, "ACC-1", null, "   ",
                new BigDecimal("100.00"), Currency.MAD, "REF-1", false
        )), HttpStatus.BAD_REQUEST);
        assertStatus(() -> service.create(new Create(
                TransactionType.INTERNATIONAL_TRANSFER, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, "REF-2", false
        )), HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_rejectsDisallowedOperationOnSavingsAccount() {
        when(partnerQueries.account("ACC-SAV")).thenReturn(account("ACC-SAV", "EPARGNE_PLUS", "MAD", "ACTIF", "1000.00"));

        assertStatus(() -> service.create(new Create(
                TransactionType.CARD_PAYMENT, "ACC-SAV", null, "Shop",
                new BigDecimal("50.00"), Currency.MAD, "REF-1", false
        )), HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_rejectsInsufficientBalanceIncludingFees() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "102.99"));
        stubFee("NATIONAL_TRANSFER", "100.00", "MAD", "3.00");

        assertStatus(() -> service.create(new Create(
                TransactionType.NATIONAL_TRANSFER, "ACC-1", null, "Karim",
                new BigDecimal("100.00"), Currency.MAD, "REF-1", false
        )), HttpStatus.BAD_REQUEST);
        verify(partnerQueries, never()).assess(any());
        verify(accounts, never()).reserve(any());
    }

    // --- create : compensation ---

    @Test
    void create_compensatesReservationWhenCommandExecutionFails() {
        when(partnerQueries.account("ACC-1")).thenReturn(account("ACC-1", "ESSENTIEL", "MAD", "ACTIF", "1000.00"));
        stubFee("INCOMING_TRANSFER", "100.00", "MAD", "0.00");
        CommandExecutionException failure = new CommandExecutionException("Axon error", null);
        when(commands.sendAndWait(any(com.krachelfahd.transaction.domain.TransactionMessages.Create.class)))
                .thenThrow(failure);

        assertThatThrownBy(() -> service.create(new Create(
                TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, "REF-FAIL", false
        ))).isSameAs(failure);

        ArgumentCaptor<AccountClient.Reserve> reserveCaptor = ArgumentCaptor.forClass(AccountClient.Reserve.class);
        verify(accounts).reserve(reserveCaptor.capture());
        verify(accounts).transition(eq(reserveCaptor.getValue().transactionId()), eq("FAILED"));
    }

    // --- lifecycle commands ---

    @Test
    void lifecycleMethods_dispatchExpectedCommands() {
        when(partnerQueries.risk("TXN-1"))
                .thenReturn(new KGuardClient.Assessment("TXN-1", 10, "LOW", "NORMAL", ""));

        service.complete("TXN-1");
        service.fail("TXN-2", "ERR");
        service.cancel("TXN-3", "USER");
        service.reverse("TXN-4", "DISPUTE");

        verify(commands).sendAndWait(any(Complete.class));
        verify(commands).sendAndWait(any(Fail.class));
        verify(commands).sendAndWait(any(Cancel.class));
        verify(commands).sendAndWait(any(Reverse.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"NORMAL", "APPROVED"})
    void complete_allowsWhenKGuardStatusIsNormalOrApproved(String reviewStatus) {
        when(partnerQueries.risk("TXN-OK"))
                .thenReturn(new KGuardClient.Assessment("TXN-OK", 20, "LOW", reviewStatus, ""));

        service.complete("TXN-OK");

        verify(commands).sendAndWait(any(Complete.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"AWAITING_CONFIRMATION", "AWAITING_REVIEW", "REJECTED"})
    void complete_throwsConflictWhenKGuardValidationNotPassed(String reviewStatus) {
        when(partnerQueries.risk("TXN-BLOCKED"))
                .thenReturn(new KGuardClient.Assessment("TXN-BLOCKED", 75, "HIGH", reviewStatus, "Signal"));

        assertStatus(() -> service.complete("TXN-BLOCKED"), HttpStatus.CONFLICT);
        verify(commands, never()).sendAndWait(any(Complete.class));
    }

    // --- queries ---

    @Test
    void get_returnsViewWhenFound() {
        TransactionView view = new TransactionView(new Created(
                "TXN-1", TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, BigDecimal.ZERO, "REF-1", Instant.now()
        ));
        when(views.findById("TXN-1")).thenReturn(Optional.of(view));

        View response = service.get("TXN-1");

        assertThat(response.id()).isEqualTo("TXN-1");
    }

    @Test
    void get_throwsNotFoundWhenMissing() {
        when(views.findById("TXN-404")).thenReturn(Optional.empty());

        assertStatus(() -> service.get("TXN-404"), HttpStatus.NOT_FOUND);
    }

    @Test
    void list_usesFindAllWhenAccountIdNullAndFindByAccountIdOtherwise() {
        TransactionView view = new TransactionView(new Created(
                "TXN-1", TransactionType.CASH_DEPOSIT, "ACC-1", null, null,
                new BigDecimal("100.00"), Currency.MAD, BigDecimal.ZERO, "REF-1", Instant.now()
        ));
        when(views.findAll()).thenReturn(List.of(view));
        when(views.findByAccountId("ACC-1")).thenReturn(List.of(view));

        assertThat(service.list(null)).hasSize(1);
        assertThat(service.list("ACC-1")).hasSize(1);
        verify(views).findAll();
        verify(views).findByAccountId("ACC-1");
    }
}
