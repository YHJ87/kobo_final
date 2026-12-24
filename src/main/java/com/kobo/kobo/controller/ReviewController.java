package com.kobo.kobo.controller;

import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

//리뷰 작성·삭제. 주소를 /products/** 가 아닌 /reviews/** 로 둔 이유:
 // /products/** 는 로그인 없이 볼 수 있는 공개 주소라서, 로그인이 필요한 동작은 별도 주소에 둠

@Controller
@RequestMapping("/reviews")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    public String write(@RequestParam("productId") Long productId,
                        @RequestParam(value = "rating", required = false) Integer rating,
                        @RequestParam(value = "content", required = false) String content,
                        @AuthenticationPrincipal CustomUserDetails user,
                        RedirectAttributes ra) {
        try {
            reviewService.submit(user.getMemberId(), productId, rating, content);
            ra.addFlashAttribute("reviewMsgKey", "rv.saved");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("reviewErrKey", e.getMessage());
        }
        return "redirect:/products/" + productId + "#reviews";
    }

    @PostMapping("/{reviewId}/delete")
    public String delete(@PathVariable Long reviewId,
                         @RequestParam("productId") Long productId,
                         @AuthenticationPrincipal CustomUserDetails user,
                         RedirectAttributes ra) {
        reviewService.delete(user.getMemberId(), reviewId);
        ra.addFlashAttribute("reviewMsgKey", "rv.deleted");
        return "redirect:/products/" + productId + "#reviews";
    }
}
