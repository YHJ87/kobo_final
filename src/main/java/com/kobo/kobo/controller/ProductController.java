package com.kobo.kobo.controller;

import com.kobo.kobo.dto.ProductDTO;
import com.kobo.kobo.dto.ProductPageDTO;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.OrderService;
import com.kobo.kobo.service.ReviewService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.kobo.kobo.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final OrderService orderService;     // 구매 여부
    private final ReviewService reviewService;   // 리뷰

    // 마켓 상품 목록: /products?category=CHARACTER&q=토끼&sort=priceAsc&page=2
    // - q(검색어), sort(정렬), page 는 모두 선택값이고, 틀린 값은 서비스가 기본값으로 바꿈
    // - 화면에는 정리된 조건과 결과를 담은 result 와 products, currentCategory 를 넘김
    @GetMapping
    public String list(@RequestParam(defaultValue = "ALL") String category,
                       @RequestParam(name = "q", required = false) String keyword,
                       @RequestParam(defaultValue = "latest") String sort,
                       @RequestParam(defaultValue = "1") String page,
                       Model model) {
        ProductPageDTO result = productService.searchMarketProducts(category, keyword, sort, page);
        model.addAttribute("result", result);
        model.addAttribute("products", result.getItems());
        model.addAttribute("currentCategory", result.getCategory());
        return "product/list";
    }

    // 상품 상세 보기
    // 로그인 여부와 관계없이 볼 수 있는 공개 화면이라 user 는 null 일 수 있음
    // 구매 여부·내 작품 여부·리뷰 정보를 함께 내려서 버튼(구매/구매 완료)과 리뷰 작성 폼을 정함
    @GetMapping("/{productId}")
    public String detail(@PathVariable Long productId,
                         @AuthenticationPrincipal CustomUserDetails user,
                         Model model) {
        ProductDTO product = productService.getProductDetail(productId);
        if (product == null) {
            return "redirect:/products";
        }
        Long me = user == null ? null : user.getMemberId();
        boolean ownProduct = me != null && me.equals(product.getSellerId());
        boolean purchased = me != null && orderService.hasPurchased(me, productId);

        // 관리자가 중지한 작품은 올린 사람과 관리자만 볼 수 있음 (그 외에는 목록으로)
        boolean admin = user != null && "ROLE_ADMIN".equals(user.getMember().getRole());
        // 삭제된 작품은 관리자만 볼 수 있음 (올린 사람도 목록에서 사라지므로 접근 불가)
        if ("DELETED".equals(product.getStatus()) && !admin) {
            return "redirect:/products";
        }
        if ("BLOCKED".equals(product.getStatus()) && !ownProduct && !admin) {
            return "redirect:/products";
        }

        model.addAttribute("product", product);
        model.addAttribute("ownProduct", ownProduct);          // 내가 올린 작품이면 구매 버튼을 숨김
        model.addAttribute("purchased", purchased);            // 이미 샀으면 '구매 완료'
        model.addAttribute("canReview", purchased);            // 산 사람만 리뷰를 쓸 수 있음
        model.addAttribute("reviews", reviewService.getReviews(productId));
        model.addAttribute("reviewSummary", reviewService.getSummary(productId));
        model.addAttribute("myReview", me == null ? null : reviewService.getMyReview(productId, me));
        model.addAttribute("meId", me);
        return "product/detail";
    }
}
