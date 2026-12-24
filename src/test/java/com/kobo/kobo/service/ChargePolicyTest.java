package com.kobo.kobo.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

 // 포인트 충전 적립 정책: 기준 금액 경계값과 내림 처리를 확인
class ChargePolicyTest {

    @ParameterizedTest(name = "{0}원 → 적립률 {1}%, 적립 {2}P")
    @CsvSource({
            "1000,0,0", "2000,0,0",
            "3000,1,30", "4000,1,40",
            "5000,2,100", "9000,2,180",
            "10000,3,300", "30000,5,1500",
            "50000,7,3500", "100000,10,10000", "500000,10,50000"
    })
    @DisplayName("금액별 적립률과 적립 포인트")
    void rateAndBonus(int amount, int rate, int bonus) {
        assertThat(ChargePolicy.rateFor(amount)).isEqualTo(rate);
        assertThat(ChargePolicy.bonusFor(amount)).isEqualTo(bonus);
    }

    @Test
    @DisplayName("5,000원 충전 = 5,000P + 100P")
    void totalPoint() {
        var option = ChargePolicy.optionFor(5_000);
        assertThat(option.getBonusPoint()).isEqualTo(100);
        assertThat(option.getTotalPoint()).isEqualTo(5_100);
    }

    @ParameterizedTest(name = "{0}원 허용 여부 = {1}")
    @CsvSource({"0,false", "999,false", "1000,true", "1500,false", "500000,true", "501000,false", "-1000,false"})
    @DisplayName("충전 금액은 1,000원 단위, 1,000~500,000원만 허용")
    void validAmount(int amount, boolean valid) {
        assertThat(ChargePolicy.isValidAmount(amount)).isEqualTo(valid);
    }
}
