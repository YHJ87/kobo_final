package com.kobo.kobo.config;

import com.kobo.kobo.security.CustomUserDetails;
import com.kobo.kobo.service.NoticeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/*
 모든 화면(GET) 헤더에 필요한 공지 정보를 요청 속성에 넣음
 noticeBars : 지금 상단 띠로 보여줄 공지 (보는 사람의 대상에 맞는 것만)
 noticeUnreadCount : 로그인한 회원이 아직 안 본 새 공지 수 (공지사항 버튼의 표시)
 공지 정보를 못 가져와도 화면 자체는 그대로 보여줌
 */

@Component
@RequiredArgsConstructor
public class NoticeInterceptor implements HandlerInterceptor {

    private final NoticeService noticeService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"GET".equals(request.getMethod())) {
            return true;
        }
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String role = roleOf(auth);
            request.setAttribute("noticeBars", noticeService.activeBanners(role));
            if (auth != null && auth.getPrincipal() instanceof CustomUserDetails user) {
                request.setAttribute("noticeUnreadCount", noticeService.countUnread(user.getMemberId(), role));
            }
        } catch (RuntimeException e) {
            // 공지 표시만 빠지고 화면은 정상으로 보여줌
        }
        return true;
    }

    // 가장 높은 역할 하나만 고름 (ADMIN > CREATOR > USER). 비로그인이면 null
    public static String roleOf(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof CustomUserDetails)) {
            return null;
        }
        String role = "ROLE_USER";
        for (GrantedAuthority a : auth.getAuthorities()) {
            if ("ROLE_ADMIN".equals(a.getAuthority())) return "ROLE_ADMIN";
            if ("ROLE_CREATOR".equals(a.getAuthority())) role = "ROLE_CREATOR";
        }
        return role;
    }
}
