package com.krachelfahd.transaction.service;

import com.krachelfahd.transaction.client.AccountClient;
import com.krachelfahd.transaction.client.FeesFxClient;
import com.krachelfahd.transaction.client.KGuardClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PartnerQueryServiceTest {

    @Mock
    private AccountClient accounts;

    @Mock
    private FeesFxClient fees;

    @Mock
    private KGuardClient guard;

    @InjectMocks
    private PartnerQueryService service;

    @Test
    void account_delegatesToAccountClient() {
        var expected = new AccountClient.Account(
                "ACC-1", "1", "ESSENTIEL", "MAD", "ACTIF",
                new BigDecimal("1000.00"), new BigDecimal("20000.00"),
                new BigDecimal("10000.00"), new BigDecimal("3000.00")
        );
        when(accounts.get("ACC-1")).thenReturn(expected);

        assertThat(service.account("ACC-1")).isEqualTo(expected);
    }

    @Test
    void calculate_delegatesToFeesFxClient() {
        var request = new FeesFxClient.FeeRequest("NATIONAL_TRANSFER", new BigDecimal("1000.00"), "MAD");
        var expected = new FeesFxClient.FeeResponse("NATIONAL_1", new BigDecimal("3.00"), new BigDecimal("1003.00"));
        when(fees.calculate(request)).thenReturn(expected);

        assertThat(service.calculate(request)).isEqualTo(expected);
    }

    @Test
    void convert_delegatesToFeesFxClient() {
        var request = new FeesFxClient.ConversionRequest(new BigDecimal("100.00"), "EUR", "MAD");
        var expected = new FeesFxClient.ConversionResponse(new BigDecimal("1080.00"));
        when(fees.convert(request)).thenReturn(expected);

        assertThat(service.convert(request)).isEqualTo(expected);
    }

    @Test
    void assess_delegatesToKGuardClient() {
        var request = new KGuardClient.Request("TXN-1", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("1000.00"), null, null);
        var expected = new KGuardClient.Assessment("TXN-1", 20, "LOW", "NORMAL", "Nouveau bénéficiaire +20");
        when(guard.assess(request)).thenReturn(expected);

        assertThat(service.assess(request)).isEqualTo(expected);
    }

    @Test
    void risk_delegatesToKGuardClient() {
        var expected = new KGuardClient.Assessment("TXN-1", 75, "HIGH", "AWAITING_REVIEW", "Montant très élevé +35");
        when(guard.get("TXN-1")).thenReturn(expected);

        assertThat(service.risk("TXN-1")).isEqualTo(expected);
    }
}
