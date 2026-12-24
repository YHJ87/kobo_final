package com.kobo.kobo.dto;

import lombok.Data;
import java.util.List;

 //관리자 목록 화면 공통 '한 페이지' 결과 + 화면에 다시 채울 검색 조건
 // q / filter / filter2 는 서버가 정리한 값이라 검색창·페이지 링크에 그대로 다시 써도 안전함

@Data
public class AdminPageDTO<T> {
    private List<T> items;
    private int totalCount;
    private int page;         // 현재 페이지 (1부터)
    private int size;
    private int totalPages;   // 결과가 없어도 1
    private String q;         // 검색어
    private String filter;    // 첫 번째 필터 (화면마다 의미가 다름: 상태 / 역할)
    private String filter2;   // 두 번째 필터 (작품: 카테고리)

    public int getStartPage() { return Math.max(1, Math.min(page - 2, totalPages - 4)); }
    public int getEndPage() { return Math.min(totalPages, getStartPage() + 4); }
}
