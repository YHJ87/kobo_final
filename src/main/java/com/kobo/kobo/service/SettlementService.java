package com.kobo.kobo.service;

import com.kobo.kobo.dto.OrderItemDTO;
import com.kobo.kobo.dto.SettlementDTO;
import com.kobo.kobo.mapper.SettlementMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SettlementService {

    private final SettlementMapper settlementMapper;

    // 플랫폼 수수료율 (10%)
    private static final int PLATFORM_FEE_RATE = 10;

    // 개별 상품 구매확정 및 크리에이터 정산 처리

    @Transactional
    public void confirmOrderItemAndSettle(Long orderItemId, Long buyerId) {
        // 1. 구매자 본인 소유 주문 상품인지 조회
        OrderItemDTO item = settlementMapper.selectOrderItemForConfirm(orderItemId, buyerId);
        if (item == null) {
            throw new IllegalArgumentException("존재하지 않거나 구매확정 권한이 없는 주문 상품입니다.");
        }
        if (!"PAID".equals(item.getItemStatus())) {
            throw new IllegalStateException("이미 구매확정되었거나 취소된 상품입니다.");
        }

        // 2. 상태 변경 (PAID -> CONFIRMED)
        int updatedRows = settlementMapper.updateOrderItemStatusToConfirmed(orderItemId);
        if (updatedRows == 0) {
            throw new IllegalStateException("구매확정 처리에 실패했습니다. 다시 시도해 주세요.");
        }

        // 3. 정산 금액 계산 (판매원금, 수수료 10%, 실수령액)
        int grossAmount = item.getOrderPrice();
        int feeAmount = (grossAmount * PLATFORM_FEE_RATE) / 100;
        int netAmount = grossAmount - feeAmount;

        // 4. settlement 테이블 기록
        SettlementDTO settlement = SettlementDTO.builder()
                .orderItemId(orderItemId)
                .sellerId(item.getSellerId())
                .grossAmount(grossAmount)
                .feeAmount(feeAmount)
                .netAmount(netAmount)
                .payoutStatus("SETTLED")
                .build();
        settlementMapper.insertSettlement(settlement);

        // 5. 크리에이터 creator_balance 잔액 증가
        settlementMapper.addCreatorBalance(item.getSellerId(), netAmount);

        log.info("구매확정 및 정산 완료 - orderItemId: {}, sellerId: {}, netAmount: {}",
                orderItemId, item.getSellerId(), netAmount);
    }

    @Transactional(readOnly = true)
    public List<SettlementDTO> getCreatorSettlements(Long sellerId) {
        return settlementMapper.selectSettlementsBySellerId(sellerId);
    }

    @Transactional(readOnly = true)
    public int getCreatorBalance(Long sellerId) {
        Integer balance = settlementMapper.selectCreatorBalance(sellerId);
        return balance != null ? balance : 0;
    }
}