package com.kobo.kobo.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

// 관리자 공지 작성/수정 폼 (체크박스는 체크하면 true)
@Data
public class NoticeForm {
    private String audience = "ALL";
    private String titleKo;
    private String titleJa;
    private String contentKo;
    private String contentJa;
    private boolean pinned;
    private boolean published = true;
    private boolean showBanner;
    private String bannerLevel = "INFO";
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime bannerStart;
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime bannerEnd;
}
