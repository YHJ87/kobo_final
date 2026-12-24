package com.kobo.kobo.service;

import com.kobo.kobo.dto.CartItemDTO;
import com.kobo.kobo.dto.ProductDTO;
import com.kobo.kobo.mapper.CartMapper;
import com.kobo.kobo.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartMapper cartMapper;
    private final ProductMapper productMapper;

    @Transactional
    public void addToCart(Long memberId, Long productId) {
        ProductDTO product = productMapper.findById(productId);
        if (product == null || !"ON_SALE".equals(product.getStatus())) {
            throw new IllegalArgumentException("판매 중인 상품이 아닙니다.");
        }
        if (product.getSellerId().equals(memberId)) {
            throw new IllegalArgumentException("본인이 등록한 작품은 장바구니에 담을 수 없습니다.");
        }
        if (cartMapper.existsInCart(memberId, productId) > 0) {
            throw new IllegalStateException("이미 장바구니에 담긴 작품입니다.");
        }

        cartMapper.insertCartItem(memberId, productId);
    }

    public List<CartItemDTO> getCartItems(Long memberId) {
        return cartMapper.findByMemberId(memberId);
    }

    @Transactional
    public void removeCartItem(Long cartId, Long memberId) {
        cartMapper.deleteCartItem(cartId, memberId);
    }
}