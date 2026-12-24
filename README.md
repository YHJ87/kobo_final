# Kobo — 한·일 디지털 작품 마켓

**한국어** | [日本語](README.ja.md)

캐릭터·배경·의상 같은 디지털 작품을 사고파는 마켓입니다.
한국 사용자는 **토스페이먼츠(원화)**, 일본 사용자는 **Stripe(엔화)** 로 결제하고, 판매 금액은 수수료 10%를 뺀 뒤 크리에이터에게 정산됩니다.

- 개발: 유현지 (개인 프로젝트, 2026.12.01 ~ 12.18 / 이후 코드 리뷰 반영)
- 시연 영상: [YouTube 재생목록 (9편)](https://www.youtube.com/playlist?list=PLcXRn7KqmVDI)

## 핵심 구현

| 주제 | 내용 | 코드 |
|---|---|---|
| 결제 금액 재검증 | 브라우저가 보낸 금액은 믿지 않고 DB 가격으로 다시 계산해 PG 승인 금액과 비교 | `OrderService`, `StripePaymentGateway` |
| 중복 처리 방지 | 포인트 충전은 주문번호(`merchant_uid`) UNIQUE + 처리 전 조회 + `DuplicateKeyException` 처리로 같은 결제를 한 번만 반영 | `PointChargeService` |
| 취소·환불 순서 | 주문 행 잠금(`SELECT … FOR UPDATE`) → 조건부 UPDATE(0건이면 중단) → 정산 회수·포인트 복구 → **PG 취소는 맨 마지막**. PG 실패 시 DB 전체 롤백 | `OrderService.cancelOrder`, `RefundService` |
| 동시 요청 | 잔액 차감은 `WHERE balance >= ?` 조건부 UPDATE 한 문장. 결과 0건이면 예외 | `OrderMapper.deductMemberPoint`, `PayoutMapper.holdBalance` |
| 자동 취소 | PG 승인 뒤 주문 저장이 실패하면 결제를 자동 취소 | `OrderService.cancelAfterFailure` |
| PG 연동 | `PaymentGateway` 인터페이스 + `PaymentGateways` 가 `getProviderCode()` 로 PG 선택. 환불 코드는 결제사를 몰라도 됨 | `payment/` |

## 기술 스택

Java 21 · Spring Boot 4.0 · Spring Security · MyBatis · MySQL 8 · Thymeleaf · Gradle
결제: Toss Payments SDK v2 + 승인 API, Stripe Checkout Session

## 실행 방법

**필요한 것**: JDK 21, MySQL 8, 토스페이먼츠·Stripe **테스트 키**

1. DB 만들기
   ```sql
   CREATE DATABASE kobo_db DEFAULT CHARACTER SET utf8mb4;
   ```
2. 테이블 만들기: `db/schema.sql` 실행 (19개 테이블)
3. (선택) 시연용 데이터: `db/dummy_data.sql` 실행
   - **기존 데이터를 모두 지우고** 다시 넣습니다. 모든 계정 비밀번호는 `kobo1234!`
   - 관리자 `admin@kobo.test`, 크리에이터 `momo@kobo.test`, 구매자 `sakura@kobo.test` 등
4. 설정 파일: `src/main/resources/application-example.properties` 를 같은 폴더에 `application-local.properties` 로 복사해서 DB 계정과 테스트 키를 채웁니다. (이 파일은 `.gitignore` 에 들어 있어 Git 에 올라가지 않습니다)
   - 환경 변수로 넣어도 됩니다: `DB_USERNAME`, `DB_PASSWORD`, `TOSS_CLIENT_KEY`, `TOSS_SECRET_KEY`, `STRIPE_SECRET_KEY`, `UPLOAD_DIR`
5. 실행
   ```bash
   ./gradlew bootRun
   ```
   http://localhost:8081 에서 확인

## 테스트

```bash
./gradlew test
```

JUnit 5 + Mockito 단위 테스트입니다. (`KoboApplicationTests` 는 실제 DB 연결이 필요합니다)

| 대상 | 확인하는 것 |
|---|---|
| `RefundServiceTest` | PG별 취소 호출, PG 취소가 마지막인지, 정산 회수, 이중 환불 방지 |
| `OrderServiceTest` | 포인트 차감이 승인보다 먼저인지, 차감 0건이면 중단, 구매자 취소 순서, 저장 실패 시 보상 취소 |
| `PayoutServiceTest` | 잔액 묶기, 최소 금액, 반려 시 복구, 중복 처리 방지 |
| `PaymentGatewaysTest` | 거래 키로 PG 선택 |
| `ReportServiceTest` · `CreatorStatsServiceTest` · `ChargePolicyTest` | 신고 처리, 판매 통계, 충전 적립률 |

아직 없는 것: 포인트 충전(`PointChargeService`), 컨트롤러·보안 설정 통합 테스트

## 폴더 구조

```
src/main/java/com/kobo/kobo
├── controller/   HTTP 요청 처리 (20)
├── service/      비즈니스 로직 · 트랜잭션 (26)
├── mapper/       MyBatis 매퍼 인터페이스 (19)
├── dto/          계층 간 데이터 전달 객체 (43)
├── payment/      PG 연동 (PaymentGateway, Toss, Stripe)
├── config/ · security/   Spring Security, 인터셉터
└── exception/
src/main/resources
├── mapper/       MyBatis XML (19)
└── templates/    Thymeleaf 화면
db/               schema.sql, dummy_data.sql
```

## DB 스키마

19개 테이블입니다. 돈이 오가는 핵심 테이블은 `member`(포인트·정산 잔액), `orders`, `order_item`, `settlement`, `payout_request`, `point_charge` 입니다.
전체 정의는 `db/schema.sql`, 설명과 ERD는 포트폴리오의 설계서에 있습니다.

> `orders.imp_uid` 는 처음 설계할 때 붙인 이름이 남은 컬럼입니다. 지금은 토스 `paymentKey` 와 Stripe `pi_…` 를 저장합니다.

## 알고 있는 한계

- 결제 확정은 성공 URL 리다이렉트 기준입니다. 결제 직후 브라우저를 닫는 경우를 위해 웹훅 수신이 필요합니다.
- 환율은 고정값(10원 = 1엔, 최소 50엔)입니다.
- 일부 테이블에 FK 제약이 없고, 문자 정렬 규칙(collation)이 섞여 있습니다.

## AI 활용

이 프로젝트는 Claude(AI)를 활용해 만들었습니다. 어디까지 AI에 맡겼고 무엇을 직접 판단했는지 적어 둡니다.

### AI에 맡긴 부분

- 포트폴리오 사이트와 설계서 4종(요구사항·시스템·DB·ERD)의 HTML 작성
- DDL 정리, 시연용 더미 데이터와 더미 이미지 생성
- 코드 주석 문장 정리
- 코드 리뷰에서 나온 수정의 구현 보조: 구매자 취소 순서(PG 취소 마지막), 포인트 차감 결과 확인, `PaymentGateways`, CSRF 활성화, 테스트 보강

### 직접 판단한 부분

<!-- ✍️ 본인이 직접 채워 주세요. 아래 질문을 참고해서, 실제로 직접 정하거나 해결한 것만 남기고 이 주석은 지우세요.
  - 왜 국가별로 PG를 나눴나 (토스 / Stripe)
  - 수수료 10%, 최소 지급 1만 원, '첫 다운로드 = 구매확정' 같은 규칙을 누가 어떻게 정했나
  - 토스 windowTarget 오류처럼 직접 원인을 찾은 문제
  - AI가 낸 코드를 그대로 쓰지 않고 고친 부분, 리뷰에서 지적받은 걸 이해하고 확인한 방법
-->
