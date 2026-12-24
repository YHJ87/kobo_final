package com.kobo.kobo.dto;

import lombok.Data;
import java.time.LocalDateTime;

// 알림 1건. 문구는 type + 작품 정보로 화면에서 한/일로 만듦
@Data
public class NotificationDTO {
    private Long notificationId;
    private Long memberId;
    // NEW_PRODUCT | SALE | PAYOUT_PAID | PAYOUT_REJECTED | PRODUCT_BLOCKED | SALE_REFUNDED | ORDER_REFUNDED
    private String type;
    private Long productId;         // 작품과 무관한 알림은 null
    private Integer amount;         // 지급·환불 금액(원). 없으면 null
    private boolean read;           // is_read
    private LocalDateTime createdAt;

    // 조인 값 (작품 · 크리에이터)
    private String productTitle;
    private String productTitleJa;
    private String sellerNickname;
}
