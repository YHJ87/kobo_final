package com.kobo.kobo.service;

import com.kobo.kobo.dto.PayoutDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.NotificationMapper;
import com.kobo.kobo.mapper.PayoutMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/*
 정산 지급 요청
  신청 : 잔액을 '차감해서 묶어' 두고 요청 기록 (같은 잔액으로 두 번 신청 불가)
  지급 : 관리자가 실제로 입금한 뒤 '지급 완료' 표시 (잔액은 이미 빠져 있으니 그대로 확정)
  반려 : 사유와 함께 반려하고 묶어 둔 잔액을 되돌려줌
 상태 변경은 'REQUESTED 일 때만' 되는 조건부 UPDATE 라서, 두 관리자가 동시에 처리해도 한 번만 반영됨
 (이 프로젝트는 실제 송금을 하지 않음: '지급 완료'는 관리자가 계좌로 입금한 걸 기록하는 단계)
 */

@Service
@RequiredArgsConstructor
public class PayoutService {

    // 최소 신청 금액 (소액 신청이 쌓이는 걸 막음)
    public static final int MIN_AMOUNT = 10_000;
    static final int MAX_BANK = 20;
    static final int MAX_HOLDER = 30;
    static final int MIN_NUMBER = 6;      // 하이픈 제외 최소 자릿수
    static final int MAX_NUMBER = 30;
    static final int MAX_REASON = 200;
    private static final int HISTORY_LIMIT = 20;

    private final PayoutMapper payoutMapper;
    private final AuditService auditService;
    private final NotificationMapper notificationMapper;   // 지급 결과 알림

    @Transactional
    public void request(Long sellerId, Integer amount, String bank, String holder, String accountNumber) {
        // 칸별 검증 (공백 정리 후 길이/형식 확인) — 형식이 틀리면 DB 는 건드리지 않음
        String b = clean(bank);
        String h = clean(holder);
        String n = clean(accountNumber);
        if (b.isEmpty() || b.length() > MAX_BANK) {
            throw new AdminOpException("settle.err.bank");
        }
        if (h.isEmpty() || h.length() > MAX_HOLDER) {
            throw new AdminOpException("settle.err.holder");
        }
        if (!n.matches("[0-9-]{" + MIN_NUMBER + "," + MAX_NUMBER + "}") || n.replace("-", "").length() < MIN_NUMBER) {
            throw new AdminOpException("settle.err.number");
        }
        if (amount == null || amount < MIN_AMOUNT) {
            throw new AdminOpException("settle.err.minAmount");
        }
        // 잔액 확인과 차감을 한 문장으로 (잔액이 모자라면 0행)
        if (payoutMapper.holdBalance(sellerId, amount) == 0) {
            throw new AdminOpException("settle.err.balance");
        }
        PayoutDTO p = new PayoutDTO();
        p.setSellerId(sellerId);
        p.setAmount(amount);
        p.setAccountMemo(formatAccount(b, h, n));
        payoutMapper.insertPayout(p);
    }

    // 관리자 화면에 보이는 입금 정보 한 줄: "국민은행 123-45-678901 (홍길동)"
    static String formatAccount(String bank, String holder, String number) {
        return bank + " " + number + " (" + holder + ")";
    }

    private static String clean(String v) {
        return v == null ? "" : v.trim().replaceAll("\\s+", " ");
    }

    @Transactional
    public void markPaid(Long adminId, Long payoutId) {
        PayoutDTO p = load(payoutId);
        if (payoutMapper.updateStatus(payoutId, "PAID", adminId, null) == 0) {
            throw new AdminOpException("ad.err.alreadyProcessed");
        }
        auditService.log(adminId, "PAYOUT_PAID", "PAYOUT", payoutId,
                "크리에이터 #" + p.getSellerId() + " / " + p.getAmount() + "원");
        notificationMapper.insertNotice(p.getSellerId(), "PAYOUT_PAID", null, p.getAmount());
    }

    @Transactional
    public void reject(Long adminId, Long payoutId, String reason) {
        String r = reason == null ? "" : reason.trim().replaceAll("\\s+", " ");
        if (r.isEmpty()) {
            throw new AdminOpException("ad.err.reasonRequired");
        }
        if (r.length() > MAX_REASON) {
            r = r.substring(0, MAX_REASON);
        }
        PayoutDTO p = load(payoutId);
        if (payoutMapper.updateStatus(payoutId, "REJECTED", adminId, r) == 0) {
            throw new AdminOpException("ad.err.alreadyProcessed");
        }
        payoutMapper.restoreBalance(p.getSellerId(), p.getAmount());   // 묶어 둔 잔액 복구
        auditService.log(adminId, "PAYOUT_REJECTED", "PAYOUT", payoutId,
                "크리에이터 #" + p.getSellerId() + " / " + p.getAmount() + "원 / 사유: " + r);
        notificationMapper.insertNotice(p.getSellerId(), "PAYOUT_REJECTED", null, p.getAmount());
    }

    @Transactional(readOnly = true)
    public List<PayoutDTO> getMyPayouts(Long sellerId) {
        return payoutMapper.selectBySeller(sellerId, HISTORY_LIMIT);
    }

    private PayoutDTO load(Long payoutId) {
        PayoutDTO p = payoutMapper.selectForUpdate(payoutId);
        if (p == null) {
            throw new AdminOpException("ad.err.notFound");
        }
        return p;
    }
}
