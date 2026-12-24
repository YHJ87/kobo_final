package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class MemberDTO {
    private Long memberId;
    private String email;
    private String password;
    private String nickname;
    private String role;
    private Integer pointBalance;
    private Integer creatorBalance;
    private LocalDateTime createdAt;
    // 계정 상태: ACTIVE | SUSPENDED(관리자 정지) | WITHDRAWN(탈퇴)
    private String status;
    private String suspendedReason;

    // 프로필 3종 (sql/profile_columns.sql 로 추가한 컬럼)
    private String bio;            // 소개글 (없으면 null)
    private String profileImage;   // 프로필 사진 파일명 (없으면 null → 기본 아바타)
    private String coverColor;     // 헤더 색 (strawberry | butter | mint | lilac)
}
