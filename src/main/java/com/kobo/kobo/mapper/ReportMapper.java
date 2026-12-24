package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.ReportDTO;
import com.kobo.kobo.dto.ReportTargetDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

//작품 신고 (목록 조회는 AdminMapper)
@Mapper
public interface ReportMapper {
    ReportTargetDTO selectTarget(@Param("productId") Long productId);
    int countByReporter(@Param("productId") Long productId, @Param("reporterId") Long reporterId);
    void insertReport(@Param("productId") Long productId, @Param("reporterId") Long reporterId,
                      @Param("reason") String reason, @Param("detail") String detail);
    ReportDTO selectById(@Param("reportId") Long reportId);
    // 한 건 기각 (PENDING 일 때만, 0 이면 이미 처리됨)
    int dismiss(@Param("reportId") Long reportId, @Param("adminId") Long adminId);
    // 조치: 같은 작품의 처리 대기 신고를 전부 '조치 완료'로
    int markActionTaken(@Param("productId") Long productId, @Param("adminId") Long adminId);
}
