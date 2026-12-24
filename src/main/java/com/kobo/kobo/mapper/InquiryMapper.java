package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.InquiryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 1:1 문의
@Mapper
public interface InquiryMapper {

    void insert(@Param("memberId") Long memberId, @Param("category") String category,
                @Param("title") String title, @Param("content") String content);

    // 답변 대기 중인 내 문의 수 (도배 방지용)
    int countOpenByMember(@Param("memberId") Long memberId);

    List<InquiryDTO> findByMember(@Param("memberId") Long memberId);

    // 내 문의만 조회 (남의 문의는 null)
    InquiryDTO findOwned(@Param("inquiryId") Long inquiryId, @Param("memberId") Long memberId);

    // 답변 달기: 아직 OPEN 인 문의만 바뀌어요(이미 답변했으면 0행 → 중복 답변·중복 알림 방지)
    int answer(@Param("inquiryId") Long inquiryId, @Param("adminId") Long adminId, @Param("answer") String answer);

    // 답변 알림을 보낼 문의자 조회용
    Long findMemberId(@Param("inquiryId") Long inquiryId);

    // 관리자 목록: status = ALL | OPEN | ANSWERED, pattern = '%검색어%' 또는 null (제목·닉네임·이메일)
    List<InquiryDTO> search(@Param("status") String status, @Param("pattern") String pattern,
                            @Param("limit") int limit, @Param("offset") int offset);
    int count(@Param("status") String status, @Param("pattern") String pattern);
}
