package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.CreatorStatsDTO;
import com.kobo.kobo.dto.DailySalesDTO;
import com.kobo.kobo.dto.ProductStatDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 크리에이터 판매 통계 (본인 작품만)
@Mapper
public interface StatsMapper {
    CreatorStatsDTO selectSummary(@Param("sellerId") Long sellerId);
    List<ProductStatDTO> selectProductStats(@Param("sellerId") Long sellerId);
    List<DailySalesDTO> selectDailySales(@Param("sellerId") Long sellerId, @Param("days") int days);
}
