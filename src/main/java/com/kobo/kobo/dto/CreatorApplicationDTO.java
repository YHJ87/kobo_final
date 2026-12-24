package com.kobo.kobo.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CreatorApplicationDTO {
    private Long appId;
    private Long memberId;

    @NotBlank(message = "정산받을 은행을 선택해 주세요.")
    private String bankName;

    @NotBlank(message = "계좌번호를 입력해 주세요.")
    private String accountNumber;

    private String portfolioUrl;
    private String status; // PENDING, APPROVED, REJECTED
    private LocalDateTime appliedAt;

    // 조인 조회용 필드 (관리자 목록 표시)
    private String nickname;
    private String email;
}