package com.kobo.kobo.dto;

import lombok.Data;

// 대시보드 TOP 목록 한 줄 (인기 작품 / 인기 크리에이터, 최근 30일 판매 기준)
@Data
public class AdminTopDTO {
    private Long id;               // 작품 번호 또는 크리에이터 회원 번호
    private String title;          // 작품명 또는 닉네임
    private String titleJa;
    private String subtitle;       // 작품이면 크리에이터 닉네임
    private int salesCount;
    private long grossAmount;
    private int widthPercent;      // 막대 길이(0~100): 1위 = 100, 서비스가 채움
}
