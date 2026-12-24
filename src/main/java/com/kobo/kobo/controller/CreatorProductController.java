package com.kobo.kobo.controller;

import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.dto.ProductDTO;
import com.kobo.kobo.mapper.MemberMapper;
import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/*
 크리에이터 작품 관리 (/creator/** 는 SecurityConfig 에서 CREATOR 권한만 들어옴)
 등록·수정 모두 한/일 제목, 이용 범위, 미리보기 여러 장을 받음
 성공/오류 문구는 문장 대신 '문구 키'를 화면에 넘김 (일본어 화면에서도 번역됨)
 */

@Controller
@RequestMapping("/creator/products")
@RequiredArgsConstructor
public class CreatorProductController {

    private final ProductService productService;
    private final MemberMapper memberMapper;

    // 내 판매 상품 목록
    @GetMapping
    public String myProducts(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        model.addAttribute("products", productService.getMyProducts(member.getMemberId()));
        return "creator/product_list";
    }

    // 새 디지털 상품 등록 폼
    @GetMapping("/new")
    public String newProductForm(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        if (!"ROLE_CREATOR".equals(member.getRole())) {
            return "redirect:/mypage";
        }
        model.addAttribute("productDTO", new ProductDTO());
        model.addAttribute("editMode", false);
        return "creator/product_form";
    }

    // 새 디지털 상품 등록 처리
    @PostMapping("/new")
    public String createProduct(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @ModelAttribute("productDTO") ProductDTO productDTO,
            BindingResult bindingResult,
            @RequestParam("thumbnailFile") MultipartFile thumbnailFile,
            @RequestParam("assetFile") MultipartFile assetFile,
            @RequestParam(value = "previewFiles", required = false) List<MultipartFile> previewFiles,   // 미리보기 여러 장
            Model model,
            RedirectAttributes ra) {

        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        if (!"ROLE_CREATOR".equals(member.getRole())) {
            return "redirect:/mypage";
        }

        model.addAttribute("editMode", false);
        if (bindingResult.hasErrors()) {
            return "creator/product_form";
        }

        try {
            // 폼에서 넘어온 값 중 판매자·상태 같은 건 믿지 않고 서버가 정함
            productDTO.setProductId(null);
            productDTO.setSellerId(member.getMemberId());
            productService.registerProduct(productDTO, thumbnailFile, assetFile, previewFiles);
            ra.addFlashAttribute("msgKey", "cform.msgCreated");
            return "redirect:/creator/products";
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorKey", e.getMessage());   // pe.err.* 문구 키
            return "creator/product_form";
        }
    }

    // 작품 수정 폼 — 지금 저장된 값으로 채워서 보여줌 (내 작품이 아니면 목록으로)
    @GetMapping("/{productId}/edit")
    public String editForm(@AuthenticationPrincipal CustomUserDetails userDetails,
                           @PathVariable Long productId, Model model) {
        ProductDTO existing = productService.getMyProductForEdit(productId, userDetails.getMemberId());
        if (existing == null) {
            return "redirect:/creator/products";
        }
        fillEditModel(model, existing);
        model.addAttribute("productDTO", existing);
        return "creator/product_form";
    }

    // 작품 수정 저장
    @PostMapping("/{productId}/edit")
    public String editSubmit(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long productId,
            @Valid @ModelAttribute("productDTO") ProductDTO productDTO,
            BindingResult bindingResult,
            @RequestParam(value = "thumbnailFile", required = false) MultipartFile thumbnailFile,
            @RequestParam(value = "assetFile", required = false) MultipartFile assetFile,
            @RequestParam(value = "previewFiles", required = false) List<MultipartFile> previewFiles,
            @RequestParam(value = "removePreviewIds", required = false) List<Long> removePreviewIds,
            Model model,
            RedirectAttributes ra) {

        Long memberId = userDetails.getMemberId();
        ProductDTO existing = productService.getMyProductForEdit(productId, memberId);
        if (existing == null) {
            return "redirect:/creator/products";   // 내 작품이 아니면 아무것도 바꾸지 않음
        }

        if (!bindingResult.hasErrors()) {
            try {
                productService.updateProduct(productId, memberId, productDTO,
                        thumbnailFile, assetFile, previewFiles, removePreviewIds);
                ra.addFlashAttribute("msgKey", "cform.msgUpdated");
                return "redirect:/creator/products";
            } catch (IllegalArgumentException e) {
                model.addAttribute("errorKey", e.getMessage());
            }
        }
        fillEditModel(model, existing);   // 현재 저장된 이미지·미리보기를 다시 보여줌
        return "creator/product_form";
    }

    private void fillEditModel(Model model, ProductDTO existing) {
        model.addAttribute("editMode", true);
        model.addAttribute("productId", existing.getProductId());
        model.addAttribute("existing", existing);
    }

    // 작품 삭제(숨김 처리). 관리자가 중지한 작품은 지울 수 없음
    @PostMapping("/{productId}/delete")
    public String deleteProduct(@AuthenticationPrincipal CustomUserDetails userDetails,
                                @PathVariable Long productId, RedirectAttributes ra) {
        if (productService.deleteProduct(productId, userDetails.getMemberId())) {
            ra.addFlashAttribute("msgKey", "cprod.msgDeleted");
        } else {
            ra.addFlashAttribute("errorKey", "cprod.errDelete");
        }
        return "redirect:/creator/products";
    }

    // 판매 상태 전환 (ON_SALE <-> HIDDEN)
    @PostMapping("/{productId}/status")
    public String changeStatus(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long productId,
            @RequestParam String status,
            RedirectAttributes ra) {

        MemberDTO member = memberMapper.findByEmail(userDetails.getUsername());
        productService.toggleStatus(productId, member.getMemberId(), status);
        ra.addFlashAttribute("msgKey", "cprod.msgStatus");
        return "redirect:/creator/products";
    }
}
