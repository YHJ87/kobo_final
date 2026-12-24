package com.kobo.kobo.dto;

import lombok.Data;

// 작품 미리보기 이미지 1장 (product_image 한 행)
@Data
public class ProductImageDTO {
    private Long imageId;
    private Long productId;
    private String imageUrl;   // 예: /uploads/previews/UUID.png
    private Integer sortOrder;
}
