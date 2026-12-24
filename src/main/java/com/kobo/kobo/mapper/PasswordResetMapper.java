package com.kobo.kobo.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

// 비밀번호 재설정 토큰 (해시만 저장)
@Mapper
public interface PasswordResetMapper {
    void insertToken(@Param("memberId") Long memberId, @Param("tokenHash") String tokenHash, @Param("minutes") int minutes);
    // 최근 N초 안에 이 회원에게 만든 토큰 수 (메일 연타 방지)
    int countRecent(@Param("memberId") Long memberId, @Param("seconds") int seconds);
    // 아직 안 쓰였고 만료 전인 토큰이면 그 회원 번호, 아니면 null (화면 표시용 확인)
    Long findValidMemberId(@Param("tokenHash") String tokenHash);
    // 사용 처리: 한 번만 1을 돌려줌 (재사용·동시 사용 방지)
    int consume(@Param("tokenHash") String tokenHash);
    // 이 회원의 남은 토큰을 모두 사용 처리 (새 링크를 보내거나 비밀번호를 바꾼 뒤)
    void invalidateAll(@Param("memberId") Long memberId);
}
