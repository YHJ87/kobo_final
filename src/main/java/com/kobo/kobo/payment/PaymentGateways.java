package com.kobo.kobo.payment;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/*
 결제 취소할 PG 고르기
 PaymentGateway 구현체를 getProviderCode() 로 묶어 두고, 거래 키를 보고 알맞은 쪽을 돌려줌
 환불·취소 코드는 "어느 회사인지" 몰라도 forTransaction(txKey).cancelPayment(...) 만 부르면 됨
 */
@Component
public class PaymentGateways {

    public static final String TOSS = "TOSS";
    public static final String STRIPE = "STRIPE";

    private final Map<String, PaymentGateway> byProvider;

    public PaymentGateways(List<PaymentGateway> gateways) {
        this.byProvider = gateways.stream()
                .collect(Collectors.toMap(PaymentGateway::getProviderCode, Function.identity()));
    }

    // 거래 키로 PG 판별: Stripe PaymentIntent 는 'pi_' 로 시작, 그 외는 Toss paymentKey
    public static String providerOf(String txKey) {
        return txKey != null && txKey.startsWith("pi_") ? STRIPE : TOSS;
    }

    public PaymentGateway forTransaction(String txKey) {
        PaymentGateway gateway = byProvider.get(providerOf(txKey));
        if (gateway == null) {
            throw new IllegalStateException("등록되지 않은 결제사: " + providerOf(txKey));
        }
        return gateway;
    }
}
