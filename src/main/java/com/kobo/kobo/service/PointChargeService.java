package com.kobo.kobo.service;

import com.kobo.kobo.dto.PointChargeDTO;
import com.kobo.kobo.mapper.PointMapper;
import com.kobo.kobo.payment.StripePaymentGateway;
import com.kobo.kobo.payment.TossPaymentGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/*
 포인트 충전. 작품 결제에 쓰는 결제 모듈(Toss · Stripe)을 그대로 재사용

 안전장치
  - 금액은 서버가 다시 검사 (1,000원 단위, 1,000~500,000원). 지급 포인트도 서버가 ChargePolicy 로 계산해요(화면 값은 믿지 않음)
  - merchant_uid 가 UNIQUE 라서 결제 완료 주소를 새로고침해도 포인트는 한 번만 들어감
  - 결제 승인(Toss confirm / Stripe 세션 검증)이 성공한 경우에만 지급
 오류는 IllegalArgumentException 의 메시지에 '화면 문구 키'(pc.err.*)를 담음
 */

@Slf4j
@Service
@RequiredArgsConstructor
public class PointChargeService {

    private final PointMapper pointMapper;
    private final TossPaymentGateway tossPaymentGateway;
    private final StripePaymentGateway stripePaymentGateway;

    @Transactional(readOnly = true)
    public List<PointChargeDTO> getRecentCharges(Long memberId) {
        return pointMapper.findRecentCharges(memberId, 10);
    }

    // Stripe(엔화) 결제 페이지 주소 만들기. 결제 금액은 원화 기준 금액을 그대로 넘기고, 게이트웨이가 10원=1엔으로 환산 */
    public String createStripeSession(Long memberId, String email, String merchantUid, int amount, String baseUrl) {
        requireValidAmount(amount);
        String successUrl = baseUrl + "/points/charge/stripe/success?session_id={CHECKOUT_SESSION_ID}"
                + "&orderId=" + merchantUid + "&amount=" + amount;
        String cancelUrl = baseUrl + "/points/charge/fail?message=Stripe_Payment_Canceled";
        return stripePaymentGateway.createJpyCheckoutSession(
                merchantUid, "Kobo Point " + amount + "P", amount, email, successUrl, cancelUrl);
    }

    // Toss 결제 승인 후 포인트 지급. 이미 처리된 결제면 그 기록을 그대로 돌려줘요(중복 지급 없음)
    @Transactional
    public PointChargeDTO confirmToss(Long memberId, String paymentKey, String merchantUid, int amount) {
        requireValidAmount(amount);
        PointChargeDTO done = pointMapper.findChargeByMerchantUid(merchantUid);
        if (done != null) {
            return sameMemberOrFail(done, memberId);
        }
        tossPaymentGateway.confirmPayment(paymentKey, merchantUid, amount);
        return credit(memberId, merchantUid, paymentKey, amount);
    }

    // Stripe 결제 검증 후 포인트 지급
    @Transactional
    public PointChargeDTO confirmStripe(Long memberId, String sessionId, String merchantUid, int amount) {
        requireValidAmount(amount);
        PointChargeDTO done = pointMapper.findChargeByMerchantUid(merchantUid);
        if (done != null) {
            return sameMemberOrFail(done, memberId);
        }
        String paymentIntentId = stripePaymentGateway.verifyAndGetPaymentIntentId(sessionId, merchantUid, amount);
        return credit(memberId, merchantUid, paymentIntentId, amount);
    }

    private PointChargeDTO credit(Long memberId, String merchantUid, String txKey, int amount) {
        PointChargeDTO charge = new PointChargeDTO();
        charge.setMemberId(memberId);
        charge.setMerchantUid(merchantUid);
        charge.setTxKey(txKey);
        charge.setPayAmount(amount);
        charge.setBasePoint(amount);
        charge.setBonusPoint(ChargePolicy.bonusFor(amount));
        charge.setBonusRate(ChargePolicy.rateFor(amount));
        try {
            pointMapper.insertCharge(charge);
        } catch (DuplicateKeyException e) {
            // 거의 동시에 같은 결제가 두 번 들어온 경우: 먼저 들어온 쪽이 지급했으니 여기서는 지급하지 않음
            log.warn("이미 처리된 포인트 충전 - merchantUid: {}", merchantUid);
            return sameMemberOrFail(pointMapper.findChargeByMerchantUid(merchantUid), memberId);
        }
        pointMapper.addPoint(memberId, charge.getTotalPoint());
        log.info("포인트 충전 완료 - memberId: {}, 결제: {}원, 지급: {}P (적립 {}%)",
                memberId, amount, charge.getTotalPoint(), charge.getBonusRate());
        return charge;
    }

    private PointChargeDTO sameMemberOrFail(PointChargeDTO charge, Long memberId) {
        if (charge == null || !charge.getMemberId().equals(memberId)) {
            throw new IllegalArgumentException("pc.err.invalid");
        }
        return charge;
    }

    private void requireValidAmount(int amount) {
        if (!ChargePolicy.isValidAmount(amount)) {
            throw new IllegalArgumentException("pc.err.amount");
        }
    }
}
