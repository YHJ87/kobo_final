package com.kobo.kobo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementDTO {
    private Long settlementId;
    private Long orderItemId;
    private Long sellerId;
    private Integer grossAmount;   // 판매 원금 (order_price)
    private Integer feeAmount;     // 플랫폼 수수료 (10%)
    private Integer netAmount;     // 크리에이터 정산 실수령액
    private String payoutStatus;   // SETTLED
    private LocalDateTime settledAt;

    // 크리에이터 정산 내역 화면 조회용 조인 필드
    private String productTitle;
    private String buyerNickname;
    private LocalDateTime orderedAt;
}