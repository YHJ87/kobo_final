package com.kobo.kobo.service;

import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.MemberMapper;
import com.kobo.kobo.mapper.PayoutMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 회원 탈퇴 (본인)
 - 비밀번호를 한 번 더 확인
 - 정산 잔액이 남아 있거나 지급 요청이 처리 대기 중이면 탈퇴할 수 없어요(돈이 걸린 상태로 사라지지 않게)
 - 행을 지우지 않고 개인정보만 비식별화. 주문·정산 기록은 회계상 남음
 - 크리에이터면 올린 작품은 모두 '삭제(숨김)' 처리됨. 이미 구매한 사람은 계속 받을 수 있음
 - 관리자 계정은 탈퇴할 수 없음
 */

@Service
@RequiredArgsConstructor
public class WithdrawalService {

    private final MemberMapper memberMapper;
    private final PayoutMapper payoutMapper;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void withdraw(Long memberId, String rawPassword) {
        MemberDTO m = memberMapper.findById(memberId);
        if (m == null || !"ACTIVE".equals(nzStatus(m.getStatus()))) {
            throw new AdminOpException("wd.err.notAllowed");
        }
        if ("ROLE_ADMIN".equals(m.getRole())) {
            throw new AdminOpException("wd.err.admin");
        }
        if (rawPassword == null || !passwordEncoder.matches(rawPassword, m.getPassword())) {
            throw new AdminOpException("wd.err.password");
        }
        int balance = m.getCreatorBalance() == null ? 0 : m.getCreatorBalance();
        if (balance != 0 || payoutMapper.countPendingBySeller(memberId) > 0) {
            throw new AdminOpException("wd.err.balance");
        }
        if (memberMapper.withdrawMember(memberId) == 0) {
            throw new AdminOpException("wd.err.notAllowed");
        }
        memberMapper.softDeleteProductsOfSeller(memberId);
        memberMapper.deleteCartItemsOfMember(memberId);
    }

    private static String nzStatus(String s) {
        return s == null ? "ACTIVE" : s;
    }
}
