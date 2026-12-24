package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.MemberDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberMapper {
    // 회원가입 저장
    void insertMember(MemberDTO member);

    // 이메일로 회원 조회 (로그인 & 이메일 중복확인용)
    MemberDTO findByEmail(String email);

    // 닉네임 중복확인용
    int countByNickname(String nickname);

    // 회원번호로 조회
    MemberDTO findById(Long memberId);

    // 내 닉네임을 뺀 중복 확인 (닉네임을 안 바꾸고 저장할 때 '중복'으로 걸리지 않게)
    int countByNicknameExceptMember(@Param("nickname") String nickname, @Param("memberId") Long memberId);

    // 프로필(닉네임·소개글·사진·헤더 색) 저장
    void updateProfile(MemberDTO member);

    // 비밀번호 변경 (이미 BCrypt 로 암호화된 값을 넘김)
    // 회원 탈퇴(개인정보 비식별화) / 작품 일괄 삭제 / 장바구니 비우기
    int withdrawMember(@Param("memberId") Long memberId);
    int softDeleteProductsOfSeller(@Param("memberId") Long memberId);
    int deleteCartItemsOfMember(@Param("memberId") Long memberId);

    void updatePassword(@Param("memberId") Long memberId, @Param("password") String encodedPassword);
}
