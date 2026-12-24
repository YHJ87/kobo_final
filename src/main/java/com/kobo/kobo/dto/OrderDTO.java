package com.kobo.kobo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDTO {
    private Long orderId;
    private Long buyerId;
    private String merchantUid;   // 토스페이먼츠 orderId (고유 주문번호)
    private String impUid;        // 토스페이먼츠 paymentKey 저장 (Stripe 결제 건은 'pi_...' PaymentIntent ID)
    private Integer totalAmount;  // 총 상품 금액
    private Integer usedPoint;    // 사용한 포인트
    private Integer payAmount;    // 실제 결제 금액 (totalAmount - usedPoint)
    private String orderStatus;   // PAID, CANCELED 등
    private LocalDateTime orderedAt;

    // 조회 시 조인되는 주문 상세 상품 목록
    private List<com.kobo.kobo.dto.OrderItemDTO> items;

    // Stripe(JPY)로 결제한 주문인지 여부
    //   OrderService.cancelOrder() 가 환불할 PG 를 고를 때 쓰는 기준('pi_' 로 시작)과 같음
    //   구매 내역에서 금액을 '원'으로 보여줄지 '엔'으로 보여줄지 정할 때 씀
    public boolean isPaidInJpy() {
        return payAmount != null && payAmount > 0 && impUid != null && impUid.startsWith("pi_");
    }

    // 화면 표시용 엔화 결제 금액. 결제 때와 같은 환산 규칙(10원 = 1엔, 최소 50엔)을 씀
    //   ※ StripePaymentGateway 의 KRW_PER_JPY / convertKrwToJpy() 와 반드시 같은 값을 유지해야 함
    //   ※ DB 에 실제 청구 엔화 금액이 저장되는 건 아니라서, 환율 정책을 바꾸면 이전 주문의 표시가 어긋남
    public Long getPayAmountJpy() {
        if (!isPaidInJpy()) {
            return null;
        }
        return Math.max(50L, Math.round((double) payAmount / 10));
    }

    // 전체 주문 취소 가능 여부 확인
    // 주문 상태가 PAID이고, 포함된 모든 상품이 아직 PAID(미확정/미다운로드) 상태여야 함
    public boolean isCancelable() {
        if (!"PAID".equals(this.orderStatus) || this.items == null || this.items.isEmpty()) {
            return false;
        }
        return this.items.stream()
                .allMatch(item -> "PAID".equals(item.getItemStatus()));
    }
}
