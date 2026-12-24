package com.kobo.kobo.dto;

import lombok.Data;

// 작품별 판매 통계 한 줄
@Data
public class ProductStatDTO {
    private Long productId;
    private String title;
    private String titleJa;
    private String status;
    private int salesCount;
    private long grossAmount;
    private Double avgRating;      // 리뷰가 없으면 null
    private int reviewCount;
}
