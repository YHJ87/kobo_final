package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.ReviewDTO;
import com.kobo.kobo.dto.ReviewSummaryDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

// 구매자 리뷰
@Mapper
public interface ReviewMapper {
    // 작성/수정 (작품당 회원 1개: 이미 있으면 별점·내용을 덮어씀)
    void upsertReview(ReviewDTO review);
    List<ReviewDTO> findByProduct(@Param("productId") Long productId, @Param("limit") int limit);
    ReviewDTO findByProductAndMember(@Param("productId") Long productId, @Param("memberId") Long memberId);
    ReviewSummaryDTO summarize(@Param("productId") Long productId);
    int deleteReview(@Param("reviewId") Long reviewId, @Param("memberId") Long memberId);
}
