package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 정산 지급 요청 한 건 (크리에이터 화면 · 관리자 화면 공용)
@Data
public class PayoutDTO {
    private Long payoutId;
    private Long sellerId;
    private String sellerNickname;   // 관리자 화면용 조인
    private String sellerEmail;
    private Integer amount;
    private String accountMemo;
    private String status;           // REQUESTED | PAID | REJECTED
    private String rejectReason;
    private LocalDateTime requestedAt;
    private LocalDateTime processedAt;
}
