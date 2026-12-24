package com.kobo.kobo.dto;

import lombok.Data;

@Data
public class OrderCancelDTO {
    private Long orderId;
    private Long buyerId;
    private String merchantUid;
    private String impUid;        // 토스 paymentKey
    private Integer totalAmount;
    private Integer usedPoint;
    private Integer payAmount;
    private String orderStatus;
    private int confirmedCount;   // 이미 구매확정된 상품 수 (1건이라도 있으면 취소 불가)
}