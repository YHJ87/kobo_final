package com.kobo.kobo.service;

import com.kobo.kobo.mapper.AuditMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/*
 관리자 작업 기록
 기록은 '작업과 같은 트랜잭션'에 묶어요(MANDATORY): 작업이 롤백되면 기록도 같이 사라지고,
 기록만 남고 작업이 없는 / 작업만 있고 기록이 없는 상태가 생기지 않음
 */

@Service
@RequiredArgsConstructor
public class AuditService {

    private static final int MAX_DETAIL = 300;

    private final AuditMapper auditMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void log(Long adminId, String action, String targetType, Long targetId, String detail) {
        String d = detail;
        if (d != null && d.length() > MAX_DETAIL) {
            d = d.substring(0, MAX_DETAIL);
        }
        auditMapper.insertLog(adminId, action, targetType, targetId, d);
    }
}
