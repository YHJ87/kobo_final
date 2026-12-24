package com.kobo.kobo.security;

import com.kobo.kobo.dto.MemberDTO;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

@Getter
public class CustomUserDetails implements UserDetails {

    private final MemberDTO member;

    public CustomUserDetails(MemberDTO member) {
        this.member = member;
    }

    public Long getMemberId() {
        return member.getMemberId();
    }

    public String getNickname() {
        return member.getNickname();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(member.getRole()));
    }

    @Override
    public String getPassword() {
        return member.getPassword();
    }

    @Override
    public String getUsername() {
        return member.getEmail();
    }

    // 관리자 정지(SUSPENDED) 회원은 잠긴 계정, 탈퇴(WITHDRAWN) 회원은 사용 중지 계정으로 처리해서 로그인을 막음
    // status 가 비어 있는 오래된 데이터는 정상으로 봄
    @Override
    public boolean isAccountNonLocked() {
        return !"SUSPENDED".equals(member.getStatus());
    }

    @Override
    public boolean isEnabled() {
        return !"WITHDRAWN".equals(member.getStatus());
    }
}