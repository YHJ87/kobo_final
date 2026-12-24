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
2. 테이블 만들기: 스키마 SQL 파일은 이 저장소에 들어 있지 않습니다. [데이터베이스 설계서](https://yhj87.github.io/KOBO/docs/database.html?lang=ko)의 테이블 정의를 보고 19개 테이블을 먼저 만들어야 합니다.
3. 설정 파일: `src/main/resources/application-example.properties` 를 같은 폴더에 `application-local.properties` 로 복사해서 DB 계정과 테스트 키를 채웁니다. (이 파일은 `.gitignore` 에 들어 있어 Git 에 올라가지 않습니다)
   - 환경 변수로 넣어도 됩니다: `DB_USERNAME`, `DB_PASSWORD`, `TOSS_CLIENT_KEY`, `TOSS_SECRET_KEY`, `STRIPE_SECRET_KEY`, `UPLOAD_DIR`
4. 실행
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
| `PayoutServiceTest` | 잔액 묶기, 최소 금액, 반려 시 복구, 중복 처리 방지 |
| `PaymentGatewaysTest` | 거래 키로 PG 선택 |
| `ReportServiceTest` · `CreatorStatsServiceTest` · `ChargePolicyTest` | 신고 처리, 판매 통계, 충전 적립률 |

아직 없는 것: 주문·구매자 취소(`OrderService`)와 포인트 충전(`PointChargeService`) 단위 테스트, 컨트롤러·보안 설정 통합 테스트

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
```

## DB 스키마

19개 테이블입니다. 돈이 오가는 핵심 테이블은 `member`(포인트·정산 잔액), `orders`, `order_item`, `settlement`, `payout_request`, `point_charge` 입니다.
전체 정의는 [데이터베이스 설계서](https://yhj87.github.io/KOBO/docs/database.html?lang=ko), 테이블 관계는 [ERD](https://yhj87.github.io/KOBO/docs/erd.html?lang=ko)에 있습니다.

> `orders.imp_uid` 는 처음 설계할 때 붙인 이름이 남은 컬럼입니다. 지금은 토스 `paymentKey` 와 Stripe `pi_…` 를 저장합니다.

## 알고 있는 한계

- 같은 Stripe 결제의 완료 주소가 거의 동시에 두 번 불리면, 두 번째 요청이 '저장 실패'로 처리돼 이미 저장된 주문의 결제까지 자동 취소될 수 있습니다.
- 포인트 충전에 쓴 Stripe 결제인지 구분하지 않아서, 같은 금액의 작품 주문에 다시 쓰일 수 있습니다. 결제하는 사이 작품이 판매 중지되면 주문도 자동 취소도 되지 않습니다.
- 관리자 환불과 첫 다운로드(구매확정)가 겹치면, 환불은 됐는데 판매자 정산금은 회수되지 않을 수 있습니다.
- 자동 취소까지 실패하면 에러 로그만 남습니다.
- 주문·장바구니·회원가입의 서버 안내 문구는 한국어로만 나옵니다.
- 결제 확정은 성공 URL 리다이렉트 기준입니다. 결제 직후 브라우저를 닫는 경우를 위해 웹훅 수신이 필요합니다.
- 환율은 고정값(10원 = 1엔, 최소 50엔)입니다.
- 일부 테이블에 FK 제약이 없고, 문자 정렬 규칙(collation)이 섞여 있습니다.

## AI 활용

개발 과정에서 Claude(AI)를 보조 도구로 썼습니다. 어디까지 맡겼고 무엇을 직접 판단했는지 적어 둡니다.

### AI의 도움을 받은 부분

- 문서: 포트폴리오 사이트와 설계서 4종의 HTML 작성, 코드 주석 문장 정리
- 데이터: DDL 정리, 시연용 더미 데이터와 더미 이미지 생성
- 코드: 코드 리뷰에서 지적받은 부분의 수정 구현 (구매자 취소 순서, 포인트 차감 결과 확인, `PaymentGateways`, CSRF 활성화, 테스트 보강). 처리 순서와 규칙을 정한 과정은 아래에 적었습니다.

### 직접 판단한 부분

- **나라별 결제사 분리와 정산 규칙**
  - 두 나라에 같은 결제 화면을 맞추기보다, 각 나라 사용자에게 익숙한 수단(원화는 토스페이먼츠, 엔화는 Stripe Checkout)을 쓰기로 정했습니다. 결제사가 달라도 환불·정산 코드는 같게 쓰도록 `PaymentGateway`로 묶었습니다.
  - 수수료 10%, 최소 출금 1만 원, '첫 다운로드 = 구매확정'은 직접 정했습니다. 디지털 파일은 받은 뒤 돌려받을 수 없어서, 단순 변심 환불이나 정산 분쟁이 생기지 않는 기준을 찾았습니다.
- **돈이 오가는 순서**
  - 관리자 환불을 만들면서 결제사에 보낸 취소는 되돌릴 수 없다는 걸 알고, '주문 잠금(`SELECT … FOR UPDATE`) → 조건부 UPDATE → 정산 회수·포인트 복구 → 결제 취소는 마지막' 순서를 정했습니다.
  - 구매자 취소에는 처음에 이 순서를 적용하지 못했습니다. 코드 리뷰에서 지적받은 뒤 같은 순서로 맞추고, 승인 후 저장이 실패하면 결제를 자동 취소하도록 했습니다. 구현은 AI의 도움을 받았고, 순서가 맞는지는 직접 확인했습니다. (이 부분의 단위 테스트는 아직 없습니다)
- **AI 답변을 그대로 쓰지 않은 곳**
  - 토스 `windowTarget` 오류는 블로그나 AI 답변만으로는 해결되지 않아서, 공식 문서의 버전별 변경 사항과 실제 요청을 대조해 원인을 찾았습니다.
  - 관리자 환불의 순서와 '0건이면 중단'은 `RefundServiceTest`로 확인합니다. `imp_uid` 같은 초기 설계의 흔적과 웹훅 미구현·고정 환율 같은 한계도 숨기지 않고 문서에 남겼습니다.
