package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 관리자: 대시보드 추이·TOP / 회원 상세 / 리뷰 관리 (조회 위주)
@Mapper
public interface AdminInsightMapper {

    // ---- 대시보드 ----
    List<DailySalesDTO> dailySales(@Param("days") int days);
    List<DailySalesDTO> dailySignups(@Param("days") int days);
    List<AdminTopDTO> topProducts(@Param("days") int days, @Param("limit") int limit);
    List<AdminTopDTO> topCreators(@Param("days") int days, @Param("limit") int limit);

    // ---- 회원 상세 ----
    AdminMemberDetailDTO selectMemberDetail(@Param("memberId") Long memberId);
    List<AdminOrderDTO> memberOrders(@Param("memberId") Long memberId, @Param("limit") int limit);
    List<AdminProductDTO> memberProducts(@Param("memberId") Long memberId, @Param("limit") int limit);
    List<InquiryDTO> memberInquiries(@Param("memberId") Long memberId, @Param("limit") int limit);
    List<AdminReviewDTO> memberReviews(@Param("memberId") Long memberId, @Param("limit") int limit);
    List<AuditLogDTO> memberAudit(@Param("memberId") Long memberId, @Param("limit") int limit);

    // ---- 리뷰 관리 (status: ALL | VISIBLE | HIDDEN, rating: 0=전체 또는 1~5) ----
    List<AdminReviewDTO> searchReviews(@Param("status") String status, @Param("rating") int rating, @Param("pattern") String pattern,
                                       @Param("limit") int limit, @Param("offset") int offset);
    int countReviews(@Param("status") String status, @Param("rating") int rating, @Param("pattern") String pattern);
    AdminReviewDTO findReview(@Param("reviewId") Long reviewId);
    int hideReview(@Param("reviewId") Long reviewId, @Param("reason") String reason);      // 이미 숨김이면 0
    int restoreReview(@Param("reviewId") Long reviewId);                                   // 숨김이 아니면 0
}
