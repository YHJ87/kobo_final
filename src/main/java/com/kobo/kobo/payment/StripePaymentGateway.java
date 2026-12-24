package com.kobo.kobo.payment;

import com.stripe.Stripe;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class StripePaymentGateway implements PaymentGateway {

    @Value("${stripe.secret-key}")
    private String stripeSecretKey;

    // 환율 정책: 1 JPY = 10 KRW (예: 10,000원 -> 1,000엔)
    private static final int KRW_PER_JPY = 10;

    @PostConstruct
    public void init() {
        Stripe.apiKey = stripeSecretKey;
    }

    @Override
    public String getProviderCode() {
        return "STRIPE";
    }

    public long convertKrwToJpy(int krwAmount) {
        return Math.max(50L, Math.round((double) krwAmount / KRW_PER_JPY)); // Stripe JPY 최소 결제금액 50엔
    }

    // 일본(JPY) Stripe Checkout 세션 생성 및 결제 URL 반환
    public String createJpyCheckoutSession(
            String merchantUid,
            String orderName,
            int payAmountKrw,
            String buyerEmail,
            String successUrl,
            String cancelUrl
    ) {
        long jpyAmount = convertKrwToJpy(payAmountKrw);

        try {
            SessionCreateParams.Builder paramsBuilder = SessionCreateParams.builder()
                    .setMode(SessionCreateParams.Mode.PAYMENT)
                    .setSuccessUrl(successUrl)
                    .setCancelUrl(cancelUrl)
                    .setClientReferenceId(merchantUid)
                    .addAllPaymentMethodType(List.of(
                            SessionCreateParams.PaymentMethodType.CARD
                    ))
                    .addLineItem(
                            SessionCreateParams.LineItem.builder()
                                    .setQuantity(1L)
                                    .setPriceData(
                                            SessionCreateParams.LineItem.PriceData.builder()
                                                    .setCurrency("jpy")
                                                    .setUnitAmount(jpyAmount) // JPY는 Zero-decimal 통화이므로 정수 그대로 입력
                                                    .setProductData(
                                                            SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                                                    .setName(orderName)
                                                                    .setDescription("Kobo Digital Contents (KRW " + payAmountKrw + "₩)")
                                                                    .build()
                                                    )
                                                    .build()
                                    )
                                    .build()
                    );

            if (buyerEmail != null && buyerEmail.contains("@")) {
                paramsBuilder.setCustomerEmail(buyerEmail);
            }

            Session session = Session.create(paramsBuilder.build());
            log.info("Stripe JPY Checkout 세션 생성 완료 - orderId: {}, jpyAmount: ¥{}", merchantUid, jpyAmount);
            return session.getUrl();
        } catch (Exception e) {
            log.error("Stripe 세션 생성 실패", e);
            throw new IllegalStateException("Stripe 결제 페이지 생성에 실패했습니다: " + e.getMessage());
        }
    }

    //Stripe 결제 완료 검증 후 PaymentIntent ID 반환
    public String verifyAndGetPaymentIntentId(String sessionId, String expectedMerchantUid, int expectedPayAmountKrw) {
        try {
            Session session = Session.retrieve(sessionId);
            if (!"paid".equalsIgnoreCase(session.getPaymentStatus())) {
                throw new IllegalStateException("Stripe 결제가 완료되지 않은 상태입니다: " + session.getPaymentStatus());
            }
            if (!expectedMerchantUid.equals(session.getClientReferenceId())) {
                throw new IllegalArgumentException("주문번호가 일치하지 않습니다.");
            }
            long expectedJpy = convertKrwToJpy(expectedPayAmountKrw);
            if (session.getAmountTotal() == null || session.getAmountTotal() != expectedJpy) {
                throw new IllegalArgumentException("Stripe 결제 엔화 금액이 일치하지 않습니다.");
            }
            return session.getPaymentIntent(); // 환불 시 사용할 pi_... ID
        } catch (Exception e) {
            log.error("Stripe 세션 검증 실패 - sessionId: {}", sessionId, e);
            throw new IllegalStateException("Stripe 결제 검증 실패: " + e.getMessage());
        }
    }

    @Override
    public void cancelPayment(String paymentIntentId, String cancelReason) {
        try {
            RefundCreateParams params = RefundCreateParams.builder()
                    .setPaymentIntent(paymentIntentId)
                    .setReason(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                    .build();
            Refund.create(params);
            log.info("Stripe 환불 완료 - paymentIntentId: {}", paymentIntentId);
        } catch (Exception e) {
            log.error("Stripe 환불 실패 - paymentIntentId: {}", paymentIntentId, e);
            throw new IllegalStateException("Stripe 환불 처리에 실패했습니다: " + e.getMessage());
        }
    }
}