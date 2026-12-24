package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CartItemDTO {
    private Long cartId;
    private Long memberId;
    private Long productId;
    private LocalDateTime createdAt;

    // 조인 조회용 (상품 및 크리에이터 정보)
    private String category;
    private String title;
    private String titleJa;   // 일본어 제목
    private Integer price;
    private String thumbnailUrl;
    private String sellerNickname;
}