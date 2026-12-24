package com.kobo.kobo.dto;

import lombok.Data;

// 작품의 리뷰 요약 (평균 별점 · 개수)
@Data
public class ReviewSummaryDTO {
    private Double avgRating;   // 리뷰가 없으면 null
    private Integer reviewCount;

    // 화면에서 '4.3' 처럼 소수 첫째 자리로 보여줄 때 씀
    public String getAvgText() {
        return avgRating == null ? "-" : String.format("%.1f", avgRating);
    }
    // 별 채우기 비율(0~100). 반올림해서 0.5 단위 근사 없이 깔끔한 % 로 씀
    public int getAvgPercent() {
        return avgRating == null ? 0 : (int) Math.round(avgRating / 5.0 * 100);
    }
}
