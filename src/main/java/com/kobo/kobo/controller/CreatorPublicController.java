package com.kobo.kobo.controller;

import com.kobo.kobo.dto.CreatorProfileDTO;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.CreatorProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/*
 크리에이터 공개 프로필(/creators/{id}) 과 팔로우
 - 프로필 보기(GET)는 로그인 없이 가능 (SecurityConfig 에서 GET 만 열어 둠). 팔로우/해제(POST)는 로그인 필요
 - 크리에이터가 아닌 회원 번호로 들어오면 404 페이지가 나옴
 */

@Controller
@RequestMapping("/creators")
@RequiredArgsConstructor
public class CreatorPublicController {

    private final CreatorProfileService creatorProfileService;

    @GetMapping("/{creatorId}")
    public String profile(@PathVariable Long creatorId,
                          @AuthenticationPrincipal CustomUserDetails user,
                          Model model) {
        CreatorProfileDTO profile = creatorProfileService.getProfile(creatorId);
        if (profile == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        var products = creatorProfileService.getProducts(creatorId);
        profile.setProductCount(products.size());

        Long me = user == null ? null : user.getMemberId();
        model.addAttribute("profile", profile);
        model.addAttribute("products", products);
        model.addAttribute("isMe", me != null && me.equals(creatorId));
        model.addAttribute("following", creatorProfileService.isFollowing(me, creatorId));
        return "creator/public_profile";
    }

    @PostMapping("/{creatorId}/follow")
    public String follow(@PathVariable Long creatorId,
                         @AuthenticationPrincipal CustomUserDetails user,
                         RedirectAttributes ra) {
        try {
            creatorProfileService.follow(user.getMemberId(), creatorId);
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorKey", e.getMessage());
        }
        return "redirect:/creators/" + creatorId;
    }

    @PostMapping("/{creatorId}/unfollow")
    public String unfollow(@PathVariable Long creatorId,
                           @AuthenticationPrincipal CustomUserDetails user) {
        creatorProfileService.unfollow(user.getMemberId(), creatorId);
        return "redirect:/creators/" + creatorId;
    }
}
