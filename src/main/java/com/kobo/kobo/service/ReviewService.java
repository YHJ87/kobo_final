package com.kobo.kobo.service;

import com.kobo.kobo.dto.ReviewDTO;
import com.kobo.kobo.dto.ReviewSummaryDTO;
import com.kobo.kobo.mapper.OrderMapper;
import com.kobo.kobo.mapper.ReviewMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/*
 구매자 리뷰
 - 그 작품을 실제로 구매(결제 완료·구매확정)한 회원만 쓸 수 있음. 환불·취소한 주문은 자격이 없음
 - 작품당 회원 1개. 다시 쓰면 수정이 됨. 별점 1~5, 내용은 선택(500자 이내)
 - 오류는 '문구 키'(rv.err.*)로 던짐
 */

@Service
@RequiredArgsConstructor
public class ReviewService {

    private static final int MAX_CONTENT = 500;
    private static final int LIST_LIMIT = 30;   // 상세 화면에 보여줄 최근 리뷰 수

    private final ReviewMapper reviewMapper;
    private final OrderMapper orderMapper;

    @Transactional(readOnly = true)
    public List<ReviewDTO> getReviews(Long productId) {
        return reviewMapper.findByProduct(productId, LIST_LIMIT);
    }

    @Transactional(readOnly = true)
    public ReviewSummaryDTO getSummary(Long productId) {
        return reviewMapper.summarize(productId);
    }

    @Transactional(readOnly = true)
    public ReviewDTO getMyReview(Long productId, Long memberId) {
        return reviewMapper.findByProductAndMember(productId, memberId);
    }

    @Transactional
    public void submit(Long memberId, Long productId, Integer rating, String content) {
        if (rating == null || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("rv.err.rating");
        }
        String text = content == null ? "" : content.replace("\r\n", "\n").trim();
        if (text.length() > MAX_CONTENT) {
            throw new IllegalArgumentException("rv.err.content");
        }
        if (orderMapper.countPurchasedByMember(memberId, productId) == 0) {
            throw new IllegalArgumentException("rv.err.notBuyer");
        }
        ReviewDTO review = new ReviewDTO();
        review.setMemberId(memberId);
        review.setProductId(productId);
        review.setRating(rating);
        review.setContent(text.isEmpty() ? null : text);
        reviewMapper.upsertReview(review);
    }

    @Transactional
    public void delete(Long memberId, Long reviewId) {
        reviewMapper.deleteReview(reviewId, memberId);
    }
}
