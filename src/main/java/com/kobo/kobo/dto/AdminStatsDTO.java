package com.kobo.kobo.dto;

import lombok.Data;

// 관리자 대시보드 숫자들 (금액은 모두 원 단위)
@Data
public class AdminStatsDTO {
    private int memberCount;            // 전체 회원
    private int creatorCount;           // 크리에이터 수
    private int pendingApplications;    // 승인 대기 중인 크리에이터 신청
    private int productCount;           // 전체 작품
    private int onSaleCount;            // 판매 중 작품
    private int blockedCount;           // 관리자가 중지한 작품
    private int todayOrders;            // 오늘 결제 완료 주문 수
    private long todaySales;            // 오늘 거래액 (작품 금액 합, 포인트 사용분 포함)
    private int monthOrders;            // 이번 달 결제 완료 주문 수
    private long monthSales;            // 이번 달 거래액
    private long monthCharge;           // 이번 달 포인트 충전 결제액
    private long monthFee;              // 이번 달 플랫폼 수수료 수익 (구매확정된 건 기준)
    private long creatorBalanceTotal;   // 크리에이터들에게 쌓인 정산 대기 잔액 합계
    private int pendingPayouts;          // 처리 대기 중인 정산 지급 요청 수
    private long pendingPayoutAmount;    // 그 금액 합계
    private int pendingInquiries;        // 답변 대기 중인 문의 수
    private int pendingReports;          // 처리 대기 중인 작품 신고 수
    private long pointBalanceTotal;     // 회원들이 가진 포인트 합계 (아직 안 쓴 포인트 = 부채 성격)
}
