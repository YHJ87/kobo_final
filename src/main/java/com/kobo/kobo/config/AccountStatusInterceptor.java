package com.kobo.kobo.config;

import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.mapper.MemberMapper;
import com.kobo.kobo.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/*
 이미 로그인한 회원이 정지(탈퇴)되면 다음 요청에서 바로 로그아웃
 로그인할 때만 확인하면 세션이 살아 있는 동안 계속 쓸 수 있어서 요청마다 확인
 요청마다 회원 1건 조회 — 지금 규모엔 충분, 트래픽 커지면 캐시 고려
 */

@Component
@RequiredArgsConstructor
public class AccountStatusInterceptor implements HandlerInterceptor {

    private final MemberMapper memberMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails user) {
            MemberDTO fresh = memberMapper.findById(user.getMemberId());
            String status = fresh == null ? "WITHDRAWN" : fresh.getStatus();
            if ("SUSPENDED".equals(status) || "WITHDRAWN".equals(status)) {
                new SecurityContextLogoutHandler().logout(request, response, auth);
                response.sendRedirect(request.getContextPath() + "/auth/login?"
                        + ("SUSPENDED".equals(status) ? "suspended=true" : "withdrawn=true"));
                return false;
            }
        }
        return true;
    }
}
