package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.CartItemDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface CartMapper {
    // 장바구니 중복 담기 체크
    int existsInCart(@Param("memberId") Long memberId, @Param("productId") Long productId);

    // 장바구니 추가
    void insertCartItem(@Param("memberId") Long memberId, @Param("productId") Long productId);

    // 회원의 장바구니 목록 조회 (판매중인 상품만)
    List<CartItemDTO> findByMemberId(Long memberId);

    // 장바구니 개별 삭제
    void deleteCartItem(@Param("cartId") Long cartId, @Param("memberId") Long memberId);

    // 주문 완료 후 장바구니 비우기용 (특정 상품들 삭제)
    void deleteByMemberAndProductIds(@Param("memberId") Long memberId, @Param("productIds") List<Long> productIds);
}