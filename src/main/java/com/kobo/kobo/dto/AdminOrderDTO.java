package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

//관리자 거래(주문) 목록 한 줄
@Data
public class AdminOrderDTO {
    private Long orderId;
    private String merchantUid;
    private String impUid;
    private Integer totalAmount;
    private Integer usedPoint;
    private Integer payAmount;
    private String orderStatus;      // PAID | CANCELED
    private LocalDateTime orderedAt;
    private String buyerEmail;
    private String buyerNickname;
    private Integer itemCount;
    // 목록에는 '첫 작품 + 외 N건'으로 보여줌 (제목을 쉼표로 이으면 제목 속 쉼표와 헷갈려서)
    private String firstTitle;       // 첫 번째 작품 제목
    private String firstTitleJa;
    private java.util.List<AdminOrderItemDTO> items = new java.util.ArrayList<>();   // 상세 보기용 작품 목록
    // 취소 기록 (구매자 취소 / 관리자 환불)
    private String canceledBy;       // BUYER | ADMIN
    private String cancelReason;
    private LocalDateTime canceledAt;

    // 결제 수단: 실제 결제액이 0 이면 포인트 전액, 'pi_' 로 시작하면 Stripe, 그 외는 Toss
    // (OrderService.cancelOrder 가 환불 수단을 고르는 기준과 같음)
    public String getPayMethod() {
        if (payAmount == null || payAmount == 0) return "POINT";
        return impUid != null && impUid.startsWith("pi_") ? "STRIPE" : "TOSS";
    }
}
