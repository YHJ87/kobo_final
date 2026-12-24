package com.kobo.kobo.service;

import com.kobo.kobo.dto.MemberDTO;
import com.kobo.kobo.mapper.MemberMapper;
import com.kobo.kobo.mapper.PasswordResetMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

// 비밀번호 찾기(이메일 인증)
//
// 1) requestReset : 이메일을 받아 일회용 링크를 메일로 보냄
// *       - 가입된 이메일이든 아니든 화면에는 똑같이 '보냄'라고 보여줌 (가입 여부가 새어 나가지 않게)
// *       - 같은 회원에게 60초 안에 또 요청하면 메일을 다시 보내지 않음 (메일 폭탄 방지)
// *       - 새 링크를 보내면 이전 링크는 못 쓰게 됨
// *  2) resetPassword : 링크의 토큰이 유효(미사용·30분 이내)할 때만 새 비밀번호로 바꿈. 토큰은 한 번만 쓸 수 있음
// *
// * 토큰은 SecureRandom 32바이트(URL 안전 문자열)이고, DB에는 SHA-256 해시만 저장
// * 오류는 '문구 키'(pr.err.*)로 던짐

@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final int VALID_MINUTES = 30;
    private static final int COOLDOWN_SECONDS = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberMapper memberMapper;
    private final PasswordResetMapper passwordResetMapper;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;

    // 메일 속 링크의 주소 기준. 요청 헤더(Host)를 믿지 않고 설정값을 써서, 남이 링크를 엉뚱한 사이트로 만들 수 없음
    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    @Transactional
    public void requestReset(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        MemberDTO member = memberMapper.findByEmail(email.trim());
        if (member == null) {
            return;   // 없는 이메일도 똑같이 조용히 끝냄
        }
        if (passwordResetMapper.countRecent(member.getMemberId(), COOLDOWN_SECONDS) > 0) {
            return;
        }
        passwordResetMapper.invalidateAll(member.getMemberId());

        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        passwordResetMapper.insertToken(member.getMemberId(), sha256(token), VALID_MINUTES);

        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        mailService.sendPasswordReset(member.getEmail(), base + "/auth/reset?token=" + token, VALID_MINUTES);
    }

    // 링크가 아직 쓸 수 있는지 (재설정 화면을 보여줄지 판단)
    @Transactional(readOnly = true)
    public boolean isTokenValid(String token) {
        return token != null && !token.isBlank() && passwordResetMapper.findValidMemberId(sha256(token)) != null;
    }

    @Transactional
    public void resetPassword(String token, String newPassword, String confirm) {
        if (newPassword == null || newPassword.length() < 4 || newPassword.length() > 20) {
            throw new IllegalArgumentException("pr.err.pwLength");     // 가입 때와 같은 규칙(4~20자)
        }
        if (!newPassword.equals(confirm)) {
            throw new IllegalArgumentException("pr.err.pwMismatch");
        }
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("pr.err.invalid");
        }
        String hash = sha256(token);
        Long memberId = passwordResetMapper.findValidMemberId(hash);
        // consume 이 1을 돌려줘야 내가 이 토큰을 처음(그리고 유일하게) 쓴 것
        if (memberId == null || passwordResetMapper.consume(hash) != 1) {
            throw new IllegalArgumentException("pr.err.invalid");
        }
        memberMapper.updatePassword(memberId, passwordEncoder.encode(newPassword));
        passwordResetMapper.invalidateAll(memberId);   // 남아 있던 다른 링크도 모두 무효
    }

    private static String sha256(String value) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
