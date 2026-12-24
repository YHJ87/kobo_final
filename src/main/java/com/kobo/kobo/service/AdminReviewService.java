package com.kobo.kobo.service;

import com.kobo.kobo.dto.AdminPageDTO;
import com.kobo.kobo.dto.AdminReviewDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.AdminInsightMapper;
import com.kobo.kobo.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/*
 리뷰 관리. 악성 리뷰는 삭제하지 않고 '숨김' 처리해요(작품 상세·평균 별점에서 빠지고, 복원할 수 있음)
 - 숨길 때는 사유가 필수이고, 작성자에게 알림이 감. 숨김·복원 모두 작업 기록이 남음
 - 작성자가 숨겨진 리뷰를 고쳐 써도 숨김은 유지돼요(관리자가 다시 확인할 수 있게)
 */

@Service
@RequiredArgsConstructor
public class AdminReviewService {

    private static final Set<String> STATUSES = Set.of("ALL", "VISIBLE", "HIDDEN");
    static final int PAGE_SIZE = 15;
    static final int MAX_REASON = 200;

    private final AdminInsightMapper insightMapper;
    private final AuditService auditService;
    private final NotificationMapper notificationMapper;

    @Transactional(readOnly = true)
    public AdminPageDTO<AdminReviewDTO> search(String q, String status, String ratingParam, String pageParam) {
        String st = status != null && STATUSES.contains(status) ? status : "ALL";
        int rating = parseRating(ratingParam);
        String keyword = q == null ? "" : q.trim().replaceAll("\\s+", " ");
        if (keyword.length() > 50) keyword = keyword.substring(0, 50).trim();
        String pattern = keyword.isEmpty() ? null
                : "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";

        int total = insightMapper.countReviews(st, rating, pattern);
        int totalPages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.min(Math.max(parse(pageParam), 1), totalPages);

        AdminPageDTO<AdminReviewDTO> r = new AdminPageDTO<>();
        r.setItems(total == 0 ? java.util.List.of() : insightMapper.searchReviews(st, rating, pattern, PAGE_SIZE, (page - 1) * PAGE_SIZE));
        r.setTotalCount(total);
        r.setPage(page);
        r.setSize(PAGE_SIZE);
        r.setTotalPages(totalPages);
        r.setQ(keyword);
        r.setFilter(st);
        r.setFilter2(rating == 0 ? "0" : String.valueOf(rating));
        return r;
    }

    @Transactional
    public void hide(Long adminId, Long reviewId, String reason) {
        String why = reason == null ? "" : reason.trim().replaceAll("\\s+", " ");
        if (why.isEmpty()) {
            throw new AdminOpException("arv.err.reason");
        }
        if (why.length() > MAX_REASON) {
            throw new AdminOpException("arv.err.reasonLong");
        }
        AdminReviewDTO review = insightMapper.findReview(reviewId);
        if (review == null) {
            throw new AdminOpException("arv.err.notFound");
        }
        if (insightMapper.hideReview(reviewId, why) == 0) {
            throw new AdminOpException("arv.err.alreadyHidden");
        }
        auditService.log(adminId, "REVIEW_HIDE", "REVIEW", reviewId, "리뷰 숨김 / 작성자: " + review.getMemberNickname() + " / 사유: " + why);
        notificationMapper.insertNotice(review.getMemberId(), "REVIEW_HIDDEN", review.getProductId(), null);
    }

    @Transactional
    public void restore(Long adminId, Long reviewId) {
        AdminReviewDTO review = insightMapper.findReview(reviewId);
        if (review == null) {
            throw new AdminOpException("arv.err.notFound");
        }
        if (insightMapper.restoreReview(reviewId) == 1) {
            auditService.log(adminId, "REVIEW_RESTORE", "REVIEW", reviewId, "리뷰 복원 / 작성자: " + review.getMemberNickname());
        }
    }

    private static int parseRating(String p) {
        if (p == null) return 0;
        int v = parse(p);
        return v >= 1 && v <= 5 ? v : 0;
    }

    private static int parse(String p) {
        try {
            return Integer.parseInt(p == null ? "1" : p.trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
