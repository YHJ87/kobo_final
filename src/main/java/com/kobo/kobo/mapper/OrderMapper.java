package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface OrderMapper {

    // 1. 체크아웃 및 금액 검증을 위한 상품 정보 조회 (DB 기준 가격 확보)
    List<CheckoutItemDTO> selectCheckoutItems(@Param("productIds") List<Long> productIds);
    // 2. 이미 구매한 상품인지 중복 체크
    int countAlreadyPurchased(@Param("buyerId") Long buyerId, @Param("productIds") List<Long> productIds);
    // 3. 주문 마스터 저장 (useGeneratedKeys로 orderId 반환)
    void insertOrder(OrderDTO order);
    // 4. 주문 상세 저장
    void insertOrderItem(OrderItemDTO orderItem);
    // 5. 결제 완료된 상품 장바구니에서 제거
    void deleteCartItemsAfterOrder(@Param("buyerId") Long buyerId, @Param("productIds") List<Long> productIds);
    // 6. 회원 보유 포인트 조회 및 차감
    Integer selectMemberPoint(@Param("memberId") Long memberId);
    int deductMemberPoint(@Param("memberId") Long memberId, @Param("usedPoint") Integer usedPoint);   // 0 이면 잔액 부족
    // 7. 내 구매 내역 목록 조회 (주문 + 주문상세 + 상품정보)
    List<OrderDTO> selectOrdersByBuyerId(@Param("buyerId") Long buyerId);
    // 8. 보안 다운로드용 주문 상세 및 파일 경로 조회
    DownloadFileDTO selectDownloadFileInfo(@Param("orderItemId") Long orderItemId);
    // 9. 구매자 취소용 주문 단건 조회 (행 잠금)
    OrderCancelDTO selectOrderForCancel(@Param("orderId") Long orderId, @Param("buyerId") Long buyerId);
    // 10. 주문 및 주문 상세 상태를 CANCELED로 변경
    int updateOrderStatusToCanceled(@Param("orderId") Long orderId);   // 0 이면 이미 취소된 주문
    int updateOrderItemsStatusToCanceled(@Param("orderId") Long orderId);   // 취소된 상품 수
    // 11. 주문 취소 시 사용한 포인트 환불
    void refundMemberPoint(@Param("memberId") Long memberId, @Param("usedPoint") Integer usedPoint);
    // 12. 판매 알림 (크리에이터에게)
    void insertSaleNotification(@Param("sellerId") Long sellerId, @Param("productId") Long productId);
    // 13. 이미 구매한(결제 완료·구매확정) 작품인지 — 상세 화면의 '구매 완료' 표시와 리뷰 작성 자격에 씀
    int countPurchasedByMember(@Param("buyerId") Long buyerId, @Param("productId") Long productId);
    // 14. 관리자 환불용 주문 조회 (구매자 조건 없음, 행 잠금으로 동시 처리 방지)
    OrderCancelDTO selectOrderForAdminCancel(@Param("orderId") Long orderId);
    // 15. 구매확정(CONFIRMED)된 상품까지 포함해 전부 CANCELED 로
    void updateAllOrderItemsToCanceled(@Param("orderId") Long orderId);
    // 16. 취소 기록 (누가·왜)
    void recordCancelInfo(@Param("orderId") Long orderId, @Param("canceledBy") String canceledBy, @Param("reason") String reason);
}
