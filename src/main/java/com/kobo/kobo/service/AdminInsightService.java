package com.kobo.kobo.service;

import com.kobo.kobo.dto.*;
import com.kobo.kobo.mapper.AdminInsightMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/*
 관리자: 대시보드 추이·TOP 5, 회원 상세 (모두 조회만 함)
 - 그래프는 크리에이터 통계와 같은 계산(CreatorStatsService.fillDays)을 써서, 빈 날도 0 으로 채워 30일을 모두 보여줌
 - TOP 5 는 최근 30일 판매 기준(환불·본인 구매 제외)
 */

@Service
@RequiredArgsConstructor
public class AdminInsightService {

    public static final int DAYS = 30;
    public static final int TOP = 5;
    static final int DETAIL_LIMIT = 10;

    private final AdminInsightMapper insightMapper;

    @Transactional(readOnly = true)
    public DashboardInsightDTO dashboard() {
        LocalDate today = LocalDate.now();
        DashboardInsightDTO d = new DashboardInsightDTO();
        d.setSalesDaily(CreatorStatsService.fillDays(insightMapper.dailySales(DAYS - 1), today, DAYS));
        d.setSignupDaily(CreatorStatsService.fillDays(insightMapper.dailySignups(DAYS - 1), today, DAYS));
        d.setSalesTotal(d.getSalesDaily().stream().mapToLong(DailySalesDTO::getGrossAmount).sum());
        d.setSalesOrders(d.getSalesDaily().stream().mapToInt(DailySalesDTO::getSalesCount).sum());
        d.setSignupTotal(d.getSignupDaily().stream().mapToInt(DailySalesDTO::getSalesCount).sum());
        d.setTopProducts(withBars(insightMapper.topProducts(DAYS - 1, TOP)));
        d.setTopCreators(withBars(insightMapper.topCreators(DAYS - 1, TOP)));
        return d;
    }

    // 1위(가장 많이 번 항목)를 100% 로 두고 나머지 막대 길이를 정함. 순수 계산이라 단위 테스트 대상
    static List<AdminTopDTO> withBars(List<AdminTopDTO> rows) {
        long max = rows.stream().mapToLong(AdminTopDTO::getGrossAmount).max().orElse(0);
        for (AdminTopDTO r : rows) {
            r.setWidthPercent(max <= 0 ? 0 : (int) Math.max(4, r.getGrossAmount() * 100 / max));
        }
        return rows;
    }

    // 회원 상세. 없는 회원이면 null
    @Transactional(readOnly = true)
    public AdminMemberViewDTO memberView(Long memberId) {
        AdminMemberDetailDTO detail = insightMapper.selectMemberDetail(memberId);
        if (detail == null) {
            return null;
        }
        AdminMemberViewDTO v = new AdminMemberViewDTO();
        v.setDetail(detail);
        v.setOrders(insightMapper.memberOrders(memberId, DETAIL_LIMIT));
        v.setProducts(insightMapper.memberProducts(memberId, DETAIL_LIMIT));
        v.setInquiries(insightMapper.memberInquiries(memberId, DETAIL_LIMIT));
        v.setReviews(insightMapper.memberReviews(memberId, DETAIL_LIMIT));
        v.setAudit(insightMapper.memberAudit(memberId, DETAIL_LIMIT));
        return v;
    }
}
