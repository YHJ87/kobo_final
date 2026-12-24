package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 포인트 충전 기록 1건
@Data
public class PointChargeDTO {
    private Long chargeId;
    private Long memberId;
    private String merchantUid;
    private String txKey;
    private Integer payAmount;     // 결제 금액(원)
    private Integer basePoint;     // 기본 포인트
    private Integer bonusPoint;    // 적립 포인트
    private Integer bonusRate;     // 적용 적립률(%)
    private LocalDateTime createdAt;

    // 관리자 충전 내역 화면용 조인 값
    private String memberNickname;
    private String memberEmail;

    public int getTotalPoint() {
        return (basePoint == null ? 0 : basePoint) + (bonusPoint == null ? 0 : bonusPoint);
    }
}
