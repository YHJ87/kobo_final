package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 구매자 리뷰. 작성 폼 입력(rating, content)과 화면 표시용 조인 값을 함께 씀
@Data
public class ReviewDTO {
    private Long reviewId;
    private Long productId;
    private Long memberId;
    private Integer rating;        // 1~5
    private String content;        // 선택, 500자 이내
    private boolean hidden;        // 관리자가 숨긴 리뷰 (본인에게만 안내)
    private LocalDateTime createdAt;

    // 화면 표시용 (작성자)
    private String nickname;
    private String profileImage;
}
