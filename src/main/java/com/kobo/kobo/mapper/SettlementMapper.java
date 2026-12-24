package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.OrderItemDTO;
import com.kobo.kobo.dto.SettlementDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SettlementMapper {

    // 1. 구매확정 대상 주문 상세 단건 조회 (구매자 본인 검증용)
    OrderItemDTO selectOrderItemForConfirm(@Param("orderItemId") Long orderItemId, @Param("buyerId") Long buyerId);
    // 2. 주문 상세 상태를 PAID -> CONFIRMED로 변경
    int updateOrderItemStatusToConfirmed(@Param("orderItemId") Long orderItemId);
    // 3. 정산 테이블(settlement)에 정산 내역 기록
    void insertSettlement(SettlementDTO settlement);
    // 4. 크리에이터 잔액(creator_balance) 적립
    void addCreatorBalance(@Param("sellerId") Long sellerId, @Param("netAmount") Integer netAmount);
    // 5. 크리에이터 본인 정산 내역 목록 조회
    List<SettlementDTO> selectSettlementsBySellerId(@Param("sellerId") Long sellerId);
    // 6. 크리에이터 현재 보유 정산 잔액(creator_balance) 조회
    Integer selectCreatorBalance(@Param("sellerId") Long sellerId);
    // 7. 환불용: 이 주문에서 아직 되돌려지지 않은 정산들
    List<SettlementDTO> selectActiveSettlementsByOrder(@Param("orderId") Long orderId);
    // 8. 정산을 '되돌림' 처리 (이미 되돌려졌으면 0 이 돌아와서 이중 차감을 막음)
    int markSettlementReversed(@Param("settlementId") Long settlementId);
    // 9. 크리에이터 잔액 차감 (환불 회수). 이미 지급해서 잔액이 모자라면 마이너스가 될 수 있음 (= 회수 예정금)
    void subtractCreatorBalance(@Param("sellerId") Long sellerId, @Param("amount") Integer amount);
}
