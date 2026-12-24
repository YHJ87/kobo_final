package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 관리자 회원 상세: 기본 정보 + 활동 요약 (비밀번호 등 민감 값은 조회하지 않음)
@Data
public class AdminMemberDetailDTO {
    private Long memberId;
    private String email;
    private String nickname;
    private String role;
    private String status;              // ACTIVE | SUSPENDED | WITHDRAWN
    private String suspendedReason;
    private LocalDateTime withdrawnAt;
    private LocalDateTime createdAt;
    private Integer pointBalance;
    private Integer creatorBalance;
    // 구매자로서
    private int orderCount;             // 결제 완료 주문
    private long orderAmount;           // 그 합계
    private int canceledOrderCount;     // 취소·환불된 주문
    // 판매자로서
    private int productCount;
    private int salesCount;
    private long salesAmount;
    private int followerCount;
    private int reportedCount;          // 내 작품에 들어온 신고 수
    // 기타
    private int inquiryCount;
    private int reviewCount;
}
