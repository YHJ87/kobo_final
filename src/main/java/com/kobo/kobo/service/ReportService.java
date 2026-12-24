package com.kobo.kobo.service;

import com.kobo.kobo.dto.ReportDTO;
import com.kobo.kobo.dto.ReportTargetDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.AdminMapper;
import com.kobo.kobo.mapper.ReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/*
 작품 신고
 회원: 판매 중인 남의 작품을 사유와 함께 1번 신고 (본인 작품·중복 신고 불가)
 관리자: '조치'(작품 판매 중지 + 같은 작품의 대기 신고 전부 조치 완료) 또는 '기각'(그 신고만)
 */

@Service
@RequiredArgsConstructor
public class ReportService {

    static final Set<String> REASONS = Set.of("COPYRIGHT", "INAPPROPRIATE", "SPAM", "OTHER");
    static final int MAX_DETAIL = 500;

    private final ReportMapper reportMapper;
    private final AdminMapper adminMapper;
    private final AuditService auditService;

    @Transactional
    public void report(Long reporterId, Long productId, String reason, String detail) {
        if (reason == null || !REASONS.contains(reason)) {
            throw new AdminOpException("report.err.reason");
        }
        String d = detail == null ? "" : detail.trim();
        if (d.length() > MAX_DETAIL) {
            throw new AdminOpException("report.err.detailLong");
        }
        // 기타(OTHER)는 설명이 있어야 의미가 있음
        if ("OTHER".equals(reason) && d.isEmpty()) {
            throw new AdminOpException("report.err.detailNeeded");
        }
        ReportTargetDTO target = reportMapper.selectTarget(productId);
        if (target == null || !"ON_SALE".equals(target.getStatus())) {
            throw new AdminOpException("report.err.notFound");
        }
        if (target.getSellerId().equals(reporterId)) {
            throw new AdminOpException("report.err.own");
        }
        if (reportMapper.countByReporter(productId, reporterId) > 0) {
            throw new AdminOpException("report.err.duplicate");
        }
        try {
            reportMapper.insertReport(productId, reporterId, reason, d.isEmpty() ? null : d);
        } catch (DuplicateKeyException e) {
            // 거의 동시에 두 번 눌린 경우: UNIQUE 키가 막아줌
            throw new AdminOpException("report.err.duplicate");
        }
    }

    // 조치: 작품 판매 중지 + 대기 중인 신고 모두 '조치 완료'
    @Transactional
    public void takeAction(Long adminId, Long reportId) {
        ReportDTO r = reportMapper.selectById(reportId);
        if (r == null) {
            throw new AdminOpException("ad.err.notFound");
        }
        if (!"PENDING".equals(r.getStatus())) {
            throw new AdminOpException("ad.err.alreadyProcessed");
        }
        adminMapper.blockProduct(r.getProductId());       // 이미 중지된 작품이어도 신고는 정리됨
        int handled = reportMapper.markActionTaken(r.getProductId(), adminId);
        auditService.log(adminId, "REPORT_ACTION", "PRODUCT", r.getProductId(),
                "신고 #" + reportId + " (" + r.getReason() + ") → 작품 중지, 신고 " + handled + "건 처리");
    }

    @Transactional
    public void dismiss(Long adminId, Long reportId) {
        ReportDTO r = reportMapper.selectById(reportId);
        if (r == null) {
            throw new AdminOpException("ad.err.notFound");
        }
        if (reportMapper.dismiss(reportId, adminId) == 0) {
            throw new AdminOpException("ad.err.alreadyProcessed");
        }
        auditService.log(adminId, "REPORT_DISMISS", "REPORT", reportId,
                "작품 #" + r.getProductId() + " / " + r.getReason());
    }
}
