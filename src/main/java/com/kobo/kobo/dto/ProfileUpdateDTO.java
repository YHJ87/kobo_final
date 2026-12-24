package com.kobo.kobo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/*
 프로필 수정 폼 입력값
 오류 문구는 화면(템플릿)에서 한국어/일본어로 보여주기 때문에, 여기 message 는 로그·백업용
 */

@Data
public class ProfileUpdateDTO {

    @NotBlank(message = "닉네임을 입력해 주세요.")
    @Size(min = 2, max = 15, message = "닉네임은 2자 이상 15자 이하로 입력해 주세요.")   // 회원가입과 같은 규칙
    private String nickname;

    @Size(max = 150, message = "소개글은 150자 이하로 입력해 주세요.")
    private String bio;

    // 허용된 색 이름만 통과 (CSS 클래스명으로 쓰이므로 임의 문자열이 들어오면 안 됨)
    @Pattern(regexp = "strawberry|butter|mint|lilac", message = "올바른 헤더 색이 아닙니다.")
    private String coverColor;

    // 체크하면 현재 프로필 사진을 지우고 기본 아바타로 돌아감
    private boolean removeImage;
}
