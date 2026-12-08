# 오디션 취소·지원비 반환 — 정책 확정 & 구현 (V89+)

> 기준: develop `8394eb848f457f5eb73267c192497405ac21cc2a`, Flyway **V89** `audition_cancel_refunds.sql` (스키마 변경 없음 — 유상 무기한은 설정·로직만).

## 확정 정책

1. **지원자 자발 철회**(2026-12-08 확정): 지원자는 언제든 본인 지원을 철회할 수 있다(상태 `WITHDRAWN`, V102). 오디션 **모집 마감일 당일까지**(오디션 시간대 기준 날짜 비교, 서버에서만 판정) 철회하면 **결제 수단 그대로 전액 반환**(포인트→포인트, 크레딧→크레딧, 현금 없음, 기획사 취소와 같은 서버 경로·원장 사유 `APPLICANT_WITHDRAWAL_REFUND`). 마감일 이후 철회는 허용하되 **반환 없음**. 1회만 반환(멱등), `application_withdrawals`·감사 로그(`APPLICATION_WITHDRAWN`) 기록. 오디션 시간대 = 기획사 소유자 `users.timezone` → 국가 기본 시간대 → UTC. 철회 후 같은 오디션 재지원은 불가. 법적 청약철회 권리 검토는 별도 → `docs/agent/LEGAL_REVIEW_ITEMS.md`.
2. **기획사 오디션 취소**: 실제 부담 지원비 **전액** 반환, 심사·합격 무관, 중복 반환 금지. `CLOSED`(모집 마감)와 구분 — `CANCELLED`만 반환 트리거.
3. **반환 수단**: 유상→유상, 무상→무상, 포인트→포인트. PG 주문 환불과 분리.
4. **정산**: SALES 귀속 `REFUND` / 마감 월 `settlement_adjustments` + `audition_cancel_settlement_adjustments`.
5. **부분 반환 없음**, 멱등·유니크·트랜잭션으로 이중 반환 방지.
6. **유상 크레딧 유효기간**: 달력 만료 **없음**(초기 운영). `app.application-refund.paid-credit-expiry-days=0`(비활성, 향후 도입용). 신규 구매 lot·오디션 취소 반환 lot **동일** 정책.
7. **유상 lot 복원 순서**: `app.application-refund.paid-lot-extension-days` 기본 **0**(연장 없음). `>0`이면 PAID 복원 lot의 replay 순서만 뒤로 미룸(만료 아님). 무상(FREE) 복원은 항상 `occurred_at≈now`. 기존 `application_credit_refund_restores` 행은 **재기록·단축하지 않음**.
8. **무상 크레딧**: 관리자 지급·FREE_FIRST 소비 정책 기존 유지. 반환 시 FREE bucket.
9. **포인트**: 자동 소멸 로직 없음(`point_expiry_policy` 미사용). 초기 무소멸 운영.
10. **알림**: `AUDITION_CANCEL_REFUND`, 8 UI 언어. **km·uz** 취소/반환 고정 문구 현지화 완료.
11. **기획사 UI**: `AuditionCancelPanel` — 미리보기·사유·실행.
12. **지원자 UI**: 마이 지원 목록·상세·모바일(`myApplications.*`) 반환 상태.
13. **Preview**: `estimateRefund` = 실행과 동일 lot replay(`bucketSplitFromLedger`). `AuditionCancelService.preview`는 read-write 트랜잭션(rebuild).

## 설정 (`application.yml` → `app.application-refund`)

| 키 | 기본 | 의미 |
| --- | --- | --- |
| `withdrawal-refund-until-deadline` | true | 지원자 철회 시 마감일 당일까지만 전액 반환(이 규칙에만 적용, 다른 환불 동작에는 영향 없음) |
| `paid-credit-expiry-days` | 0 | 유상 달력 만료(0=비활성) |
| `paid-lot-extension-days` | 0 | PAID 복원 lot replay 순서 연장 일수 |

환경 변수: `APP_APPLICATION_REFUND_PAID_CREDIT_EXPIRY_DAYS`, `APP_APPLICATION_REFUND_PAID_LOT_EXTENSION_DAYS`.

## 구현 맵

| 영역 | 산출물 |
| --- | --- |
| DB | V89 테이블·인덱스 (변경 없음) |
| API | `GET/POST /api/auditions/{id}/cancel`, Me API 반환 필드 |
| 서비스 | `AuditionCancelService`, `ApplicationRefundService`, `ApplicationRefundViewService` |
| Lot | `JdbcCreditLotStore.rebuild`, `cancelRefundLots` |

## 테스트 (자동)

| ID | 내용 | Suite |
| --- | --- | --- |
| IT-ACR | 취소·반환·preview·동시성·멱등 | `AuditionCancelRefundIT` |
| IT-ACR-ext | PAID 연장 365 오버라이드(nested) | 동일 |
| IT-ACR-default | PAID 복원 즉시(now), 권리 미단축 | 동일 |
| IT-policy | 유상 무기한·포인트 소멸 없음·설정 기본값 | `CreditPaidCreditPolicyIT` |
| IT-settlement | 마감 정산 | `AuditionCancelRefundSettlementIT` |
| FE | 8로케 키 존재 + km/uz 비영문 | `auditionCancelRefundI18n.test.ts` |
| Mobile | web 카탈로그 병합 | `catalog.test.ts` |

## 남은 정책·운영 확인

- 법무: `LEGAL_REVIEW_ITEMS.md` 질문 목록 처리.
- `paid-credit-expiry-days` > 0 도입 시 Flyway·소비 job 별도 PR.
- 지원자 철회 UX: 확인 창에서 환불 여부·금액을 먼저 보여 주고 결과 안내(웹·앱).
- mn/ja/zh 등 취소 문구 품질(이번 범위: km·uz만).