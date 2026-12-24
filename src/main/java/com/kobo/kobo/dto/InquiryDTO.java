package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

//1:1 문의 (회원이 쓰고 관리자가 답변)
@Data
public class InquiryDTO {
    private Long inquiryId;
    private Long memberId;
    private String memberNickname;     // 관리자 화면용
    private String memberEmail;        // 관리자 화면용
    private String category;           // ACCOUNT | PAYMENT | PRODUCT | CREATOR | BUG | OTHER
    private String title;
    private String content;
    private String status;             // OPEN | ANSWERED
    private String answer;
    private String answeredByNickname;
    private LocalDateTime answeredAt;
    private LocalDateTime createdAt;
}
