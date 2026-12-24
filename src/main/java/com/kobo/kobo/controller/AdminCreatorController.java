package com.kobo.kobo.controller;

import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.AdminCreatorService;
import com.kobo.kobo.service.CreatorService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/creators")
@RequiredArgsConstructor
public class AdminCreatorController {

    private final CreatorService creatorService;
    private final AdminCreatorService adminCreatorService;   // 승인/반려 + 작업 기록

    @GetMapping
    public String list(Model model) {
        model.addAttribute("applications", creatorService.getAllApplications());
        model.addAttribute("active", "creators");
        return "admin/creators";
    }

    @PostMapping("/{appId}/approve")
    public String approve(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long appId,
                          @RequestParam Long memberId, RedirectAttributes ra) {
        adminCreatorService.approve(admin.getMemberId(), appId, memberId);
        ra.addFlashAttribute("msgKey", "admin.msgApproved");   // 문구 키로 넘겨서 한/일 모두 번역됨
        return "redirect:/admin/creators";
    }

    @PostMapping("/{appId}/reject")
    public String reject(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long appId, RedirectAttributes ra) {
        adminCreatorService.reject(admin.getMemberId(), appId);
        ra.addFlashAttribute("msgKey", "admin.msgRejected");
        return "redirect:/admin/creators";
    }
}