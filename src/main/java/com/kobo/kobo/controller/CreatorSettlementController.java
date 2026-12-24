package com.kobo.kobo.controller;

import com.kobo.kobo.dto.SettlementDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.CreatorStatsService;
import com.kobo.kobo.service.PayoutService;
import com.kobo.kobo.service.SettlementService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/*
 크리에이터 수익·정산 (/creator/** 는 CREATOR 권한만)
 /creator/settlements         수익 내역 + 지급 신청 · 신청 내역
 /creator/settlements/payouts 지급 신청 (POST)
 /creator/stats               판매 통계
 */

@Controller
@RequestMapping("/creator")
@RequiredArgsConstructor
public class CreatorSettlementController {

    private final SettlementService settlementService;
    private final PayoutService payoutService;
    private final CreatorStatsService statsService;

    @GetMapping("/settlements")
    public String settlementList(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Model model
    ) {
        Long sellerId = userDetails.getMemberId();
        List<SettlementDTO> settlements = settlementService.getCreatorSettlements(sellerId);
        int creatorBalance = settlementService.getCreatorBalance(sellerId);

        // 환불로 되돌려진 정산(REVERSED)은 합계에서 뺌
        List<SettlementDTO> valid = settlements.stream().filter(s -> !"REVERSED".equals(s.getPayoutStatus())).toList();
        int totalGross = valid.stream().mapToInt(SettlementDTO::getGrossAmount).sum();
        int totalFee = valid.stream().mapToInt(SettlementDTO::getFeeAmount).sum();

        model.addAttribute("settlements", settlements);
        model.addAttribute("creatorBalance", creatorBalance);
        model.addAttribute("totalGross", totalGross);
        model.addAttribute("totalFee", totalFee);
        model.addAttribute("minPayout", PayoutService.MIN_AMOUNT);
        model.addAttribute("payouts", payoutService.getMyPayouts(sellerId));

        return "creator/settlement";
    }

    @PostMapping("/settlements/payouts")
    public String requestPayout(@AuthenticationPrincipal CustomUserDetails userDetails,
                                @RequestParam(name = "amount", required = false) Integer amount,
                                @RequestParam(name = "bank", defaultValue = "") String bank,
                                @RequestParam(name = "accountHolder", defaultValue = "") String accountHolder,
                                @RequestParam(name = "accountNumber", defaultValue = "") String accountNumber,
                                RedirectAttributes ra) {
        try {
            payoutService.request(userDetails.getMemberId(), amount, bank, accountHolder, accountNumber);
            ra.addFlashAttribute("msgKey", "settle.msgRequested");
        } catch (AdminOpException e) {
            ra.addFlashAttribute("errorKey", e.getMessageKey());
        }
        return "redirect:/creator/settlements";
    }

    @GetMapping("/stats")
    public String stats(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        Long sellerId = userDetails.getMemberId();
        model.addAttribute("summary", statsService.getSummary(sellerId));
        model.addAttribute("products", statsService.getProductStats(sellerId));
        model.addAttribute("daily", statsService.getDailySales(sellerId));
        return "creator/stats";
    }
}
