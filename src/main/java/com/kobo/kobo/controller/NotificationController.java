package com.kobo.kobo.controller;

import com.kobo.kobo.dto.NotificationDTO;
import com.kobo.kobo.mapper.NotificationMapper;
import com.kobo.kobo.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/*
 알림 목록 (/notifications). 로그인 필요
 - 신작 알림(NEW_PRODUCT): 내가 팔로우한 크리에이터가 작품을 올렸을 때
 - 판매 알림(SALE)       : 내 작품(크리에이터)이 팔렸을 때
 */

@Controller
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private static final int LIST_LIMIT = 50;

    private final NotificationMapper notificationMapper;

    @GetMapping
    public String list(@AuthenticationPrincipal CustomUserDetails user, Model model) {
        model.addAttribute("notifications", notificationMapper.findByMember(user.getMemberId(), LIST_LIMIT));
        return "notification/list";
    }

    // 알림을 누르면 '읽음'으로 바꾸고 해당 작품으로 이동
    @GetMapping("/{id}")
    public String open(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails user) {
        NotificationDTO n = notificationMapper.findOne(id, user.getMemberId());
        if (n == null) {
            return "redirect:/notifications";
        }
        notificationMapper.markRead(id, user.getMemberId());
        // 알림 종류별 이동 위치: 작품이 있으면 작품, 지급 알림은 정산 화면, 환불·그 외는 알림 목록
        switch (n.getType()) {
            case "PAYOUT_PAID":
            case "PAYOUT_REJECTED":
            case "SALE_REFUNDED":
                return "redirect:/creator/settlements";
            case "ORDER_REFUNDED":
                return "redirect:/orders";
            case "INQUIRY_ANSWERED":
                return "redirect:/inquiries";
            default:
                return n.getProductId() == null ? "redirect:/notifications" : "redirect:/products/" + n.getProductId();
        }
    }

    @PostMapping("/read-all")
    public String readAll(@AuthenticationPrincipal CustomUserDetails user) {
        notificationMapper.markAllRead(user.getMemberId());
        return "redirect:/notifications";
    }
}
