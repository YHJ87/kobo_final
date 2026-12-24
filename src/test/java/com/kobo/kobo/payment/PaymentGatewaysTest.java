package com.kobo.kobo.payment;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// 거래 키로 PG 고르기: pi_ 는 Stripe, 그 외는 Toss
class PaymentGatewaysTest {

    @Test
    @DisplayName("getProviderCode() 로 묶어서 거래 키에 맞는 PG 를 돌려줌")
    void pickByProviderCode() {
        TossPaymentGateway toss = mock(TossPaymentGateway.class);
        StripePaymentGateway stripe = mock(StripePaymentGateway.class);
        when(toss.getProviderCode()).thenReturn("TOSS");
        when(stripe.getProviderCode()).thenReturn("STRIPE");

        PaymentGateways gateways = new PaymentGateways(List.of(toss, stripe));

        assertThat(gateways.forTransaction("pi_3Nabc")).isSameAs(stripe);
        assertThat(gateways.forTransaction("tviva20261224")).isSameAs(toss);
    }

    @Test
    @DisplayName("providerOf: pi_ 로 시작하면 STRIPE, 비어 있거나 그 외는 TOSS")
    void providerOf() {
        assertThat(PaymentGateways.providerOf("pi_1")).isEqualTo("STRIPE");
        assertThat(PaymentGateways.providerOf("abc")).isEqualTo("TOSS");
        assertThat(PaymentGateways.providerOf(null)).isEqualTo("TOSS");
    }
}
