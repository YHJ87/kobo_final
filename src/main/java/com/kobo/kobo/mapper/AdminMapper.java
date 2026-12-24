package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

// 관리자 화면 조회·작품 중지. 조회 전용이고 값을 바꾸는 건 작품 중지/해제뿐. (환불·지급·신고 처리는 각각의 서비스가 맡음)
@Mapper
public interface AdminMapper {
    AdminStatsDTO selectStats();

    // 거래(주문): status = ALL | PAID | CANCELED, pattern = '%검색어%'(이스케이프 완료) 또는 null
    List<AdminOrderDTO> searchOrders(@Param("status") String status, @Param("pattern") String pattern,
                                     @Param("limit") int limit, @Param("offset") int offset);
    // 주문 상세(작품 목록)
    List<com.kobo.kobo.dto.AdminOrderItemDTO> selectOrderItems(@Param("orderIds") List<Long> orderIds);

    int countOrders(@Param("status") String status, @Param("pattern") String pattern);

    // 회원: role = ALL | ROLE_USER | ROLE_CREATOR | ROLE_ADMIN
    List<AdminMemberDTO> searchMembers(@Param("role") String role, @Param("pattern") String pattern,
                                       @Param("limit") int limit, @Param("offset") int offset);
    int countMembers(@Param("role") String role, @Param("pattern") String pattern);

    // 작품: status = ALL | ON_SALE | HIDDEN | BLOCKED, category = ALL | CHARACTER...
    List<AdminProductDTO> searchProducts(@Param("status") String status, @Param("category") String category,
                                         @Param("pattern") String pattern,
                                         @Param("limit") int limit, @Param("offset") int offset);
    int countProducts(@Param("status") String status, @Param("category") String category, @Param("pattern") String pattern);

    // 회원 정지 / 해제 (바뀐 행 수)
    int suspendMember(@Param("memberId") Long memberId, @Param("reason") String reason);
    int unsuspendMember(@Param("memberId") Long memberId);

    int blockProduct(@Param("productId") Long productId);     // 바뀐 행 수 (이미 중지면 0)
    int unblockProduct(@Param("productId") Long productId);

    List<PointChargeDTO> recentCharges(@Param("limit") int limit);
    List<AdminSettlementDTO> recentSettlements(@Param("limit") int limit);

    // 정산 지급 요청: status = ALL | REQUESTED | PAID | REJECTED
    List<PayoutDTO> searchPayouts(@Param("status") String status, @Param("pattern") String pattern,
                                  @Param("limit") int limit, @Param("offset") int offset);
    int countPayouts(@Param("status") String status, @Param("pattern") String pattern);

    // 작품 신고: status = ALL | PENDING | ACTION_TAKEN | DISMISSED
    List<ReportDTO> searchReports(@Param("status") String status, @Param("pattern") String pattern,
                                  @Param("limit") int limit, @Param("offset") int offset);
    int countReports(@Param("status") String status, @Param("pattern") String pattern);

    // 관리자 작업 기록 (최신순)
    List<AuditLogDTO> searchAudit(@Param("action") String action, @Param("pattern") String pattern,
                                  @Param("limit") int limit, @Param("offset") int offset);
    int countAudit(@Param("action") String action, @Param("pattern") String pattern);
}
