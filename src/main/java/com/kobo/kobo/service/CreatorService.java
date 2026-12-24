package com.kobo.kobo.service;

import com.kobo.kobo.dto.CreatorApplicationDTO;
import com.kobo.kobo.mapper.CreatorMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CreatorService {

    private final CreatorMapper creatorMapper;

    // 1. 사용자: 크리에이터 전환 신청 (PENDING 상태로 접수)
    @Transactional
    public void applyCreator(CreatorApplicationDTO dto) {
        CreatorApplicationDTO latest = creatorMapper.findLatestByMemberId(dto.getMemberId());
        if (latest != null && ("APPROVED".equals(latest.getStatus()) || "PENDING".equals(latest.getStatus()))) {
            throw new IllegalStateException("이미 크리에이터 전환이 완료되었거나 심사가 진행 중입니다.");
        }

        dto.setStatus("PENDING");
        creatorMapper.insertApplication(dto);
    }

    public CreatorApplicationDTO getLatestApplication(Long memberId) {
        return creatorMapper.findLatestByMemberId(memberId);
    }

    // 2. 관리자: 전체 신청 목록 조회
    public List<CreatorApplicationDTO> getAllApplications() {
        return creatorMapper.findAllApplications();
    }

    // 3. 관리자: 승인 처리 (status -> APPROVED, member.role -> ROLE_CREATOR)
    @Transactional
    public void approveApplication(Long appId, Long memberId) {
        creatorMapper.updateApplicationStatus(appId, "APPROVED");
        creatorMapper.updateMemberRole(memberId, "ROLE_CREATOR");
    }

    // 4. 관리자: 반려 처리 (status -> REJECTED)
    @Transactional
    public void rejectApplication(Long appId) {
        creatorMapper.updateApplicationStatus(appId, "REJECTED");
    }
}