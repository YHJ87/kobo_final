package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 관리자 회원 목록 한 줄 (비밀번호 등 민감 값은 조회하지 않음)
@Data
public class AdminMemberDTO {
    private Long memberId;
    private String email;
    private String nickname;
    private String role;             // ROLE_USER | ROLE_CREATOR | ROLE_ADMIN
    private Integer pointBalance;
    private Integer creatorBalance;
    private LocalDateTime createdAt;
    private String status;           // ACTIVE | SUSPENDED | WITHDRAWN
    private String suspendedReason;  // 정지 사유
}
