package com.kobo.kobo.controller;

import com.kobo.kobo.service.PasswordResetService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 비밀번호 찾기 (/auth/** 는 로그인 없이 열려 있음)
 *  GET  /auth/forgot  이메일 입력 화면
 *  POST /auth/forgot  재설정 링크 메일 발송 (결과는 항상 같은 안내)
 *  GET  /auth/reset?token=...  새 비밀번호 입력 화면 (링크가 유효할 때만)
 *  POST /auth/reset   비밀번호 변경
 */
@Controller
@RequestMapping("/auth")
@RequiredArgsConstructor
public class PasswordResetController {

    private final PasswordResetService passwordResetService;

    @GetMapping("/forgot")
    public String forgotForm() {
        return "auth/forgot";
    }

    @PostMapping("/forgot")
    public String forgotSubmit(@RequestParam("email") String email, Model model) {
        passwordResetService.requestReset(email);
        model.addAttribute("sent", true);   // 가입 여부와 상관없이 같은 안내
        return "auth/forgot";
    }

    @GetMapping("/reset")
    public String resetForm(@RequestParam(value = "token", required = false) String token, Model model) {
        boolean valid = passwordResetService.isTokenValid(token);
        model.addAttribute("tokenValid", valid);
        model.addAttribute("token", valid ? token : "");
        return "auth/reset";
    }

    @PostMapping("/reset")
    public String resetSubmit(@RequestParam("token") String token,
                              @RequestParam("password") String password,
                              @RequestParam("passwordConfirm") String passwordConfirm,
                              Model model, RedirectAttributes ra) {
        try {
            passwordResetService.resetPassword(token, password, passwordConfirm);
            ra.addFlashAttribute("resetDone", true);
            return "redirect:/auth/login";
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorKey", e.getMessage());
            boolean valid = passwordResetService.isTokenValid(token);
            model.addAttribute("tokenValid", valid);
            model.addAttribute("token", valid ? token : "");
            return "auth/reset";
        }
    }
}
