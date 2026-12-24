package com.kobo.kobo.service;

import com.kobo.kobo.dto.DailySalesDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 판매 그래프용 날짜 채우기·막대 높이 계산 (순수 계산이라 DB 없이 검증)
class CreatorStatsServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 6);

    @Test
    @DisplayName("판매 없는 날도 포함해 항상 30일, 오래된 날 → 오늘 순서")
    void fillsEveryDay() {
        List<DailySalesDTO> result = CreatorStatsService.fillDays(List.of(), TODAY, 30);

        assertThat(result).hasSize(30);
        assertThat(result.get(0).getDay()).isEqualTo(TODAY.minusDays(29));
        assertThat(result.get(29).getDay()).isEqualTo(TODAY);
        assertThat(result).allMatch(d -> d.getHeightPercent() == 0 && d.getSalesCount() == 0);
    }

    @Test
    @DisplayName("가장 많이 번 날이 100%, 나머지는 비례, 아주 작은 값도 최소 4%")
    void heights() {
        List<DailySalesDTO> rows = List.of(
                new DailySalesDTO(TODAY, 2, 10_000, 0),
                new DailySalesDTO(TODAY.minusDays(1), 1, 5_000, 0),
                new DailySalesDTO(TODAY.minusDays(2), 1, 100, 0));

        List<DailySalesDTO> result = CreatorStatsService.fillDays(rows, TODAY, 30);

        assertThat(result.get(29).getHeightPercent()).isEqualTo(100);
        assertThat(result.get(28).getHeightPercent()).isEqualTo(50);
        assertThat(result.get(27).getHeightPercent()).isEqualTo(4);
        assertThat(result.get(29).getSalesCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("범위 밖(30일보다 오래된) 날짜는 그래프에 나오지 않음")
    void outOfRangeIgnored() {
        List<DailySalesDTO> rows = List.of(new DailySalesDTO(TODAY.minusDays(40), 1, 9_000, 0));

        List<DailySalesDTO> result = CreatorStatsService.fillDays(rows, TODAY, 30);

        assertThat(result).hasSize(30).allMatch(d -> d.getSalesCount() == 0);
    }
}
