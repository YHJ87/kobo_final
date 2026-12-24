package com.kobo.kobo.config;

import com.kobo.kobo.mapper.NotificationMapper;
import com.kobo.kobo.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/*
 헤더의 종 아이콘에 '안 읽은 알림 수'를 보여주기 위해, 화면(GET) 요청마다 로그인한 회원의 안 읽은 알림 수를
 요청 속성(unreadNotificationCount)에 넣음. 로그인하지 않았으면 아무것도 하지 않음
 (모델이 아니라 요청 속성에 넣어서, 리다이렉트 주소에 값이 따라붙는 일이 없음. 템플릿에서는 ${unreadNotificationCount} 로 읽음)
 */

@Component
@RequiredArgsConstructor
public class NotificationInterceptor implements HandlerInterceptor {

    private final NotificationMapper notificationMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"GET".equals(request.getMethod())) {
            return true;
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails user) {
            try {
                request.setAttribute("unreadNotificationCount", notificationMapper.countUnread(user.getMemberId()));
            } catch (RuntimeException e) {
                // 알림 수를 못 가져와도 화면 자체는 보여줌 (헤더의 숫자만 빠짐)
            }
        }
        return true;
    }
}
