package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.PointChargeDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

// 포인트 충전 기록 + 포인트 지급
@Mapper
public interface PointMapper {
    PointChargeDTO findChargeByMerchantUid(@Param("merchantUid") String merchantUid);

    // merchant_uid 가 UNIQUE 라서 같은 결제가 두 번 들어오면 DuplicateKeyException 이 남 (서비스가 처리)
    void insertCharge(PointChargeDTO charge);

    void addPoint(@Param("memberId") Long memberId, @Param("point") int point);

    List<PointChargeDTO> findRecentCharges(@Param("memberId") Long memberId, @Param("limit") int limit);
}
