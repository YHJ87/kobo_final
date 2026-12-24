package com.kobo.kobo.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 크리에이터 신청 승인/반려 + 작업 기록
 실제 처리는 CreatorService 에 맡기고, 같은 트랜잭션 안에서 '누가 처리했는지'만 기록
 */

@Service
@RequiredArgsConstructor
public class AdminCreatorService {

    private final CreatorService creatorService;
    private final AuditService auditService;

    @Transactional
    public void approve(Long adminId, Long appId, Long memberId) {
        creatorService.approveApplication(appId, memberId);
        auditService.log(adminId, "CREATOR_APPROVE", "CREATOR_APPLICATION", appId, "회원 #" + memberId + " 크리에이터 승인");
    }

    @Transactional
    public void reject(Long adminId, Long appId) {
        creatorService.rejectApplication(appId);
        auditService.log(adminId, "CREATOR_REJECT", "CREATOR_APPLICATION", appId, "신청 반려");
    }
}
