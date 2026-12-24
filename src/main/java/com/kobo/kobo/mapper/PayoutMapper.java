package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.PayoutDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 정산 지급 요청
@Mapper
public interface PayoutMapper {
    // 잔액이 충분할 때만 차감(묶어 두기). 0 이면 잔액 부족
    int holdBalance(@Param("sellerId") Long sellerId, @Param("amount") Integer amount);
    void restoreBalance(@Param("sellerId") Long sellerId, @Param("amount") Integer amount);
    int countPendingBySeller(@Param("sellerId") Long sellerId);
    Integer selectBalance(@Param("sellerId") Long sellerId);
    void insertPayout(PayoutDTO payout);
    // 처리 대상 한 건을 잠그고 조회
    PayoutDTO selectForUpdate(@Param("payoutId") Long payoutId);
    // REQUESTED 일 때만 상태 변경 (이미 처리됐으면 0)
    int updateStatus(@Param("payoutId") Long payoutId, @Param("status") String status,
                     @Param("adminId") Long adminId, @Param("rejectReason") String rejectReason);
    List<PayoutDTO> selectBySeller(@Param("sellerId") Long sellerId, @Param("limit") int limit);
}
