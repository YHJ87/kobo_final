package com.kobo.kobo.dto;

import lombok.Data;

@Data
public class CheckoutItemDTO {
    private Long productId;
    private Long sellerId;
    private String title;
    private String titleJa;   // 일본어 제목 (없으면 null → 화면이 title 로 대체)
    private Integer price;
    private String thumbnailUrl;
    private String sellerNickname;
}