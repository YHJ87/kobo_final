package com.kobo.kobo.controller;

import com.kobo.kobo.config.NoticeInterceptor;
import com.kobo.kobo.dto.NoticeDTO;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/*
 공지사항 (누구나 볼 수 있음. 단, 공지마다 '대상'이 있어서 볼 수 있는 공지가 다름)
 SecurityConfig 에서 /notices/** 를 permitAll 로 열어 둠
 */

@Controller
@RequestMapping("/notices")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public String list(@RequestParam(defaultValue = "1") String page, Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long memberId = auth != null && auth.getPrincipal() instanceof CustomUserDetails u ? u.getMemberId() : null;
        model.addAttribute("result", noticeService.listPublic(NoticeInterceptor.roleOf(auth), memberId, page));
        return "notice/list";
    }

    //모두 읽음 (중요 공지는 제외). 로그인한 회원만
    @PostMapping("/read-all")
    public String readAll(@RequestParam(defaultValue = "1") String page, RedirectAttributes ra) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails u) {
            noticeService.markAllRead(u.getMemberId());
            ra.addFlashAttribute("msgKey", "ntc.msgReadAll");
        }
        return "redirect:/notices";
    }

    @GetMapping("/{noticeId}")
    public String detail(@PathVariable Long noticeId, Model model) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        NoticeDTO notice = noticeService.getPublic(noticeId, NoticeInterceptor.roleOf(auth));
        if (notice == null) {   // 없거나 숨김 또는 볼 수 없는 대상
            return "redirect:/notices";
        }
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails u && notice.isPublished()) {
            noticeService.markRead(u.getMemberId(), noticeId);   // 열어 보면 이 공지는 읽음
        }
        model.addAttribute("notice", notice);
        return "notice/detail";
    }
}
