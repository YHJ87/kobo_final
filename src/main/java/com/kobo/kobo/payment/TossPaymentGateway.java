package com.kobo.kobo.payment;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

@Slf4j
@Component
public class TossPaymentGateway implements PaymentGateway {

    @Value("${toss.payments.secret-key}")
    private String tossSecretKey;

    @Value("${toss.payments.confirm-url}")
    private String tossConfirmUrl;

    @Override
    public String getProviderCode() {
        return "TOSS";
    }

    public void confirmPayment(String paymentKey, String orderId, Integer amount) {
        String encodedAuth = Base64.getEncoder()
                .encodeToString((tossSecretKey + ":").getBytes(StandardCharsets.UTF_8));

        RestClient restClient = RestClient.create();
        Map<String, Object> requestBody = Map.of(
                "paymentKey", paymentKey,
                "orderId", orderId,
                "amount", amount
        );

        try {
            restClient.post()
                    .uri(tossConfirmUrl)
                    .header("Authorization", "Basic " + encodedAuth)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);
            log.info("Toss 결제 승인 완료 - orderId: {}", orderId);
        } catch (RestClientResponseException e) {
            log.error("Toss 결제 승인 실패 - status: {}, body: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new IllegalStateException("토스 결제 승인 실패: " + e.getResponseBodyAsString());
        }
    }

    @Override
    public void cancelPayment(String paymentKey, String cancelReason) {
        String encodedAuth = Base64.getEncoder()
                .encodeToString((tossSecretKey + ":").getBytes(StandardCharsets.UTF_8));

        RestClient restClient = RestClient.create();
        String cancelUrl = "https://api.tosspayments.com/v1/payments/" + paymentKey + "/cancel";

        try {
            restClient.post()
                    .uri(cancelUrl)
                    .header("Authorization", "Basic " + encodedAuth)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("cancelReason", cancelReason))
                    .retrieve()
                    .body(Map.class);
            log.info("Toss 결제 취소 완료 - paymentKey: {}", paymentKey);
        } catch (RestClientResponseException e) {
            log.error("Toss 결제 취소 실패 - body: {}", e.getResponseBodyAsString());
            throw new IllegalStateException("토스 결제 취소 실패: " + e.getResponseBodyAsString());
        }
    }
}