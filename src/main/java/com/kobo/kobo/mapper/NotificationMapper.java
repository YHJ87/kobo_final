package com.kobo.kobo.mapper;

import com.kobo.kobo.dto.NotificationDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

// 알림 (생성은 ProductMapper / OrderMapper 가 함: 신작 · 판매)
@Mapper
public interface NotificationMapper {
    List<NotificationDTO> findByMember(@Param("memberId") Long memberId, @Param("limit") int limit);
    int countUnread(@Param("memberId") Long memberId);
    NotificationDTO findOne(@Param("notificationId") Long notificationId, @Param("memberId") Long memberId);
    void markRead(@Param("notificationId") Long notificationId, @Param("memberId") Long memberId);
    void markAllRead(@Param("memberId") Long memberId);

    // 시스템 알림 (지급 완료·반려, 환불 등). 작품·금액이 필요 없으면 null
    void insertNotice(@Param("memberId") Long memberId, @Param("type") String type,
                      @Param("productId") Long productId, @Param("amount") Integer amount);

    // 작품 판매자에게 알림 (관리자 판매 중지)
    void insertForProductSeller(@Param("type") String type, @Param("productId") Long productId);
}
