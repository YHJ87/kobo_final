package com.kobo.kobo.service;

import com.kobo.kobo.dto.ReportDTO;
import com.kobo.kobo.dto.ReportTargetDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.AdminMapper;
import com.kobo.kobo.mapper.ReportMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

//작품 신고: 본인 작품·중복·판매 중이 아닌 작품 신고 방지, 관리자 조치/기각 흐름을 확인
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock ReportMapper reportMapper;
    @Mock AdminMapper adminMapper;
    @Mock AuditService audit;
    @InjectMocks ReportService service;

    private ReportTargetDTO target(long seller, String status) {
        ReportTargetDTO t = new ReportTargetDTO();
        t.setProductId(3L);
        t.setSellerId(seller);
        t.setStatus(status);
        return t;
    }

    private String key(Throwable e) {
        return ((AdminOpException) e).getMessageKey();
    }

    @Test
    @DisplayName("정상 신고는 저장됨")
    void ok() {
        when(reportMapper.selectTarget(3L)).thenReturn(target(20L, "ON_SALE"));
        when(reportMapper.countByReporter(3L, 10L)).thenReturn(0);

        service.report(10L, 3L, "COPYRIGHT", "  도용한 그림이에요 ");

        verify(reportMapper).insertReport(3L, 10L, "COPYRIGHT", "도용한 그림이에요");
    }

    @Test
    @DisplayName("본인 작품 · 판매 중이 아닌 작품 · 이미 신고한 작품은 거절")
    void rejected() {
        when(reportMapper.selectTarget(3L)).thenReturn(target(10L, "ON_SALE"));
        assertThatThrownBy(() -> service.report(10L, 3L, "SPAM", null))
                .satisfies(e -> assertThat(key(e)).isEqualTo("report.err.own"));

        when(reportMapper.selectTarget(3L)).thenReturn(target(20L, "HIDDEN"));
        assertThatThrownBy(() -> service.report(10L, 3L, "SPAM", null))
                .satisfies(e -> assertThat(key(e)).isEqualTo("report.err.notFound"));

        when(reportMapper.selectTarget(3L)).thenReturn(target(20L, "ON_SALE"));
        when(reportMapper.countByReporter(3L, 10L)).thenReturn(1);
        assertThatThrownBy(() -> service.report(10L, 3L, "SPAM", null))
                .satisfies(e -> assertThat(key(e)).isEqualTo("report.err.duplicate"));
        verify(reportMapper, never()).insertReport(anyLong(), anyLong(), anyString(), any());
    }

    @Test
    @DisplayName("동시에 두 번 눌려 UNIQUE 키가 막으면 '이미 신고' 로 안내")
    void duplicateKey() {
        when(reportMapper.selectTarget(3L)).thenReturn(target(20L, "ON_SALE"));
        when(reportMapper.countByReporter(3L, 10L)).thenReturn(0);
        doThrow(new DuplicateKeyException("dup")).when(reportMapper).insertReport(3L, 10L, "SPAM", null);

        assertThatThrownBy(() -> service.report(10L, 3L, "SPAM", null))
                .satisfies(e -> assertThat(key(e)).isEqualTo("report.err.duplicate"));
    }

    @Test
    @DisplayName("사유 검증: 목록 밖 값 / 기타인데 내용 없음 / 500자 초과")
    void validation() {
        assertThatThrownBy(() -> service.report(10L, 3L, "HACK", null))
                .satisfies(e -> assertThat(key(e)).isEqualTo("report.err.reason"));
        assertThatThrownBy(() -> service.report(10L, 3L, "OTHER", "  "))
                .satisfies(e -> assertThat(key(e)).isEqualTo("report.err.detailNeeded"));
        assertThatThrownBy(() -> service.report(10L, 3L, "SPAM", "a".repeat(501)))
                .satisfies(e -> assertThat(key(e)).isEqualTo("report.err.detailLong"));
    }

    @Test
    @DisplayName("조치: 작품 중지 + 같은 작품의 대기 신고를 모두 처리 + 작업 기록")
    void takeAction() {
        ReportDTO r = new ReportDTO();
        r.setReportId(1L);
        r.setProductId(3L);
        r.setReason("COPYRIGHT");
        r.setStatus("PENDING");
        when(reportMapper.selectById(1L)).thenReturn(r);
        when(reportMapper.markActionTaken(3L, 99L)).thenReturn(2);

        service.takeAction(99L, 1L);

        verify(adminMapper).blockProduct(3L);
        verify(audit).log(eq(99L), eq("REPORT_ACTION"), eq("PRODUCT"), eq(3L), anyString());
    }

    @Test
    @DisplayName("이미 처리된 신고는 조치·기각 모두 불가")
    void alreadyHandled() {
        ReportDTO r = new ReportDTO();
        r.setReportId(1L);
        r.setProductId(3L);
        r.setStatus("DISMISSED");
        when(reportMapper.selectById(1L)).thenReturn(r);
        assertThatThrownBy(() -> service.takeAction(99L, 1L)).isInstanceOf(AdminOpException.class);
        verify(adminMapper, never()).blockProduct(anyLong());

        when(reportMapper.dismiss(1L, 99L)).thenReturn(0);
        assertThatThrownBy(() -> service.dismiss(99L, 1L)).isInstanceOf(AdminOpException.class);
    }
}
