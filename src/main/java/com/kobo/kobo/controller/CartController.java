package com.kobo.kobo.controller;

import com.kobo.kobo.dto.CartItemDTO;
import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.mapper.MemberMapper;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final MemberMapper memberMapper;

    // 장바구니 목록 페이지
    @GetMapping
    public String cartList(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        List<CartItemDTO> items = cartService.getCartItems(member.getMemberId());

        int totalAmount = items.stream()
                .mapToInt(CartItemDTO::getPrice)
                .sum();

        model.addAttribute("items", items);
        model.addAttribute("totalAmount", totalAmount);
        return "cart/list";
    }

    // 장바구니 담기
    @PostMapping("/add")
    public String addCart(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam("productId") Long productId,
            RedirectAttributes ra) {

        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        try {
            cartService.addToCart(member.getMemberId(), productId);
            ra.addFlashAttribute("msg", "장바구니에 작품을 담았습니다.");
            return "redirect:/cart";
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/products/" + productId;
        }
    }

    // 장바구니 항목 삭제
    @PostMapping("/delete")
    public String deleteCart(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam("cartId") Long cartId,
            RedirectAttributes ra) {

        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        cartService.removeCartItem(cartId, member.getMemberId());
        ra.addFlashAttribute("msg", "장바구니에서 삭제되었습니다.");
        return "redirect:/cart";
    }
}