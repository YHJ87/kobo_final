package com.kobo.kobo.service;

import com.kobo.kobo.dto.AdminPageDTO;
import com.kobo.kobo.dto.NoticeDTO;
import com.kobo.kobo.dto.NoticeForm;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.NoticeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/*
 공지사항
 대상(audience): ALL(전체 유저) / USER(일반 회원) / CREATOR(크리에이터 전용)
  - 보는 사람별로 볼 수 있는 공지: 비로그인=ALL, 일반 회원=ALL+USER, 크리에이터=ALL+CREATOR, 관리자=전부
 새 공지 알림: 알림을 회원 수만큼 만들지 않고, 회원별 '마지막으로 공지를 본 시각'과 공지의 공개 시각을 비교해서 셈
 관리자: 작성·수정·삭제·숨김/공개 (전부 작업 기록이 남음)
 */

@Service
@RequiredArgsConstructor
public class NoticeService {

    public static final Set<String> AUDIENCES = Set.of("ALL", "USER", "CREATOR");
    private static final Set<String> ADMIN_FILTER = Set.of("ANY", "ALL", "USER", "CREATOR");
    static final int PAGE_SIZE = 10;
    static final int ADMIN_PAGE_SIZE = 15;
    static final int MAX_TITLE = 100;
    static final int MAX_CONTENT = 5000;

    private final NoticeMapper noticeMapper;
    private final AuditService auditService;

    // 역할 → 볼 수 있는 공지 대상. role 은 'ROLE_ADMIN' 같은 값이고, 비로그인이면 null
    public static List<String> audiencesFor(String role) {
        if ("ROLE_ADMIN".equals(role)) return List.of("ALL", "USER", "CREATOR");
        if ("ROLE_CREATOR".equals(role)) return List.of("ALL", "CREATOR");
        if ("ROLE_USER".equals(role)) return List.of("ALL", "USER");
        return List.of("ALL");
    }

    // ---- 공개 ----------------------------------------------------------------

    // 공지 목록 한 페이지. 로그인한 회원이면 안 읽은 '새 공지'에 fresh 표시가 붙음 (목록을 열어도 읽음 처리되진 않음)
    @Transactional(readOnly = true)
    public AdminPageDTO<NoticeDTO> listPublic(String role, Long memberId, String pageParam) {
        List<String> aud = audiencesFor(role);
        int total = noticeMapper.countPublic(aud);
        int totalPages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.min(Math.max(parse(pageParam), 1), totalPages);
        List<NoticeDTO> items = total == 0 ? List.of() : noticeMapper.listPublic(aud, memberId, PAGE_SIZE, (page - 1) * PAGE_SIZE);

        AdminPageDTO<NoticeDTO> result = new AdminPageDTO<>();
        result.setItems(items);
        result.setTotalCount(total);
        result.setPage(page);
        result.setSize(PAGE_SIZE);
        result.setTotalPages(totalPages);
        return result;
    }

    // '모두 읽음': 중요 공지(WARN)를 뺀 나머지를 읽음 처리. 중요 공지는 직접 열어 봐야 읽음이 됨
    @Transactional
    public void markAllRead(Long memberId) {
        noticeMapper.touchChecked(memberId);
    }

    // 공지를 열어 본 기록 (중요 공지의 읽음은 이것으로만 처리됨)
    @Transactional
    public void markRead(Long memberId, Long noticeId) {
        noticeMapper.markRead(memberId, noticeId);
    }

    // 공지 1건. 볼 수 없는 공지(숨김·다른 대상)는 null. 관리자는 숨김 공지도 미리 볼 수 있음
    @Transactional(readOnly = true)
    public NoticeDTO getPublic(Long noticeId, String role) {
        if ("ROLE_ADMIN".equals(role)) {
            return noticeMapper.findById(noticeId);
        }
        return noticeMapper.findPublic(noticeId, audiencesFor(role));
    }

    //헤더의 '새 공지' 표시용 개수
    @Transactional(readOnly = true)
    public int countUnread(Long memberId, String role) {
        return noticeMapper.countUnread(memberId, audiencesFor(role));
    }

    @Transactional(readOnly = true)
    public List<NoticeDTO> activeBanners(String role) {
        return noticeMapper.activeBanners(audiencesFor(role));
    }

    // ---- 관리자 ----------------------------------------------------------------

    @Transactional(readOnly = true)
    public AdminPageDTO<NoticeDTO> searchAdmin(String q, String audience, String pageParam) {
        String aud = audience != null && ADMIN_FILTER.contains(audience) ? audience : "ANY";
        String keyword = q == null ? "" : q.trim().replaceAll("\\s+", " ");
        if (keyword.length() > 50) keyword = keyword.substring(0, 50).trim();
        String pattern = keyword.isEmpty() ? null
                : "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        int total = noticeMapper.countAdmin(aud, pattern);
        int totalPages = Math.max(1, (total + ADMIN_PAGE_SIZE - 1) / ADMIN_PAGE_SIZE);
        int page = Math.min(Math.max(parse(pageParam), 1), totalPages);

        AdminPageDTO<NoticeDTO> result = new AdminPageDTO<>();
        result.setItems(total == 0 ? List.of() : noticeMapper.searchAdmin(aud, pattern, ADMIN_PAGE_SIZE, (page - 1) * ADMIN_PAGE_SIZE));
        result.setTotalCount(total);
        result.setPage(page);
        result.setSize(ADMIN_PAGE_SIZE);
        result.setTotalPages(totalPages);
        result.setQ(keyword);
        result.setFilter(aud);
        return result;
    }

    @Transactional(readOnly = true)
    public NoticeDTO getForEdit(Long noticeId) {
        return noticeMapper.findById(noticeId);
    }

    @Transactional
    public Long create(Long adminId, NoticeForm form) {
        NoticeDTO n = toDto(form);
        n.setCreatedBy(adminId);
        noticeMapper.insert(n);
        auditService.log(adminId, "NOTICE_CREATE", "NOTICE", n.getNoticeId(), "공지 등록 / 대상: " + n.getAudience());
        return n.getNoticeId();
    }

    @Transactional
    public void update(Long adminId, Long noticeId, NoticeForm form) {
        NoticeDTO n = toDto(form);
        n.setNoticeId(noticeId);
        if (noticeMapper.update(n) == 0) {
            throw new AdminOpException("ntc.err.notFound");
        }
        auditService.log(adminId, "NOTICE_UPDATE", "NOTICE", noticeId, "공지 수정 / 대상: " + n.getAudience());
    }

    @Transactional
    public void delete(Long adminId, Long noticeId) {
        if (noticeMapper.delete(noticeId) == 1) {
            auditService.log(adminId, "NOTICE_DELETE", "NOTICE", noticeId, "공지 삭제");
        }
    }

    @Transactional
    public void setPublished(Long adminId, Long noticeId, boolean published) {
        if (noticeMapper.setPublished(noticeId, published) == 1) {
            auditService.log(adminId, "NOTICE_UPDATE", "NOTICE", noticeId, published ? "공지 공개" : "공지 숨김");
        }
    }

    //폼 검증 + 정리
    NoticeDTO toDto(NoticeForm f) {
        if (f.getAudience() == null || !AUDIENCES.contains(f.getAudience())) {
            throw new AdminOpException("ntc.err.audience");
        }
        String titleKo = oneLine(f.getTitleKo());
        String contentKo = f.getContentKo() == null ? "" : f.getContentKo().trim();
        if (titleKo.isEmpty()) throw new AdminOpException("ntc.err.title");
        if (contentKo.isEmpty()) throw new AdminOpException("ntc.err.content");
        String titleJa = oneLine(f.getTitleJa());
        String contentJa = f.getContentJa() == null ? "" : f.getContentJa().trim();
        if (titleKo.length() > MAX_TITLE || titleJa.length() > MAX_TITLE
                || contentKo.length() > MAX_CONTENT || contentJa.length() > MAX_CONTENT) {
            throw new AdminOpException("ntc.err.tooLong");
        }
        boolean banner = f.isShowBanner();
        LocalDateTime start = f.getBannerStart();
        LocalDateTime end = f.getBannerEnd();
        if (banner) {
            // 끝나는 시각이 없는 띠는 잊고 계속 떠 있게 되니까 꼭 정하게 함
            if (end == null || (start != null && end.isBefore(start))) {
                throw new AdminOpException("ntc.err.banner");
            }
            if (start == null) start = LocalDateTime.now();
        } else {
            start = null;
            end = null;
        }
        NoticeDTO n = new NoticeDTO();
        n.setAudience(f.getAudience());
        n.setTitleKo(titleKo);
        n.setTitleJa(titleJa.isEmpty() ? null : titleJa);
        n.setContentKo(contentKo);
        n.setContentJa(contentJa.isEmpty() ? null : contentJa);
        n.setPinned(f.isPinned());
        n.setPublished(f.isPublished());
        n.setShowBanner(banner);
        n.setBannerLevel("WARN".equals(f.getBannerLevel()) ? "WARN" : "INFO");
        n.setBannerStart(start);
        n.setBannerEnd(end);
        return n;
    }

    private static String oneLine(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static int parse(String p) {
        try {
            return Integer.parseInt(p == null ? "1" : p.trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
