package com.kobo.kobo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

//하루치 판매 (그래프용)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DailySalesDTO {
    private LocalDate day;
    private int salesCount;
    private long grossAmount;
    private int heightPercent;     // 그래프 막대 높이 (0~100), 서비스가 계산해서 채움
}
