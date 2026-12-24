package com.kobo.kobo.service;

import com.kobo.kobo.dto.CreatorStatsDTO;
import com.kobo.kobo.dto.DailySalesDTO;
import com.kobo.kobo.dto.ProductStatDTO;
import com.kobo.kobo.mapper.StatsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 크리에이터 판매 통계 (요약 · 작품별 · 최근 30일 그래프)
@Service
@RequiredArgsConstructor
public class CreatorStatsService {

    public static final int GRAPH_DAYS = 30;

    private final StatsMapper statsMapper;

    @Transactional(readOnly = true)
    public CreatorStatsDTO getSummary(Long sellerId) {
        return statsMapper.selectSummary(sellerId);
    }

    @Transactional(readOnly = true)
    public List<ProductStatDTO> getProductStats(Long sellerId) {
        return statsMapper.selectProductStats(sellerId);
    }

    // 최근 30일을 하루도 빠뜨리지 않고 돌려줌 (판매 없는 날은 0). 막대 높이는 가장 많이 번 날 = 100%
    @Transactional(readOnly = true)
    public List<DailySalesDTO> getDailySales(Long sellerId) {
        return fillDays(statsMapper.selectDailySales(sellerId, GRAPH_DAYS - 1), LocalDate.now(), GRAPH_DAYS);
    }

    // DB 결과(판매가 있는 날만)를 [오늘-(days-1) … 오늘] 전체 날짜로 채우고 높이(%)를 계산 — 순수 계산이라 단위 테스트 대상
    static List<DailySalesDTO> fillDays(List<DailySalesDTO> rows, LocalDate today, int days) {
        Map<LocalDate, DailySalesDTO> byDay = new HashMap<>();
        for (DailySalesDTO r : rows) {
            byDay.put(r.getDay(), r);
        }
        List<DailySalesDTO> result = new ArrayList<>();
        long max = 0;
        for (int i = days - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            DailySalesDTO row = byDay.get(day);
            long gross = row == null ? 0 : row.getGrossAmount();
            max = Math.max(max, gross);          // 범위 안의 날짜만 최댓값에 반영 (오래된 큰 값이 그래프를 납작하게 만들지 않게)
            result.add(new DailySalesDTO(day, row == null ? 0 : row.getSalesCount(), gross, 0));
        }
        for (DailySalesDTO d : result) {
            // 판매가 있으면 아주 작은 막대도 눈에 보이게 최소 4%
            d.setHeightPercent(max == 0 || d.getGrossAmount() == 0 ? 0 : (int) Math.max(4, d.getGrossAmount() * 100 / max));
        }
        return result;
    }
}
