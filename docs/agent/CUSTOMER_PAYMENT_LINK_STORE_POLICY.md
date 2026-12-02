# 개인 결제 링크 — 스토어·운영 정책 메모

> 최종 업데이트: 2026-12-02. **운영 활성화 전** 법무·스토어 정책 재검토 필수.

## 운영 활성화 전제 (이 저장소 구현)

| 계층 | 설정 | 기본값 |
| --- | --- | --- |
| 환경변수 | `APP_CUSTOMER_PAYMENT_LINK_ENABLED=true` | `false` |
| DB | `platform_payment_settings.customer_payment_link_enabled` (슈퍼관리자 UI) | `false` |
| 웹 URL | `APP_CUSTOMER_PAYMENT_LINK_WEB_BASE_URL` (미설정 시 `APP_PUBLIC_BASE_URL`) | — |

두 플래그가 모두 켜져야 API·페이지가 동작한다.

## 모바일 앱 정책 (구현 원칙)

- **앱 내부에서 외부 결제 링크 생성·표시·자동 이동 금지** — 본 기능은 **웹 전용** (`/pay/c/{token}`)이며 모바일 코드에 딥링크·배너를 추가하지 않는다.
- IAP 실패 시 외부 결제 페이지로 유도하지 않는다.
- IAP 제거·심사 회피용 은폐 UI 금지.

## Google Play (요약·출처)

| 주제 | 메모 | 출처 |
| --- | --- | --- |
| 디지털 상품·인앱 결제 | 앱 내 디지털 상품(크레딧)은 일반적으로 **Google Play 결제 시스템** 필요 | [Payments policy](https://support.google.com/googleplay/android-developer/answer/9858738) |
| User Choice Billing (U.S.) | 미국 사용자 대상 **대체 청구** 프로그램(국가·자격 제한) | [Alternative billing](https://support.google.com/googleplay/android-developer/answer/13376662) |
| 외부 링크 프로그램 (EEA 등) | 지역·앱 유형별 **외부 링크/청구** 파일럿·프로그램 — 자격 불명확 시 **보류 권고** | [External offers](https://support.google.com/googleplay/android-developer/answer/14373287) |

**결론:** 고객지원 **브라우저(웹) 전용** 링크는 앱 바이너리에 노출하지 않는 현재 설계가 Play 정책 리스크를 낮춘다. 앱에서 링크를 열거나 홍보하면 **U.S. UCB/EEA 프로그램 가입 여부**를 별도 검토해야 하며, 미확인 시 **운영 활성화 보류**를 권고한다.

## Apple App Store (요약·출처)

| 주제 | 메모 | 출처 |
| --- | --- | --- |
| 3.1.1 In-App Purchase | 앱 **내부**에서 unlock 되는 디지털 콘텐츠는 IAP 필요 | [App Review Guideline 3.1.1](https://developer.apple.com/app-store/review/guidelines/#in-app-purchase) |
| 3.1.3(a) Multiplatform | **다중 플랫폼** 서비스에서 웹에서 구매·앱에서 소비가 허용되는 범위 — Reader/멀티플랫폼 예외는 **조건부** | [3.1.3(a)](https://developer.apple.com/app-store/review/guidelines/#multiplatform-services) |
| Reader / 링크 | 미국 스토어 **External Link Account** 등은 별도 entitlement | [Apple news on external links](https://developer.apple.com/news/?id=12m75a6k) |

**결론:** 크레딧이 **앱 내에서 소비**되므로, 웹 전용 지원 링크는 **앱 UI에 링크를 넣지 않는** 현재 설계가 3.1.1 리스크 완화에 유리하다. 앱에서 링크·가격을 안내하면 **3.1.3(a) 적용 가능성**을 Apple에 사전 확인하는 것이 안전하다. 불명확하면 **운영 활성화 보류**.

## Bugbot

자동 Bugbot 실행은 하지 않음. 결제·개인정보·URL 토큰 경로 변경이므로 **병합 전 1회** Bugbot 검토는 팀 정책(`docs/agent/BUGBOT_POLICY.md`)에 따라 권장.