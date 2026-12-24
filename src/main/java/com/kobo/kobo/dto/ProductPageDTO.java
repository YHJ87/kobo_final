package com.kobo.kobo.dto;

import lombok.Data;
import java.util.List;

/*
 작품 목록 한 페이지 분량의 결과 + 화면에 다시 채워 넣을 검색 조건
 keyword/category/sort 는 서버가 한 번 정리(공백 정리, 허용된 값만)한 값이라서
 검색창·정렬·페이지 링크에 그대로 다시 써도 안전함
 */

@Data
public class ProductPageDTO {
    private List<ProductDTO> items;   // 이번 페이지 작품들
    private int totalCount;           // 조건에 맞는 전체 작품 수
    private int page;                 // 현재 페이지 (1부터)
    private int size;                 // 한 페이지 작품 수
    private int totalPages;           // 전체 페이지 수 (결과가 없어도 1)

    private String category;          // ALL | CHARACTER | BACKGROUND | COSTUME | OTHER
    private String keyword;           // 정리된 검색어 (없으면 빈 문자열)
    private String sort;              // latest | priceAsc | priceDesc

    // 페이지 번호 목록의 시작 (현재 페이지 앞뒤 2개씩, 총 5칸)
    public int getStartPage() {
        return Math.max(1, Math.min(page - 2, totalPages - 4));
    }

    // 페이지 번호 목록의 끝
    public int getEndPage() {
        return Math.min(totalPages, getStartPage() + 4);
    }
}
