package com.kobo.kobo.service;

import com.kobo.kobo.dto.OrderCancelDTO;
import com.kobo.kobo.dto.SettlementDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.NotificationMapper;
import com.kobo.kobo.mapper.OrderMapper;
import com.kobo.kobo.mapper.SettlementMapper;
import com.kobo.kobo.payment.StripePaymentGateway;
import com.kobo.kobo.payment.TossPaymentGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/*
 관리자 환불(주문 강제 취소)

 구매자 본인 취소(OrderService.cancelOrder)는 '다운로드/구매확정 전'까지만 되지만,
 관리자 환불은 구매확정된 주문도 되돌림. 그래서 이미 크리에이터에게 쌓인 정산도 함께 회수

 처리 순서(전부 한 트랜잭션):
 1) 주문 행 잠금 + 상태 확인 → 2) 주문 취소 표시(조건부 UPDATE) → 3) 정산 되돌림 + 크리에이터 잔액 회수
 → 4) 상품 상태 취소 → 5) 사용 포인트 복구 → 6) 취소 기록 → 7) 작업 기록 → 8) 마지막에 PG 환불 호출
 PG 환불을 맨 마지막에 두는 이유: 앞 단계가 실패하면 PG 는 건드리지 않고 DB 만 롤백하면 되고,
 PG 호출이 실패하면 예외로 DB 변경 전체가 롤백돼서 '돈은 안 돌려줬는데 주문은 취소됨' 상태가 안 생김
 */

@Slf4j
@Service
@RequiredArgsConstructor
public class RefundService {

    static final int MAX_REASON = 200;

    private final OrderMapper orderMapper;
    private final SettlementMapper settlementMapper;
    private final TossPaymentGateway tossPaymentGateway;
    private final StripePaymentGateway stripePaymentGateway;
    private final AuditService auditService;
    private final NotificationMapper notificationMapper;   // 환불 알림

    @Transactional
    public void refundByAdmin(Long adminId, Long orderId, String reason) {
        String cleanReason = normalizeReason(reason);

        OrderCancelDTO order = orderMapper.selectOrderForAdminCancel(orderId);
        if (order == null) {
            throw new AdminOpException("ad.err.orderNotFound");
        }
        if (!"PAID".equals(order.getOrderStatus())) {
            throw new AdminOpException("ad.err.notRefundable");
        }
        if (orderMapper.updateOrderStatusToCanceled(orderId) == 0) {
            throw new AdminOpException("ad.err.notRefundable");
        }

        // 구매확정되어 이미 정산된 건은 정산을 되돌리고 크리에이터 잔액에서 회수
        int reversedTotal = 0;
        List<SettlementDTO> settlements = settlementMapper.selectActiveSettlementsByOrder(orderId);
        for (SettlementDTO s : settlements) {
            if (settlementMapper.markSettlementReversed(s.getSettlementId()) == 1) {
                settlementMapper.subtractCreatorBalance(s.getSellerId(), s.getNetAmount());
                reversedTotal += s.getNetAmount();
                // 정산이 회수된 크리에이터에게 알림
                notificationMapper.insertNotice(s.getSellerId(), "SALE_REFUNDED", null, s.getNetAmount());
            }
        }

        orderMapper.updateAllOrderItemsToCanceled(orderId);

        int usedPoint = order.getUsedPoint() == null ? 0 : order.getUsedPoint();
        if (usedPoint > 0) {
            orderMapper.refundMemberPoint(order.getBuyerId(), usedPoint);
        }

        orderMapper.recordCancelInfo(orderId, "ADMIN", cleanReason);
        // 구매자에게 환불 알림 (금액 = 카드 환불액 + 복구 포인트)
        notificationMapper.insertNotice(order.getBuyerId(), "ORDER_REFUNDED", null, nz(order.getPayAmount()) + usedPoint);
        auditService.log(adminId, "ORDER_REFUND", "ORDER", orderId,
                order.getMerchantUid() + " / 사유: " + cleanReason
                        + " / 환불 " + nz(order.getPayAmount()) + "원, 포인트 복구 " + usedPoint + "P, 정산 회수 " + reversedTotal + "원");

        // 마지막: 실제 결제 취소 (실결제액이 0 인 포인트 전액 결제는 PG 호출 없음)
        if (order.getPayAmount() != null && order.getPayAmount() > 0) {
            callGateway(order.getImpUid(), cleanReason);
        }
    }

    // 결제 수단 판별: 'pi_' 로 시작하면 Stripe PaymentIntent, 그 외는 Toss paymentKey (OrderService.cancelOrder 와 같은 기준)
    private void callGateway(String txKey, String reason) {
        if (txKey != null && txKey.startsWith("pi_")) {
            stripePaymentGateway.cancelPayment(txKey, reason);
        } else {
            tossPaymentGateway.cancelPayment(txKey, reason);
        }
    }

    // 사유는 필수(분쟁 대비), 공백 정리 후 200자까지
    static String normalizeReason(String reason) {
        String r = reason == null ? "" : reason.trim().replaceAll("\\s+", " ");
        if (r.isEmpty()) {
            throw new AdminOpException("ad.err.reasonRequired");
        }
        return r.length() > MAX_REASON ? r.substring(0, MAX_REASON) : r;
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
