package com.kobo.kobo.service;

import com.kobo.kobo.dto.ChargeOptionDTO;

import java.util.List;

/*
  포인트 충전 정책 — 1P = 1원이고, 결제 금액이 클수록 적립률이 올라감

  3,000원 이상 1% · 5,000원 이상 2% · 10,000원 이상 3% · 30,000원 이상 5% · 50,000원 이상 7% · 100,000원 이상 10%
  예) 5,000원 결제 → 5,000P + 적립 100P(2%) = 5,100P

  정책을 바꾸고 싶으면 아래 TIERS(기준 금액, 적립률)만 고치면 충전 화면의 표·버튼·실제 지급이 모두 같이 바뀜
  적립은 소수점 이하를 버려요(내림). 이 클래스는 상태가 없어서 어디서든 같은 결과가 나옴
 */

public final class ChargePolicy {

    public static final int MIN_AMOUNT = 1_000;      // 최소 충전 금액
    public static final int MAX_AMOUNT = 500_000;    // 1회 최대 충전 금액
    public static final int UNIT = 1_000;            // 충전은 1,000원 단위

    // 금액 버튼으로 보여줄 추천 금액
    public static final List<Integer> PRESETS = List.of(3_000, 5_000, 10_000, 30_000, 50_000, 100_000);

    // (기준 금액, 적립률 %) — 위에서부터 오름차순
    private static final int[][] TIERS = {
            {3_000, 1}, {5_000, 2}, {10_000, 3}, {30_000, 5}, {50_000, 7}, {100_000, 10}
    };

    private ChargePolicy() {}

    // 충전 금액이 허용 범위·단위인지
    public static boolean isValidAmount(int amount) {
        return amount >= MIN_AMOUNT && amount <= MAX_AMOUNT && amount % UNIT == 0;
    }

    // 이 금액에 적용되는 적립률(%)
    public static int rateFor(int amount) {
        int rate = 0;
        for (int[] t : TIERS) {
            if (amount >= t[0]) rate = t[1];
        }
        return rate;
    }

    // 적립 포인트 (내림)
    public static int bonusFor(int amount) {
        return (int) ((long) amount * rateFor(amount) / 100);
    }

    public static ChargeOptionDTO optionFor(int amount) {
        int bonus = bonusFor(amount);
        return new ChargeOptionDTO(amount, rateFor(amount), bonus, amount + bonus);
    }

    // 금액 버튼용 목록
    public static List<ChargeOptionDTO> presetOptions() {
        return PRESETS.stream().map(ChargePolicy::optionFor).toList();
    }

    // 적립률 표용 목록 (기준 금액별)
    public static List<ChargeOptionDTO> tierOptions() {
        return java.util.Arrays.stream(TIERS).map(t -> optionFor(t[0])).toList();
    }
}
