package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 관리자 정산 내역 한 줄 (구매확정 시 생성되는 settlement)
@Data
public class AdminSettlementDTO {
    private Long settlementId;
    private Long sellerId;
    private String sellerNickname;
    private String productTitle;
    private String productTitleJa;
    private Integer grossAmount;     // 판매 원금
    private Integer feeAmount;       // 플랫폼 수수료
    private Integer netAmount;       // 크리에이터 실수령액
    private LocalDateTime settledAt;
    private LocalDateTime reversedAt;   // 환불로 되돌려진 시각 (없으면 정상 정산)
}
