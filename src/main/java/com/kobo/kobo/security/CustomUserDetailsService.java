package com.kobo.kobo.security;

import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final MemberMapper memberMapper;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        MemberDTO member = memberMapper.findByEmail(email);
        if (member == null) {
            throw new UsernameNotFoundException("존재하지 않는 계정입니다: " + email);
        }
        return new CustomUserDetails(member);
    }
}