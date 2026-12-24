package com.kobo.kobo.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

//관리자 작업 기록 저장 (조회는 AdminMapper)
@Mapper
public interface AuditMapper {
    void insertLog(@Param("adminId") Long adminId, @Param("action") String action,
                   @Param("targetType") String targetType, @Param("targetId") Long targetId,
                   @Param("detail") String detail);
}
