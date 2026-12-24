package com.kobo.kobo.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

// 충전 금액 하나와 그때 받는 적립 (충전 화면의 금액 버튼·적립률 표에 씀)
@Getter
@AllArgsConstructor
public class ChargeOptionDTO {
    private final int amount;        // 결제 금액(원) = 기본 포인트
    private final int ratePercent;   // 적립률(%)
    private final int bonusPoint;    // 적립 포인트
    private final int totalPoint;    // 받는 포인트 합계
}
