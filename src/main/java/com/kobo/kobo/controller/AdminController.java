package com.kobo.kobo.controller;

import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.AdminService;
import com.kobo.kobo.service.PayoutService;
import com.kobo.kobo.service.RefundService;
import com.kobo.kobo.service.ReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/*
 관리자 화면 (/admin/** 는 SecurityConfig 에서 ADMIN 권한만 들어옴)
 /admin            대시보드
 /admin/creators   크리에이터 신청 승인/반려 (AdminCreatorController)
 /admin/members    회원 목록
 /admin/products   작품 목록 + 판매 중지/해제
 /admin/orders     거래(주문) 목록
 /admin/finance    포인트 충전 · 정산 내역
 /admin/payouts    정산 지급 요청 → 지급 완료 / 반려
 /admin/reports    작품 신고 → 조치(판매 중지) / 기각
 /admin/audit      관리자 작업 기록
 값을 바꾸는 작업: 작품 중지/해제, 주문 환불, 지급 처리, 신고 처리 (전부 작업 기록이 남음)
 포인트 직접 조정은 일부러 넣지 않았음
 */

@Slf4j
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final RefundService refundService;
    private final PayoutService payoutService;
    private final ReportService reportService;
    private final com.kobo.kobo.service.InquiryService inquiryService;   // 문의 답변
    private final com.kobo.kobo.service.AdminInsightService insightService;   // 대시보드 추이·TOP

    @GetMapping
    public String dashboard(Model model) {
        model.addAttribute("stats", adminService.getStats());
        model.addAttribute("insight", insightService.dashboard());
        model.addAttribute("active", "dashboard");
        return "admin/dashboard";
    }

    @GetMapping("/members")
    public String members(@RequestParam(name = "q", required = false) String q,
                          @RequestParam(name = "role", defaultValue = "ALL") String role,
                          @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", adminService.searchMembers(q, role, page));
        model.addAttribute("active", "members");
        return "admin/members";
    }

    // 회원 정지 / 해제 (사유 필수, 작업 기록 남김)
    @PostMapping("/members/{memberId}/suspend")
    public String suspend(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long memberId,
                          @RequestParam(name = "reason", defaultValue = "") String reason,
                          @RequestParam(name = "back", defaultValue = "") String back,
                          @RequestParam(name = "to", defaultValue = "") String to, RedirectAttributes ra) {
        run(ra, "ad.msgSuspended", () -> adminService.suspendMember(admin.getMemberId(), memberId, reason));
        return "detail".equals(to) ? "redirect:/admin/members/" + memberId : "redirect:/admin/members" + safeQuery(back);
    }

    @PostMapping("/members/{memberId}/unsuspend")
    public String unsuspend(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long memberId,
                            @RequestParam(name = "back", defaultValue = "") String back,
                            @RequestParam(name = "to", defaultValue = "") String to, RedirectAttributes ra) {
        adminService.unsuspendMember(admin.getMemberId(), memberId);
        ra.addFlashAttribute("msgKey", "ad.msgUnsuspended");
        return "detail".equals(to) ? "redirect:/admin/members/" + memberId : "redirect:/admin/members" + safeQuery(back);
    }

    @GetMapping("/products")
    public String products(@RequestParam(name = "q", required = false) String q,
                           @RequestParam(name = "status", defaultValue = "ALL") String status,
                           @RequestParam(name = "category", defaultValue = "ALL") String category,
                           @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", adminService.searchProducts(q, status, category, page));
        model.addAttribute("active", "products");
        return "admin/products";
    }

    // 작품 중지/해제 후에는 보던 검색 조건·페이지로 돌아감 (back = 목록 주소의 쿼리스트링)
    @PostMapping("/products/{productId}/block")
    public String block(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long productId,
                        @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        adminService.blockProduct(admin.getMemberId(), productId);
        ra.addFlashAttribute("msgKey", "ad.msgBlocked");
        return "redirect:/admin/products" + safeQuery(back);
    }

    @PostMapping("/products/{productId}/unblock")
    public String unblock(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long productId,
                          @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        adminService.unblockProduct(admin.getMemberId(), productId);
        ra.addFlashAttribute("msgKey", "ad.msgUnblocked");
        return "redirect:/admin/products" + safeQuery(back);
    }

    @GetMapping("/orders")
    public String orders(@RequestParam(name = "q", required = false) String q,
                         @RequestParam(name = "status", defaultValue = "ALL") String status,
                         @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", adminService.searchOrders(q, status, page));
        model.addAttribute("active", "orders");
        return "admin/orders";
    }

    @GetMapping("/finance")
    public String finance(Model model) {
        model.addAttribute("charges", adminService.getRecentCharges());
        model.addAttribute("settlements", adminService.getRecentSettlements());
        model.addAttribute("active", "finance");
        return "admin/finance";
    }

    // ---- 환불 ------------------------------------------------------------
    @PostMapping("/orders/{orderId}/refund")
    public String refund(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long orderId,
                         @RequestParam(name = "reason", defaultValue = "") String reason,
                         @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        run(ra, "ad.msgRefunded", () -> refundService.refundByAdmin(admin.getMemberId(), orderId, reason));
        return "redirect:/admin/orders" + safeQuery(back);
    }

    // ---- 정산 지급 요청 ---------------------------------------------------
    @GetMapping("/payouts")
    public String payouts(@RequestParam(name = "q", required = false) String q,
                          @RequestParam(name = "status", defaultValue = "REQUESTED") String status,
                          @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", adminService.searchPayouts(q, status, page));
        model.addAttribute("active", "payouts");
        return "admin/payouts";
    }

    @PostMapping("/payouts/{payoutId}/pay")
    public String pay(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long payoutId,
                      @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        run(ra, "ad.msgPaid", () -> payoutService.markPaid(admin.getMemberId(), payoutId));
        return "redirect:/admin/payouts" + safeQuery(back);
    }

    @PostMapping("/payouts/{payoutId}/reject")
    public String rejectPayout(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long payoutId,
                               @RequestParam(name = "reason", defaultValue = "") String reason,
                               @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        run(ra, "ad.msgPayoutRejected", () -> payoutService.reject(admin.getMemberId(), payoutId, reason));
        return "redirect:/admin/payouts" + safeQuery(back);
    }

    // ---- 작품 신고 ---------------------------------------------------------
    @GetMapping("/reports")
    public String reports(@RequestParam(name = "q", required = false) String q,
                          @RequestParam(name = "status", defaultValue = "PENDING") String status,
                          @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", adminService.searchReports(q, status, page));
        model.addAttribute("active", "reports");
        return "admin/reports";
    }

    @PostMapping("/reports/{reportId}/action")
    public String reportAction(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long reportId,
                               @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        run(ra, "ad.msgReportAction", () -> reportService.takeAction(admin.getMemberId(), reportId));
        return "redirect:/admin/reports" + safeQuery(back);
    }

    @PostMapping("/reports/{reportId}/dismiss")
    public String reportDismiss(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long reportId,
                                @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        run(ra, "ad.msgReportDismiss", () -> reportService.dismiss(admin.getMemberId(), reportId));
        return "redirect:/admin/reports" + safeQuery(back);
    }

    // ---- 문의 --------------------------------------------------------------
    @GetMapping("/inquiries")
    public String inquiries(@RequestParam(name = "q", required = false) String q,
                            @RequestParam(name = "status", defaultValue = "OPEN") String status,
                            @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", adminService.searchInquiries(q, status, page));
        model.addAttribute("active", "inquiries");
        return "admin/inquiries";
    }

    @PostMapping("/inquiries/{inquiryId}/answer")
    public String answerInquiry(@AuthenticationPrincipal CustomUserDetails admin, @PathVariable Long inquiryId,
                                @RequestParam(name = "answer", defaultValue = "") String answer,
                                @RequestParam(name = "back", defaultValue = "") String back, RedirectAttributes ra) {
        run(ra, "ad.msgAnswered", () -> inquiryService.answer(admin.getMemberId(), inquiryId, answer));
        return "redirect:/admin/inquiries" + safeQuery(back);
    }

    // ---- 작업 기록 ---------------------------------------------------------
    @GetMapping("/audit")
    public String audit(@RequestParam(name = "q", required = false) String q,
                        @RequestParam(name = "action", defaultValue = "ALL") String action,
                        @RequestParam(defaultValue = "1") String page, Model model) {
        model.addAttribute("result", adminService.searchAudit(q, action, page));
        model.addAttribute("actions", AdminService.AUDIT_ACTION_LIST);   // 필터 선택지
        model.addAttribute("active", "audit");
        return "admin/audit";
    }

    /**
     * 처리하고 결과 문구 키를 화면에 넘김
     *  - AdminOpException: 규칙 위반(이미 처리됨, 사유 없음 등) → 문구 키 그대로 표시
     *  - IllegalStateException: PG(Toss/Stripe) 환불 실패 등 → 상세는 로그에만 남기고 화면엔 일반 문구
     * 둘 다 서비스의 트랜잭션이 롤백된 뒤라서 DB 는 처리 전 상태 그대로
     */
    private void run(RedirectAttributes ra, String okKey, Runnable action) {
        try {
            action.run();
            ra.addFlashAttribute("msgKey", okKey);
        } catch (AdminOpException e) {
            ra.addFlashAttribute("errorKey", e.getMessageKey());
        } catch (IllegalStateException e) {
            log.warn("관리자 작업 실패: {}", e.getMessage());
            ra.addFlashAttribute("errorKey", "ad.err.gateway");
        }
    }

    /** '돌아갈 곳'으로 받은 값은 '?'로 시작하는 짧은 쿼리스트링일 때만 쓰고, 아니면 버림 (엉뚱한 주소로 보내는 것 방지) */
    private String safeQuery(String back) {
        return back != null && back.length() <= 200 && back.matches("\\?[A-Za-z0-9=&%._~!*'()+-]*") ? back : "";
    }
}
