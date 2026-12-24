package com.kobo.kobo.dto;

import lombok.Data;

// 크리에이터 판매 통계 요약 (환불·취소 건은 제외)
@Data
public class CreatorStatsDTO {
    private int totalSales;        // 누적 판매 건수
    private long totalGross;       // 누적 판매 금액
    private int monthSales;        // 이번 달 판매 건수
    private long monthGross;       // 이번 달 판매 금액
    private int productCount;      // 등록 작품 수
    private int followerCount;     // 팔로워 수
}
