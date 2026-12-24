package com.kobo.kobo.dto;

import lombok.Data;
import java.util.List;

//대시보드의 최근 30일 추이. TOP 5
@Data
public class DashboardInsightDTO {
    private List<DailySalesDTO> salesDaily;     // 하루 거래액 (salesCount = 주문 수)
    private List<DailySalesDTO> signupDaily;    // 하루 가입자 (grossAmount 자리에 가입자 수)
    private long salesTotal;                    // 30일 거래액 합
    private int salesOrders;                    // 30일 주문 수
    private int signupTotal;                    // 30일 가입자 합
    private List<AdminTopDTO> topProducts;
    private List<AdminTopDTO> topCreators;
}
