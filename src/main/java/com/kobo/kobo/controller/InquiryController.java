package com.kobo.kobo.controller;

import com.kobo.kobo.dto.InquiryDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.InquiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/*
 1:1 문의 (회원). 로그인한 사람만 쓸 수 있고(SecurityConfig 의 anyRequest().authenticated()),
 내 문의만 볼 수 있음. 관리자 답변은 /admin/inquiries 에서 함
 */

@Controller
@RequestMapping("/inquiries")
@RequiredArgsConstructor
public class InquiryController {

    private final InquiryService inquiryService;

    @GetMapping
    public String list(@AuthenticationPrincipal CustomUserDetails user, Model model) {
        model.addAttribute("inquiries", inquiryService.listMine(user.getMemberId()));
        return "inquiry/list";
    }

    @GetMapping("/new")
    public String form() {
        return "inquiry/form";
    }

    @PostMapping
    public String create(@AuthenticationPrincipal CustomUserDetails user,
                         @RequestParam(name = "category", defaultValue = "") String category,
                         @RequestParam(name = "title", defaultValue = "") String title,
                         @RequestParam(name = "content", defaultValue = "") String content,
                         RedirectAttributes ra) {
        try {
            inquiryService.create(user.getMemberId(), category, title, content);
        } catch (AdminOpException e) {
            // 실패하면 쓴 내용을 그대로 돌려줘서 다시 쓰지 않아도 됨
            ra.addFlashAttribute("errorKey", e.getMessageKey());
            ra.addFlashAttribute("form_category", category);
            ra.addFlashAttribute("form_title", title);
            ra.addFlashAttribute("form_content", content);
            return "redirect:/inquiries/new";
        }
        ra.addFlashAttribute("msgKey", "inq.msg.sent");
        return "redirect:/inquiries";
    }

    @GetMapping("/{inquiryId}")
    public String detail(@AuthenticationPrincipal CustomUserDetails user, @PathVariable Long inquiryId, Model model) {
        InquiryDTO inquiry = inquiryService.getMine(inquiryId, user.getMemberId());
        if (inquiry == null) {   // 없거나 남의 문의
            return "redirect:/inquiries";
        }
        model.addAttribute("inquiry", inquiry);
        return "inquiry/detail";
    }
}
