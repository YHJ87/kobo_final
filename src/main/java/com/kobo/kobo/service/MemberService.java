package com.kobo.kobo.service;

import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.dto.MemberSignupDTO;
import com.kobo.kobo.mapper.MemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberService {

    private final MemberMapper memberMapper;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void signup(MemberSignupDTO signupDTO) {
        if (memberMapper.findByEmail(signupDTO.getEmail()) != null) {
            throw new IllegalArgumentException("이미 사용 중인 이메일입니다.");
        }
        if (memberMapper.countByNickname(signupDTO.getNickname()) > 0) {
            throw new IllegalArgumentException("이미 사용 중인 닉네임입니다.");
        }

        MemberDTO member = new MemberDTO();
        member.setEmail(signupDTO.getEmail());
        member.setPassword(passwordEncoder.encode(signupDTO.getPassword())); // 비밀번호 암호화
        member.setNickname(signupDTO.getNickname());

        memberMapper.insertMember(member);
    }
}