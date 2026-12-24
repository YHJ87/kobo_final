package com.kobo.kobo.controller;

import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

 //작품 신고. 로그인이 필요한 동작이라 공개 주소(/products/**) 대신 /reports 에 둠
 // (SecurityConfig 의 anyRequest().authenticated() 가 적용됨)
@Controller
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @PostMapping
    public String report(@RequestParam("productId") Long productId,
                         @RequestParam(value = "reason", required = false) String reason,
                         @RequestParam(value = "detail", required = false) String detail,
                         @AuthenticationPrincipal CustomUserDetails user,
                         RedirectAttributes ra) {
        try {
            reportService.report(user.getMemberId(), productId, reason, detail);
            ra.addFlashAttribute("reportMsgKey", "report.sent");
        } catch (AdminOpException e) {
            ra.addFlashAttribute("reportErrKey", e.getMessageKey());
        }
        return "redirect:/products/" + productId + "#report";
    }
}
