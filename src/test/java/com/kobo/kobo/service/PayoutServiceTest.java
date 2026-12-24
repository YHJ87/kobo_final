package com.kobo.kobo.service;

import com.kobo.kobo.dto.PayoutDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.NotificationMapper;
import com.kobo.kobo.mapper.PayoutMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// 정산 지급: 잔액 묶기, 최소 금액, 반려 시 복구, 중복 처리 방지를 확인
@ExtendWith(MockitoExtension.class)
class PayoutServiceTest {

    @Mock PayoutMapper payoutMapper;
    @Mock AuditService audit;
    @Mock NotificationMapper notificationMapper;   // 지급 결과 알림
    @InjectMocks PayoutService service;

    private String key(Throwable e) {
        return ((AdminOpException) e).getMessageKey();
    }

    private PayoutDTO payout(String status) {
        PayoutDTO p = new PayoutDTO();
        p.setPayoutId(7L);
        p.setSellerId(20L);
        p.setAmount(30_000);
        p.setStatus(status);
        return p;
    }

    @Test
    @DisplayName("신청: 잔액을 먼저 묶고(차감) 요청을 저장")
    void requestHoldsBalance() {
        when(payoutMapper.holdBalance(20L, 30_000)).thenReturn(1);

        service.request(20L, 30_000, " 국민은행 ", "홍길동", "123-45-678901");

        verify(payoutMapper).holdBalance(20L, 30_000);
        verify(payoutMapper).insertPayout(any(PayoutDTO.class));
    }

    @Test
    @DisplayName("잔액이 모자라면(조건부 UPDATE 0행) 요청을 저장하지 않음")
    void insufficientBalance() {
        when(payoutMapper.holdBalance(20L, 30_000)).thenReturn(0);

        assertThatThrownBy(() -> service.request(20L, 30_000, "국민은행", "홍길동", "123-45-678901"))
                .isInstanceOf(AdminOpException.class).satisfies(e -> org.assertj.core.api.Assertions.assertThat(key(e)).isEqualTo("settle.err.balance"));
        verify(payoutMapper, never()).insertPayout(any());
    }

    @Test
    @DisplayName("최소 금액 미만 / 금액 없음 / 은행·예금주·계좌번호 형식 오류는 거절 (DB 접근 없음)")
    void validation() {
        assertThatThrownBy(() -> service.request(20L, 9_999, "국민은행", "홍길동", "123-45-678901")).isInstanceOf(AdminOpException.class);
        assertThatThrownBy(() -> service.request(20L, null, "국민은행", "홍길동", "123-45-678901")).isInstanceOf(AdminOpException.class);
        assertThatThrownBy(() -> service.request(20L, 10_000, " ", "홍길동", "123-45-678901"))
                .satisfies(e -> org.assertj.core.api.Assertions.assertThat(key(e)).isEqualTo("settle.err.bank"));
        assertThatThrownBy(() -> service.request(20L, 10_000, "국민은행", "", "123-45-678901"))
                .satisfies(e -> org.assertj.core.api.Assertions.assertThat(key(e)).isEqualTo("settle.err.holder"));
        assertThatThrownBy(() -> service.request(20L, 10_000, "국민은행", "홍길동", "abc-123"))
                .satisfies(e -> org.assertj.core.api.Assertions.assertThat(key(e)).isEqualTo("settle.err.number"));
        assertThatThrownBy(() -> service.request(20L, 10_000, "국민은행", "홍길동", "12-3"))
                .satisfies(e -> org.assertj.core.api.Assertions.assertThat(key(e)).isEqualTo("settle.err.number"));
        verify(payoutMapper, never()).holdBalance(anyLong(), any());
    }

    @Test
    @DisplayName("관리자 화면에 보이는 입금 정보 형식")
    void accountFormat() {
        org.assertj.core.api.Assertions.assertThat(PayoutService.formatAccount("국민은행", "홍길동", "123-45-678901"))
                .isEqualTo("국민은행 123-45-678901 (홍길동)");
    }

    @Test
    @DisplayName("지급 완료: 잔액은 건드리지 않고 상태만 바꿈 + 작업 기록")
    void markPaid() {
        when(payoutMapper.selectForUpdate(7L)).thenReturn(payout("REQUESTED"));
        when(payoutMapper.updateStatus(7L, "PAID", 1L, null)).thenReturn(1);

        service.markPaid(1L, 7L);

        verify(payoutMapper, never()).restoreBalance(anyLong(), any());
        verify(audit).log(eq(1L), eq("PAYOUT_PAID"), eq("PAYOUT"), eq(7L), any());
    }

    @Test
    @DisplayName("이미 처리된 요청은 다시 처리할 수 없음")
    void alreadyProcessed() {
        when(payoutMapper.selectForUpdate(7L)).thenReturn(payout("PAID"));
        when(payoutMapper.updateStatus(7L, "PAID", 1L, null)).thenReturn(0);

        assertThatThrownBy(() -> service.markPaid(1L, 7L)).isInstanceOf(AdminOpException.class);
        verify(audit, never()).log(anyLong(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("반려: 사유 필수, 묶어 둔 잔액을 되돌려줌")
    void rejectRestoresBalance() {
        when(payoutMapper.selectForUpdate(7L)).thenReturn(payout("REQUESTED"));
        when(payoutMapper.updateStatus(7L, "REJECTED", 1L, "계좌 정보 오류")).thenReturn(1);

        service.reject(1L, 7L, " 계좌 정보 오류 ");

        verify(payoutMapper).restoreBalance(20L, 30_000);
    }

    @Test
    @DisplayName("반려 사유가 없으면 거절하고 잔액도 건드리지 않음")
    void rejectNeedsReason() {
        assertThatThrownBy(() -> service.reject(1L, 7L, " ")).isInstanceOf(AdminOpException.class);
        verify(payoutMapper, never()).restoreBalance(anyLong(), any());
        verify(payoutMapper, never()).updateStatus(anyLong(), any(), anyLong(), isNull());
    }
}
