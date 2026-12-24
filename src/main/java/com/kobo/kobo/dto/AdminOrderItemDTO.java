package com.kobo.kobo.dto;

import lombok.Data;

//관리자 거래 상세: 주문에 담긴 작품 1건
@Data
public class AdminOrderItemDTO {
    private Long orderId;
    private Long orderItemId;
    private Long productId;
    private String title;
    private String titleJa;       // 일본어 제목(없으면 null → 한국어 제목을 대신 보여줌)
    private Integer orderPrice;   // 주문 당시 가격
    private String itemStatus;    // PAID(다운로드 전) | CONFIRMED(구매확정) | CANCELED
    private String sellerNickname;
}
