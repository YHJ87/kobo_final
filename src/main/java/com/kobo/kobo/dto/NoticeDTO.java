package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 공지사항
@Data
public class NoticeDTO {
    private Long noticeId;
    private String audience;        // ALL(전체 유저) | USER(일반 회원) | CREATOR(크리에이터 전용)
    private String titleKo;
    private String titleJa;         // 비어 있으면 한국어를 대신 보여줌
    private String contentKo;
    private String contentJa;
    private boolean pinned;
    private boolean published;
    private LocalDateTime publishedAt;
    private boolean showBanner;
    private String bannerLevel;     // INFO | WARN
    private LocalDateTime bannerStart;
    private LocalDateTime bannerEnd;
    private Long createdBy;
    private String createdByNickname;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean fresh;          // 화면용: 내가 아직 안 본 새 공지

    //지금 상단 띠로 보이는 중인지 (관리자 목록 표시용)
    public boolean isBannerLive() {
        LocalDateTime now = LocalDateTime.now();
        return published && showBanner
                && (bannerStart == null || !bannerStart.isAfter(now))
                && (bannerEnd == null || !bannerEnd.isBefore(now));
    }
}
