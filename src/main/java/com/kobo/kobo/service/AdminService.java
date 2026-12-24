package com.kobo.kobo.service;

import com.kobo.kobo.dto.*;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.AdminMapper;
import com.kobo.kobo.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

/*
 관리자 화면 서비스. 화면에서 넘어온 검색어·필터·페이지는 전부 여기서 한 번 정리
 (허용된 값만 통과, 길이 제한, 없는 페이지는 마지막 페이지로)
 크리에이터 신청 승인/반려는 CreatorService 를 그대로 가져다 씀
 */

@Service
@RequiredArgsConstructor
public class AdminService {

    private static final int PAGE_SIZE = 20;
    private static final int MAX_KEYWORD = 50;
    private static final int FINANCE_LIMIT = 50;

    private static final Set<String> ORDER_STATUS = Set.of("ALL", "PAID", "CANCELED");
    private static final Set<String> ROLES = Set.of("ALL", "ROLE_USER", "ROLE_CREATOR", "ROLE_ADMIN");
    private static final Set<String> PRODUCT_STATUS = Set.of("ALL", "ON_SALE", "HIDDEN", "BLOCKED", "DELETED");
    private static final Set<String> CATEGORIES = Set.of("ALL", "CHARACTER", "BACKGROUND", "COSTUME", "OTHER");

    private static final Set<String> PAYOUT_STATUS = Set.of("ALL", "REQUESTED", "PAID", "REJECTED");
    private static final Set<String> INQUIRY_STATUS = Set.of("ALL", "OPEN", "ANSWERED");
    private static final Set<String> REPORT_STATUS = Set.of("ALL", "PENDING", "ACTION_TAKEN", "DISMISSED");
    // 작업 기록 필터 선택지 (화면 드롭다운 순서)
    public static final List<String> AUDIT_ACTION_LIST = List.of("PRODUCT_BLOCK", "PRODUCT_UNBLOCK", "ORDER_REFUND",
            "PAYOUT_PAID", "PAYOUT_REJECTED", "REPORT_ACTION", "REPORT_DISMISS", "CREATOR_APPROVE", "CREATOR_REJECT",
            "MEMBER_SUSPEND", "MEMBER_UNSUSPEND", "INQUIRY_ANSWER", "NOTICE_CREATE", "NOTICE_UPDATE", "NOTICE_DELETE", "REVIEW_HIDE", "REVIEW_RESTORE");
    private static final Set<String> AUDIT_ACTIONS = new java.util.HashSet<>(AUDIT_ACTION_LIST);
    static {
        AUDIT_ACTIONS.add("ALL");
    }

    private final AdminMapper adminMapper;
    private final AuditService auditService;
    private final NotificationMapper notificationMapper;   // 판매 중지 알림
    private final com.kobo.kobo.mapper.InquiryMapper inquiryMapper;   // 문의 목록

    @Transactional(readOnly = true)
    public AdminStatsDTO getStats() {
        return adminMapper.selectStats();
    }

    @Transactional(readOnly = true)
    public AdminPageDTO<AdminOrderDTO> searchOrders(String q, String status, String pageParam) {
        String s = pick(status, ORDER_STATUS);
        AdminPageDTO<AdminOrderDTO> result = page(q, s, null, pageParam,
                p -> adminMapper.countOrders(s, p),
                (p, pg) -> adminMapper.searchOrders(s, p, PAGE_SIZE, (pg - 1) * PAGE_SIZE));
        // 상세 보기용 작품 목록을 한 번에 붙임
        List<AdminOrderDTO> orders = result.getItems();
        if (orders != null && !orders.isEmpty()) {
            java.util.Map<Long, AdminOrderDTO> byId = new java.util.HashMap<>();
            orders.forEach(o -> byId.put(o.getOrderId(), o));
            for (com.kobo.kobo.dto.AdminOrderItemDTO it : adminMapper.selectOrderItems(new java.util.ArrayList<>(byId.keySet()))) {
                AdminOrderDTO o = byId.get(it.getOrderId());
                if (o != null) o.getItems().add(it);
            }
        }
        return result;
    }

    @Transactional(readOnly = true)
    public AdminPageDTO<AdminMemberDTO> searchMembers(String q, String role, String pageParam) {
        String r = pick(role, ROLES);
        return page(q, r, null, pageParam,
                p -> adminMapper.countMembers(r, p),
                (p, pg) -> adminMapper.searchMembers(r, p, PAGE_SIZE, (pg - 1) * PAGE_SIZE));
    }

    @Transactional(readOnly = true)
    public AdminPageDTO<AdminProductDTO> searchProducts(String q, String status, String category, String pageParam) {
        String s = pick(status, PRODUCT_STATUS);
        String c = pick(category, CATEGORIES);
        return page(q, s, c, pageParam,
                p -> adminMapper.countProducts(s, c, p),
                (p, pg) -> adminMapper.searchProducts(s, c, p, PAGE_SIZE, (pg - 1) * PAGE_SIZE));
    }

    @Transactional(readOnly = true)
    public List<PointChargeDTO> getRecentCharges() {
        return adminMapper.recentCharges(FINANCE_LIMIT);
    }

    @Transactional(readOnly = true)
    public List<AdminSettlementDTO> getRecentSettlements() {
        return adminMapper.recentSettlements(FINANCE_LIMIT);
    }

    // 누가 했는지 남기려고 adminId 를 받음. 실제로 바뀐 경우(1행)에만 기록
    @Transactional
    public void blockProduct(Long adminId, Long productId) {
        if (adminMapper.blockProduct(productId) == 1) {
            auditService.log(adminId, "PRODUCT_BLOCK", "PRODUCT", productId, "관리자 판매 중지");
            notificationMapper.insertForProductSeller("PRODUCT_BLOCKED", productId);   // 판매자에게 알림
        }
    }

    // 회원 정지 / 해제. 사유 필수, 본인·관리자 계정은 불가. 로그인 중이어도 다음 요청에서 로그아웃됨
    @Transactional
    public void suspendMember(Long adminId, Long memberId, String reason) {
        String r = reason == null ? "" : reason.trim().replaceAll("\\s+", " ");
        if (r.isEmpty()) {
            throw new AdminOpException("ad.err.reasonRequired");
        }
        if (r.length() > 200) {
            r = r.substring(0, 200);
        }
        if (adminId.equals(memberId) || adminMapper.suspendMember(memberId, r) == 0) {
            throw new AdminOpException("ad.err.cannotSuspend");
        }
        auditService.log(adminId, "MEMBER_SUSPEND", "MEMBER", memberId, "회원 정지 / 사유: " + r);
    }

    @Transactional
    public void unsuspendMember(Long adminId, Long memberId) {
        if (adminMapper.unsuspendMember(memberId) == 1) {
            auditService.log(adminId, "MEMBER_UNSUSPEND", "MEMBER", memberId, "회원 정지 해제");
        }
    }

    @Transactional
    public void unblockProduct(Long adminId, Long productId) {
        if (adminMapper.unblockProduct(productId) == 1) {
            auditService.log(adminId, "PRODUCT_UNBLOCK", "PRODUCT", productId, "중지 해제 (숨김으로 복귀)");
        }
    }

    // 정산 지급 요청 / 작품 신고 / 작업 기록 목록
    @Transactional(readOnly = true)
    public AdminPageDTO<PayoutDTO> searchPayouts(String q, String status, String pageParam) {
        String s = pick(status, PAYOUT_STATUS);
        return page(q, s, null, pageParam,
                p -> adminMapper.countPayouts(s, p),
                (p, pg) -> adminMapper.searchPayouts(s, p, PAGE_SIZE, (pg - 1) * PAGE_SIZE));
    }

    // 문의 목록 (제목·닉네임·이메일 검색 + 답변 상태 필터)
    @Transactional(readOnly = true)
    public AdminPageDTO<com.kobo.kobo.dto.InquiryDTO> searchInquiries(String q, String status, String pageParam) {
        String s = pick(status, INQUIRY_STATUS);
        return page(q, s, null, pageParam,
                p -> inquiryMapper.count(s, p),
                (p, pg) -> inquiryMapper.search(s, p, PAGE_SIZE, (pg - 1) * PAGE_SIZE));
    }

    @Transactional(readOnly = true)
    public AdminPageDTO<ReportDTO> searchReports(String q, String status, String pageParam) {
        String s = pick(status, REPORT_STATUS);
        return page(q, s, null, pageParam,
                p -> adminMapper.countReports(s, p),
                (p, pg) -> adminMapper.searchReports(s, p, PAGE_SIZE, (pg - 1) * PAGE_SIZE));
    }

    @Transactional(readOnly = true)
    public AdminPageDTO<AuditLogDTO> searchAudit(String q, String action, String pageParam) {
        String a = pick(action, AUDIT_ACTIONS);
        return page(q, a, null, pageParam,
                p -> adminMapper.countAudit(a, p),
                (p, pg) -> adminMapper.searchAudit(a, p, PAGE_SIZE, (pg - 1) * PAGE_SIZE));
    }

    // ---- 공통 ----------------------------------------------------------

    // 목록 공통 처리: 검색어 정리 → 개수 → 페이지 보정 → 목록 조회
    private <T> AdminPageDTO<T> page(String q, String filter, String filter2, String pageParam,
                                     java.util.function.Function<String, Integer> counter,
                                     BiFunction<String, Integer, List<T>> finder) {
        String keyword = q == null ? "" : q.trim().replaceAll("\\s+", " ");
        if (keyword.length() > MAX_KEYWORD) {
            keyword = keyword.substring(0, MAX_KEYWORD).trim();
        }
        String pattern = keyword.isEmpty() ? null
                : "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";

        int total = counter.apply(pattern);
        int totalPages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.min(Math.max(parsePage(pageParam), 1), totalPages);

        AdminPageDTO<T> result = new AdminPageDTO<>();
        result.setItems(total == 0 ? List.of() : finder.apply(pattern, page));
        result.setTotalCount(total);
        result.setPage(page);
        result.setSize(PAGE_SIZE);
        result.setTotalPages(totalPages);
        result.setQ(keyword);
        result.setFilter(filter);
        result.setFilter2(filter2);
        return result;
    }

    private String pick(String value, Set<String> allowed) {
        return value != null && allowed.contains(value) ? value : "ALL";
    }

    private int parsePage(String pageParam) {
        try {
            return Integer.parseInt(pageParam == null ? "1" : pageParam.trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
