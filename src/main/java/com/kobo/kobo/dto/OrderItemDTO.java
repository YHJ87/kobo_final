package com.kobo.kobo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderItemDTO {
    private Long orderItemId;
    private Long orderId;
    private Long productId;
    private Long sellerId;
    private Integer orderPrice;
    private String itemStatus;    // PAID, REFUNDED 등

    // 구매 내역 화면 출력용 조인 필드
    private String productTitle;
    private String productTitleJa;   // 일본어 제목
    private String thumbnailUrl;
    private String fileUrl;       // 디지털 콘텐츠 다운로드 경로
    private String sellerNickname;
}