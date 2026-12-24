package com.kobo.kobo.controller;

import com.kobo.kobo.dto.CheckoutItemDTO;
import com.kobo.kobo.dto.DownloadFileDTO;
import com.kobo.kobo.dto.OrderDTO;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.OrderService;
import com.kobo.kobo.service.SettlementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriUtils;
import jakarta.servlet.http.HttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Slf4j
@Controller
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final SettlementService settlementService;

    @Value("${toss.payments.client-key}")
    private String tossClientKey;

    // 1. 주문/결제 페이지 진입
    // direct=true 는 작품 상세의 '바로 구매하기'. 장바구니를 거치지 않고 그 작품 하나만 결제
    // (장바구니의 다른 작품은 그대로 남음. 지우는 건 주문한 작품뿐)
    // 그래서 '돌아가기'와 오류 시 이동 위치도 장바구니가 아니라 그 작품 상세
    @GetMapping("/checkout")
    public String checkoutPage(
            @RequestParam("productIds") List<Long> productIds,
            @RequestParam(value = "direct", defaultValue = "false") boolean direct,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Long buyerId = userDetails.getMemberId();
            List<CheckoutItemDTO> items = orderService.getCheckoutItems(buyerId, productIds);

            int totalAmount = items.stream().mapToInt(CheckoutItemDTO::getPrice).sum();
            int availablePoint = orderService.getMemberPoint(buyerId);

            // 토스페이먼츠 주문번호 규격(6~64자)에 맞춘 고유 ID
            String merchantUid = "KOBO_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8);

            // 주문명 생성 (예: "노션 템플릿 외 1건")
            String orderName = items.size() == 1
                    ? items.get(0).getTitle()
                    : items.get(0).getTitle() + " 외 " + (items.size() - 1) + "건";

            boolean directBuy = direct && productIds.size() == 1;   // 바로 구매는 한 작품일 때만
            model.addAttribute("directBuy", directBuy);
            model.addAttribute("backProductId", directBuy ? productIds.get(0) : null);

            model.addAttribute("items", items);
            model.addAttribute("productIds", productIds);
            model.addAttribute("totalAmount", totalAmount);
            model.addAttribute("availablePoint", availablePoint);
            model.addAttribute("merchantUid", merchantUid);
            model.addAttribute("orderName", orderName);
            model.addAttribute("tossClientKey", tossClientKey);
            model.addAttribute("customerKey", "MEMBER_" + buyerId);
            model.addAttribute("buyerName", userDetails.getNickname());
            model.addAttribute("buyerEmail", userDetails.getUsername());

            return "order/checkout";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            // 바로 구매에서 막히면(이미 구매한 작품·내 작품 등) 장바구니가 아니라 그 작품 화면으로 돌려보냄
            if (direct && productIds != null && productIds.size() == 1) {
                return "redirect:/products/" + productIds.get(0);
            }
            return "redirect:/cart";
        }
    }

    // 2. 전액 포인트 즉시 결제 처리
    @PostMapping("/point-pay")
    public String pointOnlyPayment(
            @RequestParam("orderId") String orderId,
            @RequestParam("productIds") String productIdsStr,
            @RequestParam("usedPoint") Integer usedPoint,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            RedirectAttributes redirectAttributes
    ) {
        try {
            List<Long> productIds = Arrays.stream(productIdsStr.split(","))
                    .map(String::trim)
                    .map(Long::parseLong)
                    .toList();

            orderService.confirmPaymentAndCreateOrder(
                    userDetails.getMemberId(),
                    "POINT_ONLY",
                    orderId,
                    0,
                    productIds,
                    usedPoint
            );

            redirectAttributes.addFlashAttribute("successMessage", "보유 포인트로 즉시 결제가 완료되었습니다!");
            return "redirect:/orders";
        } catch (Exception e) {
            log.error("전액 포인트 결제 처리 중 오류 발생", e);
            redirectAttributes.addFlashAttribute("errorMessage", "포인트 결제 처리 중 오류가 발생했습니다: " + e.getMessage());
            return "redirect:/cart";
        }
    }

    // 3. 토스페이먼츠 결제 인증 성공 후 콜백 처리
    @GetMapping("/success")
    public String paymentSuccess(
            @RequestParam("paymentKey") String paymentKey,
            @RequestParam("orderId") String orderId,
            @RequestParam("amount") Integer amount,
            @RequestParam("productIds") String productIdsStr,
            @RequestParam(value = "usedPoint", defaultValue = "0") Integer usedPoint,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            RedirectAttributes redirectAttributes
    ) {
        try {
            List<Long> productIds = Arrays.stream(productIdsStr.split(","))
                    .map(String::trim)
                    .map(Long::parseLong)
                    .toList();

            orderService.confirmPaymentAndCreateOrder(
                    userDetails.getMemberId(),
                    paymentKey,
                    orderId,
                    amount,
                    productIds,
                    usedPoint
            );

            redirectAttributes.addFlashAttribute
                    ("successMessage", "결제가 성공적으로 완료되었습니다!");
            return "redirect:/orders";
        } catch (Exception e) {
            log.error("결제 승인 처리 중 오류 발생", e);
            redirectAttributes.addFlashAttribute
                    ("errorMessage", "결제 처리 중 오류가 발생했습니다: " + e.getMessage());
            return "redirect:/cart";
        }
    }

    // 4. 토스페이먼츠 결제 실패/취소 콜백
    @GetMapping("/fail")
    public String paymentFail(
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "message", required = false) String message,
            RedirectAttributes redirectAttributes
    ) {
        log.warn("토스페이먼츠 결제 실패 - code: {}, message: {}", code, message);
        redirectAttributes.addFlashAttribute
                ("errorMessage", "결제가 취소되었거나 실패했습니다. (" + message + ")");
        return "redirect:/cart";
    }

    // 5. 내 구매 내역 목록 조회
    @GetMapping
    public String orderList(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            Model model
    ) {
        List<OrderDTO> orders = orderService.getMyOrders(userDetails.getMemberId());
        model.addAttribute("orders", orders);
        return "order/list";
    }

   // 개별 주문 상품 구매확정
    @PostMapping("/items/{orderItemId}/confirm")
    public String confirmOrderItem(
            @PathVariable("orderItemId") Long orderItemId,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            RedirectAttributes redirectAttributes
    ) {
        try {
            settlementService.confirmOrderItemAndSettle(orderItemId, userDetails.getMemberId());
            redirectAttributes.addFlashAttribute
                    ("successMessage", "구매확정이 완료되었습니다.");
        } catch (Exception e) {
            log.error("구매확정 처리 중 오류 발생", e);
            redirectAttributes.addFlashAttribute
                    ("errorMessage", e.getMessage());
        }
        return "redirect:/orders";
    }

    //5. 보안 파일 다운로드
    @GetMapping("/items/{orderItemId}/download")
    public ResponseEntity<Resource> downloadProductFile(
            @PathVariable("orderItemId") Long orderItemId,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        try {
            DownloadFileDTO fileInfo = orderService.prepareSecureDownload(orderItemId, userDetails.getMemberId());

            // DB의 file_path가 "/uploads/..." 형태라면 선행 슬래시 제거 후 프로젝트 루트 기준 경로 탐색
            String relativePath = fileInfo.getFilePath().startsWith("/")
                    ? fileInfo.getFilePath().substring(1)
                    : fileInfo.getFilePath();
            Path filePath = Paths.get(relativePath).toAbsolutePath().normalize();

            if (!Files.exists(filePath)) {
                throw new IllegalStateException("서버에 원본 파일이 존재하지 않습니다.");
            }

            Resource resource = new UrlResource(filePath.toUri());
            String originalFilename = filePath.getFileName().toString();
            String encodedFilename = UriUtils.encode(originalFilename, StandardCharsets.UTF_8);

            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + encodedFilename + "\"")
                    .body(resource);
        } catch (Exception e) {
            log.error("파일 다운로드 실패 - orderItemId: {}", orderItemId, e);
            return ResponseEntity.badRequest().build();
        }
    }

    // 6. 미확정 주문 전체 취소
    @PostMapping("/{orderId}/cancel")
    public String cancelOrder(
            @PathVariable("orderId") Long orderId,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            RedirectAttributes redirectAttributes
    ) {
        try {
            orderService.cancelOrder(orderId, userDetails.getMemberId(), "구매자 요청 취소");
            redirectAttributes.addFlashAttribute("successMessage", "주문이 정상적으로 취소 및 환불되었습니다.");
        } catch (Exception e) {
            log.error("주문 취소 실패 - orderId: {}", orderId, e);
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/orders";
    }

    // 일본(JPY) Stripe 결제 세션 생성 및 리다이렉트 (POST /orders/stripe/checkout)
    @PostMapping("/stripe/checkout")
    public String startStripeCheckout(
            @RequestParam("orderId") String orderId,
            @RequestParam("productIds") String productIdsStr,
            @RequestParam(value = "usedPoint", defaultValue = "0") Integer usedPoint,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes
    ) {
        try {
            List<Long> productIds = Arrays.stream(productIdsStr.split(","))
                    .map(String::trim)
                    .map(Long::parseLong)
                    .toList();

            String baseUrl = request.getScheme() + "://" + request.getServerName() + ":" + request.getServerPort();

            String stripeCheckoutUrl = orderService.createStripeCheckoutSession(
                    userDetails.getMemberId(),
                    userDetails.getUsername(),
                    orderId,
                    productIds,
                    usedPoint,
                    baseUrl
            );

            return "redirect:" + stripeCheckoutUrl;
        } catch (Exception e) {
            log.error("Stripe 결제 세션 생성 실패", e);
            redirectAttributes.addFlashAttribute("errorMessage", "Stripe 결제 준비 중 오류가 발생했습니다: " + e.getMessage());
            return "redirect:/cart";
        }
    }

    // 일본(JPY) Stripe 결제 완료 콜백 (GET /orders/stripe/success)
    @GetMapping("/stripe/success")
    public String stripePaymentSuccess(
            @RequestParam("session_id") String sessionId,
            @RequestParam("orderId") String orderId,
            @RequestParam("productIds") String productIdsStr,
            @RequestParam(value = "usedPoint", defaultValue = "0") Integer usedPoint,
            @AuthenticationPrincipal CustomUserDetails userDetails,
            RedirectAttributes redirectAttributes
    ) {
        try {
            List<Long> productIds = Arrays.stream(productIdsStr.split(","))
                    .map(String::trim)
                    .map(Long::parseLong)
                    .toList();

            orderService.confirmStripeOrder(
                    userDetails.getMemberId(),
                    sessionId,
                    orderId,
                    productIds,
                    usedPoint
            );

            redirectAttributes.addFlashAttribute("successMessage", "일본(JPY - Stripe) 결제가 성공적으로 완료되었습니다!");
            return "redirect:/orders";
        } catch (Exception e) {
            log.error("Stripe 결제 승인 검증 실패", e);
            redirectAttributes.addFlashAttribute("errorMessage", "Stripe 결제 검증 중 오류가 발생했습니다: " + e.getMessage());
            return "redirect:/cart";
        }
    }

}