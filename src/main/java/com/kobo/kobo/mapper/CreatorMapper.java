package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.CreatorApplicationDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CreatorMapper {
    // 크리에이터 전환 신청 등록
    void insertApplication(CreatorApplicationDTO application);

    // 회원의 최신 신청 내역 조회 (마이페이지 상태 표시용)
    CreatorApplicationDTO findLatestByMemberId(Long memberId);

    // 회원 권한 변경 (ROLE_USER -> ROLE_CREATOR)
    void updateMemberRole(@Param("memberId") Long memberId,
                          @Param("role") String role);

    List<CreatorApplicationDTO> findAllApplications();
    void updateApplicationStatus(@Param("appId") Long appId,
                                 @Param("status") String status);

}