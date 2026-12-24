package com.kobo.kobo.controller;

import com.kobo.kobo.dto.PointChargeDTO;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.ChargePolicy;
import com.kobo.kobo.service.OrderService;
import com.kobo.kobo.service.PointChargeService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.UUID;

/*
 포인트 충전 (/points/**). 로그인한 회원만 쓸 수 있음 (SecurityConfig 의 anyRequest().authenticated())
 GET  /points/charge                  충전 화면 (금액 선택 · 적립률 표 · 최근 충전 내역)
 GET  /points/charge/success          Toss(원화) 결제 완료 콜백 → 승인 + 포인트 지급
 POST /points/charge/stripe           Stripe(엔화) 결제 페이지로 이동
 GET  /points/charge/stripe/success   Stripe 결제 완료 콜백 → 검증 + 포인트 지급
 GET  /points/charge/fail             결제 취소/실패
 */

@Slf4j
@Controller
@RequestMapping("/points/charge")
@RequiredArgsConstructor
public class PointController {

    private final PointChargeService pointChargeService;
    private final OrderService orderService;

    @Value("${toss.payments.client-key}")
    private String tossClientKey;

    @GetMapping
    public String chargePage(@AuthenticationPrincipal CustomUserDetails user, Model model) {
        Long memberId = user.getMemberId();
        model.addAttribute("balance", orderService.getMemberPoint(memberId));
        model.addAttribute("presets", ChargePolicy.presetOptions());
        model.addAttribute("tiers", ChargePolicy.tierOptions());
        model.addAttribute("minAmount", ChargePolicy.MIN_AMOUNT);
        model.addAttribute("maxAmount", ChargePolicy.MAX_AMOUNT);
        model.addAttribute("unit", ChargePolicy.UNIT);
        model.addAttribute("recentCharges", pointChargeService.getRecentCharges(memberId));

        // 화면에서 선택한 금액별 적립을 JS 가 바로 계산할 수 있게 같은 정책 값을 넘김 (실제 지급은 서버가 다시 계산)
        model.addAttribute("merchantUid", "KOBOCHG_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8));
        model.addAttribute("tossClientKey", tossClientKey);
        model.addAttribute("customerKey", "MEMBER_" + memberId);
        model.addAttribute("buyerName", user.getNickname());
        model.addAttribute("buyerEmail", user.getUsername());
        return "point/charge";
    }

    @GetMapping("/success")
    public String tossSuccess(@RequestParam("paymentKey") String paymentKey,
                              @RequestParam("orderId") String orderId,
                              @RequestParam("amount") int amount,
                              @AuthenticationPrincipal CustomUserDetails user,
                              RedirectAttributes ra) {
        try {
            PointChargeDTO charge = pointChargeService.confirmToss(user.getMemberId(), paymentKey, orderId, amount);
            ra.addFlashAttribute("chargeDone", charge);
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorKey", e.getMessage());
        } catch (Exception e) {
            log.error("포인트 충전 승인 처리 중 오류", e);
            ra.addFlashAttribute("errorKey", "pc.err.confirm");
        }
        return "redirect:/points/charge";
    }

    @PostMapping("/stripe")
    public String stripeStart(@RequestParam("orderId") String orderId,
                              @RequestParam("amount") int amount,
                              @AuthenticationPrincipal CustomUserDetails user,
                              HttpServletRequest request,
                              RedirectAttributes ra) {
        try {
            String baseUrl = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();
            String url = pointChargeService.createStripeSession(user.getMemberId(), user.getUsername(), orderId, amount, baseUrl);
            return "redirect:" + url;
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorKey", e.getMessage());
        } catch (Exception e) {
            log.error("Stripe 충전 세션 생성 실패", e);
            ra.addFlashAttribute("errorKey", "pc.err.stripe");
        }
        return "redirect:/points/charge";
    }

    @GetMapping("/stripe/success")
    public String stripeSuccess(@RequestParam("session_id") String sessionId,
                                @RequestParam("orderId") String orderId,
                                @RequestParam("amount") int amount,
                                @AuthenticationPrincipal CustomUserDetails user,
                                RedirectAttributes ra) {
        try {
            PointChargeDTO charge = pointChargeService.confirmStripe(user.getMemberId(), sessionId, orderId, amount);
            ra.addFlashAttribute("chargeDone", charge);
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorKey", e.getMessage());
        } catch (Exception e) {
            log.error("Stripe 충전 검증 실패", e);
            ra.addFlashAttribute("errorKey", "pc.err.confirm");
        }
        return "redirect:/points/charge";
    }

    @GetMapping("/fail")
    public String fail(@RequestParam(value = "message", required = false) String message, RedirectAttributes ra) {
        log.warn("포인트 충전 결제 취소/실패 - message: {}", message);
        ra.addFlashAttribute("errorKey", "pc.err.cancelled");
        return "redirect:/points/charge";
    }
}
