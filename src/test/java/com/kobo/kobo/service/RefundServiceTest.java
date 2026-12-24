package com.kobo.kobo.service;

import com.kobo.kobo.dto.OrderCancelDTO;
import com.kobo.kobo.dto.SettlementDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.NotificationMapper;
import com.kobo.kobo.mapper.OrderMapper;
import com.kobo.kobo.mapper.SettlementMapper;
import com.kobo.kobo.payment.PaymentGateways;
import com.kobo.kobo.payment.StripePaymentGateway;
import com.kobo.kobo.payment.TossPaymentGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

// 관리자 환불: 결제수단별 취소 호출, 정산 회수, 포인트 복구, 중복 환불 방지를 확인
@ExtendWith(MockitoExtension.class)
class RefundServiceTest {

    @Mock OrderMapper orderMapper;
    @Mock SettlementMapper settlementMapper;
    @Mock TossPaymentGateway toss;
    @Mock StripePaymentGateway stripe;
    @Mock PaymentGateways gateways;
    @Mock AuditService audit;
    @Mock NotificationMapper notificationMapper;
    @InjectMocks RefundService service;

    private OrderCancelDTO order(String status, String impUid, int pay, int usedPoint) {
        OrderCancelDTO o = new OrderCancelDTO();
        o.setOrderId(1L);
        o.setBuyerId(10L);
        o.setMerchantUid("KOBO_1");
        o.setImpUid(impUid);
        o.setOrderStatus(status);
        o.setPayAmount(pay);
        o.setUsedPoint(usedPoint);
        o.setTotalAmount(pay + usedPoint);
        return o;
    }

    private SettlementDTO settlement(long id, long seller, int net) {
        return SettlementDTO.builder().settlementId(id).sellerId(seller).netAmount(net).build();
    }

    @Test
    @DisplayName("Toss 결제: 정산 회수 + 포인트 복구 + Toss 취소, PG 호출은 마지막")
    void refundToss() {
        when(orderMapper.selectOrderForAdminCancel(1L)).thenReturn(order("PAID", "tviva_key", 7_000, 3_000));
        when(orderMapper.updateOrderStatusToCanceled(1L)).thenReturn(1);
        when(settlementMapper.selectActiveSettlementsByOrder(1L)).thenReturn(List.of(settlement(5L, 20L, 9_000)));
        when(settlementMapper.markSettlementReversed(5L)).thenReturn(1);
        when(gateways.forTransaction("tviva_key")).thenReturn(toss);

        service.refundByAdmin(99L, 1L, "  저작권  문제 ");

        verify(settlementMapper).subtractCreatorBalance(20L, 9_000);
        verify(orderMapper).refundMemberPoint(10L, 3_000);
        verify(orderMapper).recordCancelInfo(1L, "ADMIN", "저작권 문제");   // 공백 정리
        verify(audit).log(eq(99L), eq("ORDER_REFUND"), eq("ORDER"), eq(1L), anyString());
        verify(toss).cancelPayment("tviva_key", "저작권 문제");
        verifyNoInteractions(stripe);
        verify(notificationMapper).insertNotice(20L, "SALE_REFUNDED", null, 9_000);      // 크리에이터: 정산 회수
        verify(notificationMapper).insertNotice(10L, "ORDER_REFUNDED", null, 10_000);    // 구매자: 결제 7,000 + 포인트 3,000
        // PG 취소가 DB 변경보다 뒤에 와야 PG 실패 시 DB 롤백만으로 일관성이 유지됨
        InOrder inOrder = inOrder(orderMapper, toss);
        inOrder.verify(orderMapper).recordCancelInfo(anyLong(), anyString(), anyString());
        inOrder.verify(toss).cancelPayment(anyString(), anyString());
    }

    @Test
    @DisplayName("Stripe 결제(pi_ 로 시작)는 Stripe 로 취소")
    void refundStripe() {
        when(orderMapper.selectOrderForAdminCancel(1L)).thenReturn(order("PAID", "pi_123", 5_000, 0));
        when(orderMapper.updateOrderStatusToCanceled(1L)).thenReturn(1);
        when(settlementMapper.selectActiveSettlementsByOrder(1L)).thenReturn(List.of());
        when(gateways.forTransaction("pi_123")).thenReturn(stripe);

        service.refundByAdmin(99L, 1L, "중복 결제");

        verify(stripe).cancelPayment("pi_123", "중복 결제");
        verifyNoInteractions(toss);
        verify(orderMapper, never()).refundMemberPoint(anyLong(), anyInt());   // 쓴 포인트가 없으면 복구 호출 없음
    }

    @Test
    @DisplayName("포인트 전액 결제는 PG 를 호출하지 않고 포인트만 돌려줌")
    void refundPointOnly() {
        when(orderMapper.selectOrderForAdminCancel(1L)).thenReturn(order("PAID", "POINT_ONLY_KOBO_1", 0, 4_000));
        when(orderMapper.updateOrderStatusToCanceled(1L)).thenReturn(1);
        when(settlementMapper.selectActiveSettlementsByOrder(1L)).thenReturn(List.of());

        service.refundByAdmin(99L, 1L, "고객 요청");

        verify(orderMapper).refundMemberPoint(10L, 4_000);
        verifyNoInteractions(gateways, toss, stripe);
    }

    @Test
    @DisplayName("이미 취소된 주문은 환불 불가 (이중 환불 방지)")
    void alreadyCanceled() {
        when(orderMapper.selectOrderForAdminCancel(1L)).thenReturn(order("CANCELED", "k", 1_000, 0));

        assertThatThrownBy(() -> service.refundByAdmin(99L, 1L, "사유"))
                .isInstanceOf(AdminOpException.class)
                .extracting(e -> ((AdminOpException) e).getMessageKey()).isEqualTo("ad.err.notRefundable");
        verifyNoInteractions(toss, stripe);
    }

    @Test
    @DisplayName("동시에 다른 곳에서 먼저 취소했으면(상태 변경 0행) 환불하지 않음")
    void lostRace() {
        when(orderMapper.selectOrderForAdminCancel(1L)).thenReturn(order("PAID", "k", 1_000, 0));
        when(orderMapper.updateOrderStatusToCanceled(1L)).thenReturn(0);

        assertThatThrownBy(() -> service.refundByAdmin(99L, 1L, "사유")).isInstanceOf(AdminOpException.class);
        verifyNoInteractions(toss, stripe, settlementMapper);
    }

    @Test
    @DisplayName("이미 되돌려진 정산은 두 번 회수하지 않음")
    void noDoubleReverse() {
        when(orderMapper.selectOrderForAdminCancel(1L)).thenReturn(order("PAID", "k", 1_000, 0));
        when(orderMapper.updateOrderStatusToCanceled(1L)).thenReturn(1);
        when(settlementMapper.selectActiveSettlementsByOrder(1L)).thenReturn(List.of(settlement(5L, 20L, 900)));
        when(settlementMapper.markSettlementReversed(5L)).thenReturn(0);
        when(gateways.forTransaction("k")).thenReturn(toss);

        service.refundByAdmin(99L, 1L, "사유");

        verify(settlementMapper, never()).subtractCreatorBalance(anyLong(), any());
    }

    @Test
    @DisplayName("사유가 비어 있으면 거절하고 아무것도 조회하지 않음")
    void reasonRequired() {
        assertThatThrownBy(() -> service.refundByAdmin(99L, 1L, "   ")).isInstanceOf(AdminOpException.class);
        verifyNoInteractions(orderMapper, toss, stripe);
    }

    @Test
    @DisplayName("사유는 200자까지만 저장")
    void reasonTruncated() {
        assertThat(RefundService.normalizeReason("가".repeat(300))).hasSize(200);
    }
}
