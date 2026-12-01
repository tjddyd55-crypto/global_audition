# 오디션 취소·지원비 반환 — 정책 확정 & 구현 (V89+)

> 기준: develop `a478ec895191bfd6cd2b4cabfaa0d1d2b2bd2b75`, Flyway **V89** `audition_cancel_refunds.sql`.

## 확정 정책

1. **지원자 자발 철회**: 원칙 미반환. `app.application-refund.voluntary-refund-enabled=false`(기본). 법적 청약철회 권리는 별도.
2. **기획사 오디션 취소**: 실제 부담 지원비 **전액** 반환, 심사·합격 무관, 중복 반환 금지. `CLOSED`(모집 마감)와 구분 — `CANCELLED`만 반환 트리거.
3. **반환 수단**: 유상→유상, 무상→무상, 포인트→포인트. PG 주문 환불과 분리.
4. **정산**: SALES 귀속 `REFUND` / 마감 월 `settlement_adjustments` + `audition_cancel_settlement_adjustments`.
5. **부분 반환 없음**, 멱등·유니크·트랜잭션으로 이중 반환 방지.
6. **유효기간**: `app.application-refund.paid-lot-extension-days`(기본 **365**). `application_credit_refund_restores` + lot rebuild.
7. **알림**: `AUDITION_CANCEL_REFUND`, 8 UI 언어 카탈로그 `auditionCancelRefundTitle` / `auditionCancelRefundBody`.
8. **기획사 UI**: 지원자 관리 `AuditionCancelPanel` — 미리보기·사유·실행(마감과 분리).
9. **지원자 UI**: 마이 지원 목록·상세에 취소·반환 상태.

## 구현 맵

| 영역 | 산출물 |
| --- | --- |
| DB | `auditions` CANCELLED 컬럼, `application_refunds`, `application_credit_refund_restores`, `audition_cancel_settlement_adjustments` |
| API | `GET/POST /api/auditions/{id}/cancel`, Me API 반환 필드 |
| 서비스 | `AuditionCancelService`, `ApplicationRefundService`, `ApplicationRefundViewService` |
| 설정 | `application.yml` → `app.application-refund` |

## 테스트 (자동)

| ID | 내용 | 상태 |
| --- | --- | --- |
| IT-1 | 기획사 취소·크레딧 반환·재지원 차단 | `AuditionCancelRefundIT` (로컬 Postgres) |
| IT-2 | 지원 단위 멱등 | 동일 |
| 기타 요구 시나리오(포인트·정산 마감·동시성·대시보드 등) | | **미구현 — PR 후속** |

## 남은 정책·운영 확인

- `paid-lot-extension-days` 법무 확정값
- 자발 철회 플래그 ON 시 별도 UX
- preview 유상/무상 분해 정확도(현재 정책 fee 기준 추정)
- 정산 USD preview(`settlementAdjustmentUsd`) 미계산(0)