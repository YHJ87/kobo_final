package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

//관리자 작업 기록 한 줄
@Data
public class AuditLogDTO {
    private Long logId;
    private Long adminId;
    private String adminNickname;
    private String action;        // 예: PRODUCT_BLOCK, ORDER_REFUND, PAYOUT_PAID
    private String targetType;    // PRODUCT | ORDER | PAYOUT | REPORT | CREATOR_APPLICATION
    private Long targetId;
    private String detail;
    private LocalDateTime createdAt;
    private String targetLabel;   // 대상의 이름(작품 제목·닉네임·주문번호 등). 지워진 대상이면 null

    // 화면 색상 톤: danger(되돌리기 어렵거나 제재) | ok(승인·지급·해제) | neutral
    public String getTone() {
        if (action == null) return "neutral";
        switch (action) {
            case "PRODUCT_BLOCK": case "ORDER_REFUND": case "PAYOUT_REJECTED":
            case "MEMBER_SUSPEND": case "CREATOR_REJECT": case "REPORT_ACTION": case "NOTICE_DELETE": case "REVIEW_HIDE":
                return "danger";
            case "PAYOUT_PAID": case "INQUIRY_ANSWER": case "NOTICE_CREATE": case "REVIEW_RESTORE": case "PRODUCT_UNBLOCK": case "MEMBER_UNSUSPEND": case "CREATOR_APPROVE":
                return "ok";
            default:
                return "neutral";
        }
    }

    // 내용을 ' / ' 기준으로 나눈 줄들 (화면에서 한 줄씩 보여줌)
    public java.util.List<String> getDetailLines() {
        if (detail == null || detail.isBlank()) return java.util.List.of();
        return java.util.Arrays.stream(detail.split(" / ")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
