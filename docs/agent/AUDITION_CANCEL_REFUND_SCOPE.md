# 오디션 취소·지원비 환급 — 범위 정의 (t194u, 구현 전)

> **본 문서만 작성.** 런타임 환급 기능은 구현하지 않는다.  
> 대상: **기획사가 오디션을 취소**할 때 이미 접수된 지원에 대해 지원 시 차감된 **유료/무료 크레딧·포인트**를 원장에 연결해 되돌리는 흐름.  
> **심사 거절(reject)·지원자 자발 철회**는 범위 외(정책 미정).

## 1. 목표 동작

| 자산 | 환급 원칙 |
| --- | --- |
| PAID 크레딧 lot | 동일 버킷·동일 lot 추적으로 USE 역분개(또는 REFUND 행이 원 USE를 참조) |
| FREE/TEST 등 무료 버킷 | 차감 당시 버킷 그대로 |
| 포인트 | `point_entries`에 REFUND(또는 대칭 kind), 원 AUDITION_APPLY 행 참조 |

- **멱등**: 동일 `application_id`(또는 환급 키)에 대해 이중 환급 불가.
- **정산**: `revenue_attributions`·국가 정산 월이 이미 **마감(CLOSED)** 된 경우 역분개·조정 라인·대시보드 일치 규칙 필요.
- **알림**: 지원자에게 오디션 취소 및 환급 완료(또는 실패) 통지.
- **결제 주문 환불과 분리**: PG `PaymentService.refund` / `CreditService.refundLinkedCredits`(주문 reference)와 다른 API·원장 경로.

## 2. 현재 코드 조사 (develop 기준)

| 영역 | 존재 여부 |
| --- | --- |
| 지원 생성 시 크레딧 USE | `CreditService` + `reason=AUDITION_APPLY`, lot 소모 |
| 지원 생성 시 포인트 | `PointsService.payForApplication` → `kind=AUDITION_APPLY` |
| 정산 매출 귀속 | USE 시 `revenue_attributions` (포인트 지원은 제외 — `PointSettlementExclusionIT`) |
| 오디션 취소/지원 환급 API | **없음** — `ApplicationService` reject/accept는 상태만 변경 |
| 지원자 철회 API | **없음** |
| `point_entries.kind=REFUND` | 스키마만(V79), **애플리케이션 사용 경로 없음** |
| 크레딧 USE 역분개(지원) | **없음** (주문 환불만) |
| 알림 인프라 | 기존 푸시/이메일 패턴 존재(구체 채널은 기능별 상이) |

## 3. 제안 데이터 모델 (Flyway 신규 버전)

```text
application_refunds (
  id UUID PK,
  application_id UUID UNIQUE NOT NULL,  -- 멱등 키
  audition_id UUID NOT NULL,
  initiated_by UUID NOT NULL,         -- 기획사 관리자
  status TEXT NOT NULL,                 -- PENDING|SUCCEEDED|FAILED|PARTIAL
  credit_refund_tx_id UUID,             -- credit_transactions REFUND
  point_refund_entry_id UUID,         -- point_entries REFUND
  idempotency_key TEXT UNIQUE,
  failure_reason TEXT,
  created_at, completed_at
)
```

선택: `credit_transactions.linked_use_id`, `point_entries.reverses_entry_id` 열로 원 USE와 연결.

**오디션 취소**는 `auditions.status` 전환(예: `CANCELLED_BY_AGENCY`)과 연계된 **일괄 환급 작업** 큐 또는 동기 트랜잭션(지원 건수 상한에 따라 선택).

## 4. 제안 API

| 메서드 | 경로 | 역할 |
| --- | --- | --- |
| POST | `/api/auditions/{id}/cancel` | 기획사 권한, 오디션 취소 + 환급 워크플로 시작 |
| GET | `/api/applications/{id}/refund` | 지원자·관리자 환급 상태 조회 |

내부: `ApplicationRefundService` — 크레딧·포인트·정산·알림을 순서대로, 실패 시 보상 트랜잭션 정책 명시.

## 5. 정산·대시보드

- SALES 귀속이 있던 유료 지원: 환급 시 **음수 귀속** 또는 `recognition=REFUND` 행.
- 이미 `country_settlement` **마감 월**이면: 조정 전용 라인·다음 월 carry 또는 관리자 수동 예외(정책 선택).
- 포인트 지원: 기존처럼 `revenue_attributions` 없음 — 환급도 정산 제외 유지.
- `CountryWorkspaceService`·슈퍼관리자 대시보드 수치와 IT (`CreditSettlementExceptionIT` 패턴).

## 6. 엣지 케이스

- 부분 lot 소진·여러 USE 행 — 단일 application당 기대 1 USE.
- 환급 중 오디션 재개 시도 — 취소 상태 잠금.
- 멱등 재호출 — `application_refunds.application_id` 유니크.
- 크레딧만 / 포인트만 사용한 지원 — 있는 쪽만 환급.
- 동일 오디션 다수 지원(불가 정책이면 N/A).
- 알림 실패는 환급 성공과 분리(재시도 큐).

## 7. 테스트 계획 (구현 시)

- IT: 취소 후 bucket 잔액·point 잔액·멱등·SALES/정산 월 OPEN vs CLOSED.
- 단위: 환급 금액 = 원 USE 대칭.

## 8. 사용자 확인이 필요한 열린 질문

1. **지원자 자발 철회**는 향후 별도 정책인가, 기획사 취소와 동일 환급 규칙을 적용할 것인가?
2. 오디션 취소 시 **이미 심사 중/합격** 지원도 전부 환급하는가, 특정 `application_status`만 대상인가?
3. **마감된 정산 월** 환급: 자동 역분개 vs 다음 월 조정 vs 운영자 승인 워크플로?
4. 환급 실패(포인트만 성공 등) 시 **부분 성공** 허용 여부 및 수동 보정 SLA.
5. 알림 채널(이메일·푸시·인앱) 우선순위와 로케일.
6. 크레딧 환급 시 **lot 만료일**이 지난 PAID lot — 신규 lot 발급 vs 원 lot 복원 중 어떤 모델인가?