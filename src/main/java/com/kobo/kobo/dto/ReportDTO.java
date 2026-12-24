package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 작품 신고 한 건 (관리자 목록용 조인 필드 포함)
@Data
public class ReportDTO {
    private Long reportId;
    private Long productId;
    private String productTitle;
    private String productTitleJa;
    private String productStatus;
    private Long sellerId;
    private String sellerNickname;
    private Long reporterId;
    private String reporterNickname;
    private String reason;           // COPYRIGHT | INAPPROPRIATE | SPAM | OTHER
    private String detail;
    private String status;           // PENDING | ACTION_TAKEN | DISMISSED
    private int reportCount;         // 같은 작품에 접수된 처리 대기 신고 수 (많을수록 우선 확인)
    private LocalDateTime createdAt;
    private LocalDateTime handledAt;
}
