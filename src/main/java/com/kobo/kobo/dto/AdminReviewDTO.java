package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 관리자 리뷰 목록 한 줄
@Data
public class AdminReviewDTO {
    private Long reviewId;
    private Long productId;
    private String productTitle;
    private String productTitleJa;
    private Long memberId;
    private String memberNickname;
    private String memberEmail;
    private Integer rating;
    private String content;
    private LocalDateTime createdAt;
    private boolean hidden;
    private String hiddenReason;
    private LocalDateTime hiddenAt;
}
