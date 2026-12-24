package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 크리에이터 공개 프로필에 보여줄 정보. 이메일·잔액 같은 비공개 값은 일부러 넣지 않았음
@Data
public class CreatorProfileDTO {
    private Long memberId;
    private String nickname;
    private String bio;
    private String profileImage;
    private String coverColor;
    private LocalDateTime createdAt;
    private int followerCount;
    private int productCount;
}
