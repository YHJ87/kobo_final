package com.kobo.kobo.service;

import com.kobo.kobo.dto.*;
import com.kobo.kobo.mapper.OrderMapper;
import com.kobo.kobo.payment.PaymentGateways;
import com.kobo.kobo.payment.StripePaymentGateway;
import com.kobo.kobo.payment.TossPaymentGateway;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;
    private final SettlementService settlementService;
    private final TossPaymentGateway tossPaymentGateway;
    private final StripePaymentGateway stripePaymentGateway;
    private final PaymentGateways paymentGateways;

    @Transactional(readOnly = true)
    public List<CheckoutItemDTO> getCheckoutItems(Long buyerId, List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            throw new IllegalArgumentException("주문할 상품이 선택되지 않았습니다.");
        }
        List<CheckoutItemDTO> items = orderMapper.selectCheckoutItems(productIds);
        if (items.size() != productIds.size()) {
            throw new IllegalArgumentException("존재하지 않거나 판매 중지된 상품이 포함되어 있습니다.");
        }
        if (items.stream().anyMatch(item -> item.getSellerId().equals(buyerId))) {
            throw new IllegalArgumentException("본인이 등록한 디지털 상품은 구매할 수 없습니다.");
        }
        if (orderMapper.countAlreadyPurchased(buyerId, productIds) > 0) {
            throw new IllegalArgumentException("이미 구매한 디지털 콘텐츠가 포함되어 있습니다.");
        }
        return items;
    }

    // 이 회원이 이 작품을 이미 구매(결제 완료·구매확정)했는지
    @Transactional(readOnly = true)
    public boolean hasPurchased(Long buyerId, Long productId) {
        return orderMapper.countPurchasedByMember(buyerId, productId) > 0;
    }

    @Transactional(readOnly = true)
    public int getMemberPoint(Long memberId) {
        Integer point = orderMapper.selectMemberPoint(memberId);
        return point != null ? point : 0;
    }

    // 1. 일본(JPY) Stripe Checkout 세션 URL 생성
    @Transactional(readOnly = true)
    public String createStripeCheckoutSession(
            Long buyerId,
            String buyerEmail,
            String merchantUid,
            List<Long> productIds,
            Integer usedPoint,
            String baseUrl
    ) {
        int safeUsedPoint = (usedPoint == null || usedPoint < 0) ? 0 : usedPoint;
        List<CheckoutItemDTO> items = getCheckoutItems(buyerId, productIds);
        int totalAmount = items.stream().mapToInt(CheckoutItemDTO::getPrice).sum();

        validatePoint(buyerId, totalAmount, safeUsedPoint);
        int payAmountKrw = totalAmount - safeUsedPoint;

        String orderName = items.size() == 1
                ? items.get(0).getTitle()
                : items.get(0).getTitle() + " 외 " + (items.size() - 1) + "건";

        String productIdsParam = String.join(",", productIds.stream().map(String::valueOf).toList());
        String successUrl = baseUrl + "/orders/stripe/success?session_id={CHECKOUT_SESSION_ID}"
                + "&orderId=" + merchantUid
                + "&productIds=" + productIdsParam
                + "&usedPoint=" + safeUsedPoint;
        String cancelUrl = baseUrl + "/orders/fail?message=Stripe_Payment_Canceled";

        return stripePaymentGateway.createJpyCheckoutSession(
                merchantUid, orderName, payAmountKrw, buyerEmail, successUrl, cancelUrl
        );
    }

    // 2. 한국(KRW - Toss) 또는 전액 포인트 결제 승인 및 주문 생성
    @Transactional
    public OrderDTO confirmPaymentAndCreateOrder(
            Long buyerId,
            String paymentKey,
            String merchantUid,
            Integer amount,
            List<Long> productIds,
            Integer usedPoint
    ) {
        int safeUsedPoint = (usedPoint == null || usedPoint < 0) ? 0 : usedPoint;
        List<CheckoutItemDTO> items = getCheckoutItems(buyerId, productIds);
        int totalAmount = items.stream().mapToInt(CheckoutItemDTO::getPrice).sum();

        validatePoint(buyerId, totalAmount, safeUsedPoint);

        int expectedPayAmount = totalAmount - safeUsedPoint;
        if (!Objects.equals(expectedPayAmount, amount)) {
            throw new IllegalArgumentException(
                    String.format("결제 금액이 일치하지 않습니다. (요청: %d, 실제: %d)", amount, expectedPayAmount)
            );
        }

        // 포인트를 승인보다 먼저 차감. 잔액이 모자라면 여기서 멈춰서 결제 승인까지 가지 않음
        deductPointOrFail(buyerId, safeUsedPoint);

        if (expectedPayAmount <= 0) {
            return saveOrder(buyerId, merchantUid, "POINT_ONLY_" + merchantUid, totalAmount, safeUsedPoint, 0, items, productIds);
        }

        tossPaymentGateway.confirmPayment(paymentKey, merchantUid, expectedPayAmount);
        try {
            return saveOrder(buyerId, merchantUid, paymentKey, totalAmount, safeUsedPoint, expectedPayAmount, items, productIds);
        } catch (RuntimeException e) {
            // 승인은 됐는데 주문 저장이 실패하면 돈만 빠지니까 결제를 바로 취소 (DB 는 트랜잭션 롤백)
            cancelAfterFailure(paymentKey, e);
            throw e;
        }
    }

    // 3. 일본(JPY - Stripe) 결제 검증 및 주문 생성
    @Transactional
    public OrderDTO confirmStripeOrder(
            Long buyerId,
            String sessionId,
            String merchantUid,
            List<Long> productIds,
            Integer usedPoint
    ) {
        int safeUsedPoint = (usedPoint == null || usedPoint < 0) ? 0 : usedPoint;
        List<CheckoutItemDTO> items = getCheckoutItems(buyerId, productIds);
        int totalAmount = items.stream().mapToInt(CheckoutItemDTO::getPrice).sum();

        validatePoint(buyerId, totalAmount, safeUsedPoint);
        int expectedPayAmountKrw = totalAmount - safeUsedPoint;

        // Stripe 세션 검증 및 환불용 PaymentIntent ID 추출
        // Stripe 는 돌아온 시점에 이미 결제가 끝나 있어서, 이후 단계가 실패하면 결제를 취소해 줘야 함
        String paymentIntentId = stripePaymentGateway.verifyAndGetPaymentIntentId(
                sessionId, merchantUid, expectedPayAmountKrw
        );
        try {
            deductPointOrFail(buyerId, safeUsedPoint);
            return saveOrder(buyerId, merchantUid, paymentIntentId, totalAmount, safeUsedPoint, expectedPayAmountKrw, items, productIds);
        } catch (RuntimeException e) {
            cancelAfterFailure(paymentIntentId, e);
            throw e;
        }
    }

    // 잔액 조건이 붙은 UPDATE. 0건이면 그사이 다른 주문이 포인트를 먼저 써 버린 것
    private void deductPointOrFail(Long buyerId, int usedPoint) {
        if (usedPoint > 0 && orderMapper.deductMemberPoint(buyerId, usedPoint) == 0) {
            throw new IllegalStateException("보유 포인트가 부족합니다.");
        }
    }

    // 보상 취소. 취소까지 실패하면 수동 처리가 필요해서 로그를 남김
    private void cancelAfterFailure(String txKey, RuntimeException cause) {
        try {
            paymentGateways.forTransaction(txKey).cancelPayment(txKey, "주문 저장 실패로 자동 취소");
        } catch (RuntimeException cancelError) {
            log.error("결제 자동 취소 실패 - 수동 환불 필요. txKey={}, 원인={}", txKey, cause.getMessage(), cancelError);
        }
    }

    private void validatePoint(Long buyerId, int totalAmount, int safeUsedPoint) {
        if (safeUsedPoint > 0) {
            int currentPoint = getMemberPoint(buyerId);
            if (safeUsedPoint > currentPoint) {
                throw new IllegalArgumentException("보유 포인트가 부족합니다.");
            }
            if (safeUsedPoint > totalAmount) {
                throw new IllegalArgumentException("사용 포인트가 총 상품 금액을 초과할 수 없습니다.");
            }
        }
    }

    // 주문·주문상품 저장 + 판매 알림 + 장바구니 정리 (포인트 차감은 호출하는 쪽에서 먼저 함)
    private OrderDTO saveOrder(
            Long buyerId,
            String merchantUid,
            String transactionKey,
            int totalAmount,
            int usedPoint,
            int payAmount,
            List<CheckoutItemDTO> items,
            List<Long> productIds
    ) {
        OrderDTO order = OrderDTO.builder()
                .buyerId(buyerId)
                .merchantUid(merchantUid)
                .impUid(transactionKey)
                .totalAmount(totalAmount)
                .usedPoint(usedPoint)
                .payAmount(payAmount)
                .orderStatus("PAID")
                .build();
        orderMapper.insertOrder(order);

        for (CheckoutItemDTO item : items) {
            OrderItemDTO orderItem = OrderItemDTO.builder()
                    .orderId(order.getOrderId())
                    .productId(item.getProductId())
                    .sellerId(item.getSellerId())
                    .orderPrice(item.getPrice())
                    .itemStatus("PAID")
                    .build();
            orderMapper.insertOrderItem(orderItem);
            // 크리에이터에게 '내 작품이 판매됨' 알림 (내가 내 작품을 산 경우는 막혀 있어서 여기까지 오지 않음)
            orderMapper.insertSaleNotification(item.getSellerId(), item.getProductId());
        }

        orderMapper.deleteCartItemsAfterOrder(buyerId, productIds);

        return order;
    }

    @Transactional(readOnly = true)
    public List<OrderDTO> getMyOrders(Long buyerId) {
        return orderMapper.selectOrdersByBuyerId(buyerId);
    }

    @Transactional
    public DownloadFileDTO prepareSecureDownload(Long orderItemId, Long buyerId) {
        DownloadFileDTO info = orderMapper.selectDownloadFileInfo(orderItemId);
        if (info == null || !info.getBuyerId().equals(buyerId)) {
            throw new IllegalArgumentException("파일 다운로드 권한이 없습니다.");
        }
        if (!"PAID".equals(info.getItemStatus()) && !"CONFIRMED".equals(info.getItemStatus())) {
            throw new IllegalStateException("취소되었거나 다운로드할 수 없는 상태의 상품입니다.");
        }
        if ("PAID".equals(info.getItemStatus())) {
            settlementService.confirmOrderItemAndSettle(orderItemId, buyerId);
        }
        return info;
    }

    /*
     4. 구매자 주문 취소 (다운로드 전까지만)
     관리자 환불(RefundService)과 같은 순서
       1) 주문 행 잠금(FOR UPDATE) + 상태 확인
       2) 조건부 UPDATE 로 취소 표시 — 0건이면 다른 요청이 먼저 처리한 것이라 중단
       3) 상품 취소 · 취소 기록 · 포인트 복구
       4) PG 취소는 맨 마지막 (실패하면 예외 → 위 DB 작업 전부 롤백)
     */
    @Transactional
    public void cancelOrder(Long orderId, Long buyerId, String cancelReason) {
        OrderCancelDTO order = orderMapper.selectOrderForCancel(orderId, buyerId);
        if (order == null) {
            throw new IllegalArgumentException("존재하지 않거나 취소 권한이 없는 주문입니다.");
        }
        if (!"PAID".equals(order.getOrderStatus())) {
            throw new IllegalStateException("이미 취소되었거나 결제 완료 상태가 아닌 주문입니다.");
        }
        if (order.getConfirmedCount() > 0) {
            throw new IllegalStateException("이미 다운로드하거나 구매확정된 상품이 포함되어 있어 주문을 취소할 수 없습니다.");
        }
        if (orderMapper.updateOrderStatusToCanceled(orderId) == 0) {
            throw new IllegalStateException("이미 취소되었거나 결제 완료 상태가 아닌 주문입니다.");
        }
        // 잠근 뒤에 다운로드(구매확정)가 끼어들었으면 상품 일부가 PAID 가 아니라서 수가 안 맞음 → 전부 롤백
        if (orderMapper.updateOrderItemsStatusToCanceled(orderId) != order.getItemCount()) {
            throw new IllegalStateException("이미 다운로드하거나 구매확정된 상품이 포함되어 있어 주문을 취소할 수 없습니다.");
        }
        // 누가 취소했는지 기록 (관리자 거래 화면에 '구매자 취소 / 관리자 환불'로 보여줌)
        orderMapper.recordCancelInfo(orderId, "BUYER", cancelReason);

        if (order.getUsedPoint() != null && order.getUsedPoint() > 0) {
            orderMapper.refundMemberPoint(buyerId, order.getUsedPoint());
        }

        // 마지막: 실제 결제 취소 (포인트 전액 결제는 PG 호출 없음)
        if (order.getPayAmount() != null && order.getPayAmount() > 0) {
            paymentGateways.forTransaction(order.getImpUid()).cancelPayment(order.getImpUid(), cancelReason);
        }
    }
}
