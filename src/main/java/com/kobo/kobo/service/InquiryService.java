package com.kobo.kobo.service;

import com.kobo.kobo.dto.InquiryDTO;
import com.kobo.kobo.exception.AdminOpException;
import com.kobo.kobo.mapper.InquiryMapper;
import com.kobo.kobo.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/*
 1:1 문의
 회원: 문의 작성(종류·제목·내용) / 내 문의 목록·상세 / 관리자 답변 확인
 관리자: 답변 달기 (작업 기록 + 문의자에게 알림). 답변은 문의당 1번
 도배 방지: 답변 대기 중인 문의는 한 사람당 최대 MAX_OPEN 건까지
 */

@Service
@RequiredArgsConstructor
public class InquiryService {

    public static final Set<String> CATEGORIES = Set.of("ACCOUNT", "PAYMENT", "PRODUCT", "CREATOR", "BUG", "OTHER");
    static final int MAX_TITLE = 100;
    static final int MAX_CONTENT = 2000;
    static final int MAX_ANSWER = 2000;
    static final int MAX_OPEN = 5;

    private final InquiryMapper inquiryMapper;
    private final AuditService auditService;
    private final NotificationMapper notificationMapper;

    @Transactional
    public void create(Long memberId, String category, String title, String content) {
        if (category == null || !CATEGORIES.contains(category)) {
            throw new AdminOpException("inq.err.category");
        }
        String t = clean(title);
        String c = content == null ? "" : content.trim();
        if (t.isEmpty() || c.isEmpty()) {
            throw new AdminOpException("inq.err.required");
        }
        if (t.length() > MAX_TITLE || c.length() > MAX_CONTENT) {
            throw new AdminOpException("inq.err.tooLong");
        }
        if (inquiryMapper.countOpenByMember(memberId) >= MAX_OPEN) {
            throw new AdminOpException("inq.err.tooMany");
        }
        inquiryMapper.insert(memberId, category, t, c);
    }

    @Transactional(readOnly = true)
    public List<InquiryDTO> listMine(Long memberId) {
        return inquiryMapper.findByMember(memberId);
    }

    // 내 문의만 돌려줌. 없거나 남의 문의면 null
    @Transactional(readOnly = true)
    public InquiryDTO getMine(Long inquiryId, Long memberId) {
        return inquiryMapper.findOwned(inquiryId, memberId);
    }

    @Transactional
    public void answer(Long adminId, Long inquiryId, String answer) {
        String a = answer == null ? "" : answer.trim();
        if (a.isEmpty()) {
            throw new AdminOpException("inq.err.answerRequired");
        }
        if (a.length() > MAX_ANSWER) {
            throw new AdminOpException("inq.err.tooLong");
        }
        if (inquiryMapper.answer(inquiryId, adminId, a) == 0) {
            throw new AdminOpException("inq.err.alreadyAnswered");
        }
        auditService.log(adminId, "INQUIRY_ANSWER", "INQUIRY", inquiryId, "문의 답변");
        Long memberId = inquiryMapper.findMemberId(inquiryId);
        notificationMapper.insertNotice(memberId, "INQUIRY_ANSWERED", null, null);
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }
}
