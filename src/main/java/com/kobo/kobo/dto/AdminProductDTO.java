package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 관리자 작품 목록 한 줄
@Data
public class AdminProductDTO {
    private Long productId;
    private Long sellerId;
    private String sellerNickname;
    private String category;
    private String title;
    private String titleJa;
    private Integer price;
    private String status;           // ON_SALE | HIDDEN | BLOCKED(관리자 중지)
    private LocalDateTime createdAt;
    private Integer salesCount;      // 결제 완료·구매확정된 판매 수 (환불 제외)
}
