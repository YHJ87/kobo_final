package com.kobo.kobo.dto;

import lombok.Data;

// 카테고리별 인기 순위(1~3위)에 든 작품 한 건. 순위가 없는 작품은 이 목록에 나오지 않음
@Data
public class PopularRankDTO {
    private Long productId;
    private Integer rankNo;   // 1, 2, 3
}
