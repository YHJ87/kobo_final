package com.kobo.kobo.controller;

import com.kobo.kobo.dto.AdminMemberViewDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.AdminInsightService;
import com.kobo.kobo.service.AdminReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/*
 관리자 회원 상세 · 리뷰 관리 (/admin/** 는 ADMIN 만 들어옴)
 GET  /admin/members/{id}          회원 상세 (요약·최근 주문·작품·문의·리뷰·작업 기록)
 GET  /admin/reviews               리뷰 목록 (검색 · 숨김 여부 · 별점)
 POST /admin/reviews/{id}/hide     숨김 (사유 필수, 작성자에게 알림)
 POST /admin/reviews/{id}/restore  복원
 */

@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminInsightController {

    private final AdminInsightService insightService;
    private final AdminReviewService reviewService;

    @GetMapping("/members/{memberId}")
    public String memberDetail(@PathVariable Long memberId, Model model, RedirectAttributes ra) {
        AdminMemberViewDTO view = insightService.memberView(memberId);
        if (view == null) {
            ra.addFlashAttribute("errorKey", "md.err.notFound");
            return "redirect:/admin/members";
        }
        model.addAttribute("view", view);
        model.addAttribute("m", view.getDetail());
        model.addAttribute("active", "members");
        return "admin/member_detail";
    }

    @GetMapping("/reviews")
    public String reviews(@RequestParam(name = "q", required = false) String q,
                          @RequestParam(name = "status", defaultValue = "ALL") String status,
                          @RequestParam(name = "rating", required = false) String rating,
                          @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", reviewService.search(q, status, rating, page));
        model.addAttribute("active", "reviews");
        return "admin/reviews";
    }

    @PostMapping("/reviews/{reviewId}/hide")
    public String hide(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long reviewId,
                       @RequestParam(name = "reason", defaultValue = "") String reason,
                       @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        try {
            reviewService.hide(admin.getMemberId(), reviewId, reason);
            ra.addFlashAttribute("msgKey", "arv.msgHidden");
        } catch (AdminOpException e) {
            ra.addFlashAttribute("errorKey", e.getMessageKey());
        }
        return "redirect:/admin/reviews" + safeQuery(back);
    }

    @PostMapping("/reviews/{reviewId}/restore")
    public String restore(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long reviewId,
                          @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        try {
            reviewService.restore(admin.getMemberId(), reviewId);
            ra.addFlashAttribute("msgKey", "arv.msgRestored");
        } catch (AdminOpException e) {
            ra.addFlashAttribute("errorKey", e.getMessageKey());
        }
        return "redirect:/admin/reviews" + safeQuery(back);
    }

    //'돌아갈 곳'은 '?'로 시작하는 짧은 쿼리스트링일 때만 씀 (엉뚱한 주소로 보내는 것 방지)
    private String safeQuery(String back) {
        return back != null && back.length() <= 200 && back.matches("\\?[A-Za-z0-9=&%._~!*'()+-]*") ? back : "";
    }
}
