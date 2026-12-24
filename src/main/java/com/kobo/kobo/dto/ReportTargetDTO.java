package com.kobo.kobo.dto;

import lombok.Data;

// 신고 대상 작품의 최소 정보 (판매자·상태 확인용)
@Data
public class ReportTargetDTO {
    private Long productId;
    private Long sellerId;
    private String status;
}
