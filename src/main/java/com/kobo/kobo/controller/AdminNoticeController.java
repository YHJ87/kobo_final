package com.kobo.kobo.controller;

import com.kobo.kobo.dto.NoticeDTO;
import com.kobo.kobo.dto.NoticeForm;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 관리자 공지 관리 (/admin/** 는 ADMIN 만 들어옴)
@Controller
@RequestMapping("/admin/notices")
@RequiredArgsConstructor
public class AdminNoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public String list(@RequestParam(name = "q", required = false) String q,
                       @RequestParam(name = "audience", defaultValue = "ANY") String audience,
                       @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", noticeService.searchAdmin(q, audience, page));
        model.addAttribute("active", "notices");
        return "admin/notices";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new NoticeForm());
        model.addAttribute("noticeId", null);
        model.addAttribute("active", "notices");
        return "admin/notice_form";
    }

    @GetMapping("/{noticeId}/edit")
    public String editForm(@PathVariable Long noticeId, Model model, RedirectAttributes ra) {
        NoticeDTO n = noticeService.getForEdit(noticeId);
        if (n == null) {
            ra.addFlashAttribute("errorKey", "ntc.err.notFound");
            return "redirect:/admin/notices";
        }
        NoticeForm f = new NoticeForm();
        f.setAudience(n.getAudience());
        f.setTitleKo(n.getTitleKo());
        f.setTitleJa(n.getTitleJa());
        f.setContentKo(n.getContentKo());
        f.setContentJa(n.getContentJa());
        f.setPinned(n.isPinned());
        f.setPublished(n.isPublished());
        f.setShowBanner(n.isShowBanner());
        f.setBannerLevel(n.getBannerLevel());
        f.setBannerStart(n.getBannerStart());
        f.setBannerEnd(n.getBannerEnd());
        model.addAttribute("form", f);
        model.addAttribute("noticeId", noticeId);
        model.addAttribute("active", "notices");
        return "admin/notice_form";
    }

    @PostMapping
    public String create(@AuthenticationPrincipal CustomUserDetails admin, @ModelAttribute("form") NoticeForm form,
                         Model model, RedirectAttributes ra) {
        try {
            noticeService.create(admin.getMemberId(), form);
        } catch (AdminOpException e) {
            // 실패하면 쓴 내용을 그대로 두고 폼을 다시 보여줌
            model.addAttribute("errorKey", e.getMessageKey());
            model.addAttribute("noticeId", null);
            model.addAttribute("active", "notices");
            return "admin/notice_form";
        }
        ra.addFlashAttribute("msgKey", "ntc.msgSaved");
        return "redirect:/admin/notices";
    }

    @PostMapping("/{noticeId}")
    public String update(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long noticeId,
                         @ModelAttribute("form") NoticeForm form, Model model, RedirectAttributes ra) {
        try {
            noticeService.update(admin.getMemberId(), noticeId, form);
        } catch (AdminOpException e) {
            model.addAttribute("errorKey", e.getMessageKey());
            model.addAttribute("noticeId", noticeId);
            model.addAttribute("active", "notices");
            return "admin/notice_form";
        }
        ra.addFlashAttribute("msgKey", "ntc.msgSaved");
        return "redirect:/admin/notices";
    }

    @PostMapping("/{noticeId}/delete")
    public String delete(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long noticeId, RedirectAttributes ra) {
        noticeService.delete(admin.getMemberId(), noticeId);
        ra.addFlashAttribute("msgKey", "ntc.msgDeleted");
        return "redirect:/admin/notices";
    }

    @PostMapping("/{noticeId}/publish")
    public String publish(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long noticeId,
                          @RequestParam(name = "published", defaultValue = "true") boolean published, RedirectAttributes ra) {
        noticeService.setPublished(admin.getMemberId(), noticeId, published);
        ra.addFlashAttribute("msgKey", published ? "ntc.msgPublished" : "ntc.msgHidden");
        return "redirect:/admin/notices";
    }
}
