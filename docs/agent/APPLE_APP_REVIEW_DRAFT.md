# Apple App Review 제출 자료

이 문서는 제출 준비용이다. App Store Connect에 제출하거나 Add for Review를 누르지 않는다. 계정 비밀번호, API 키, 심사 계정 비밀번호는 적지 않는다.

확인일: 2026-12-22. 코드·공개 URL 기준. App Store Connect 로그인, 실기기, iOS 시뮬레이터는 이 실행 환경에서 사용할 수 없었다.

## 앱 식별

| 항목 | 값 |
| --- | --- |
| 앱 이름 | GLOBAL AUDITION |
| Bundle ID | `com.globalaudition.app` |
| SKU 상품 | 소모성 크레딧 6종. Product ID는 내부 `product_code`와 같다. |
| 수출 규정 | `ITSAppUsesNonExemptEncryption: false` (`frontend/mobile/app.config.ts`) |
| 결제 | StoreKit / `expo-iap`. 디지털 크레딧은 Apple IAP만 사용한다. |
| 현재 연결 빌드로 보고된 값 | 1.0.0 (7). 이 실행에서 Connect에 로그인하지 못해 첨부 여부는 운영자 확인이 필요하다. |

## 인앱 상품 6개

가격의 권위는 App Store Connect다. 아래 지급량은 서버 카탈로그 정책(`V97`)이다. 보너스 크레딧은 0이다.

| Product ID | 표시 이름 | 지급 크레딧 | 유형 |
| --- | --- | --- | --- |
| `credits_005` | 5 Credits | 5 | Consumable |
| `credits_010` | 10 Credits | 10 | Consumable |
| `credits_030` | 30 Credits | 30 | Consumable |
| `credits_050` | 50 Credits | 50 | Consumable |
| `credits_100` | 100 Credits | 100 | Consumable |
| `credits_150` | 150 Credits | 150 | Consumable |

심사 제출 전에 각 상품이 Consumable이고, 서버 `iap_store_products.apple_product_id`와 등록 상태 `REGISTERED`인지 운영자가 확인한다. 상품·가격은 이 작업에서 바꾸지 않았다.

## 심사용 계정

- 역할: 지원자(APPLICANT) 계정. 기획사·관리자 계정은 쓰지 않는다.
- 연령: 유료 크레딧을 보려면 미성년 유료 구매 정책에 걸리지 않는 성인 생년월일.
- 로그인 후 경로: 크레딧 화면 → 패키지 선택 → App Store 결제.
- 비밀번호는 이 문서에 적지 않는다. App Store Connect 심사 메모에만 운영자가 입력한다.
- 이번 실행에는 심사 계정 자격 증명이 없어 로그인 확인은 하지 못했다.

## 심사 메모 최종안 (영문)

App Store Connect Notes 칸에 아래를 붙여 넣는다. 심사 계정 이메일·비밀번호는 운영자가 Connect의 계정 칸에만 입력한다.

```
GLOBAL AUDITION sells consumable credits used to apply to auditions.
Digital credits on iOS are purchased only with Apple In-App Purchase.

Reviewer path:
1. Sign in with the review account supplied in App Store Connect.
2. Open Credits.
3. Choose a credit package and complete the StoreKit purchase.
4. Confirm the credit balance increases only after server verification.

The six consumable products are:
credits_005, credits_010, credits_030, credits_050, credits_100, credits_150.

Sandbox / TestFlight purchases are verified with Apple and recorded as TEST.
The reviewer can confirm that the credit balance increases after server verification.
Those TEST credits stay visible, but production audition applications cannot spend them unless the review account is on `APP_IAP_TEST_CREDIT_SPEND_USER_IDS`.
Live App Store charges stay disabled until a separate production approval.

Account deletion: Profile → Account deletion, or https://frontend-production-8613a.up.railway.app/en/account-deletion
Privacy: https://frontend-production-8613a.up.railway.app/en/privacy
Terms: https://frontend-production-8613a.up.railway.app/en/terms
Support: https://frontend-production-8613a.up.railway.app/en/support
Support email: tjddyd55@gmail.com
```

운영 웹에 `/en/support`가 배포되기 전에는 Support URL을 바꾸지 않는다. 배포 후 위 URL이 200인지 확인한 다음 Connect 메타데이터만 수정하고, 제출은 별도 승인 후에 한다.

## 공개 URL

| 항목 | URL | 이번 확인 |
| --- | --- | --- |
| 개인정보처리방침 | https://frontend-production-8613a.up.railway.app/ko/privacy | 공개 페이지 응답 확인. 이메일 `tjddyd55@gmail.com` |
| 이용약관 | https://frontend-production-8613a.up.railway.app/ko/terms | 공개 페이지 응답 확인 |
| 계정 삭제 안내 | https://frontend-production-8613a.up.railway.app/ko/account-deletion | 공개 페이지 응답 확인 |
| 고객지원 | https://frontend-production-8613a.up.railway.app/ko/support | 현재 운영은 404. 코드에 페이지를 추가했다. 운영 반영은 Production 배포 승인 후 |
| 앱 내 탈퇴 | `frontend/mobile/app/account-deletion.tsx` | 코드 존재. 실기기 미실행 |

## 스크린샷

이번 실행 환경은 Linux이며 iOS 시뮬레이터와 실기기가 없다. 기존 `/workspace/ga-t21-readonly/credits_*.png` 파일도 이 워크스페이스에 없다. 합성 결제 화면은 만들지 않았다.

제출 전에 운영자가 실제 iOS 화면에서 아래를 캡처한다.

앱 스크린샷 (iPhone 6.7" 및 필요한 추가 크기):

1. 홈
2. 오디션 목록
3. 오디션 상세
4. 크레딧 잔액·패키지 목록 (스토어 현지 가격이 보이는 상태)
5. 로그인

인앱 상품 심사용 스크린샷:

1. 크레딧 패키지 6개의 상품명과 판매 가격이 보이는 화면
2. 한 상품의 결제 확인 직전 화면 (상품명, 지급 크레딧, 스토어 가격)

가격은 App Store가 내려준 현지 가격이어야 한다. 서버 목표가나 예시 가격을 화면에 그려 넣지 않는다.

## 빌드 1.0.0 (7)

| 변경 | 1.0.0 (7) 포함 여부 | 신규 빌드 |
| --- | --- | --- |
| 고객지원 웹 페이지 `/support` | 웹 배포 사항. 바이너리와 무관 | 지원 URL 변경만이면 신규 iOS 빌드 불필요 |
| PR #279 모바일 수정 (요청 시간 제한, 오류 경계) | 이 브랜치 코드. 빌드 7이 그 이전 커밋이면 미포함 | 심사 빌드에 넣으려면 신규 빌드 필요 |
| 결제 검증·정산 서버 수정 | 서버 배포 사항 | 앱 재빌드와 별개 |

운영자는 Connect에 연결된 빌드 번호와 커밋을 확인한 뒤, 모바일 수정이 심사 빌드에 없으면 새 빌드를 만든다. 이번 작업은 빌드 업로드와 심사 제출을 하지 않는다.

## 개인정보 공개·연령·빌드

| 항목 | 상태 | 메모 |
| --- | --- | --- |
| 앱 개인정보 공개 항목 | 운영자 확인 필요 | 계정, 프로필, 결제 식별자, 푸시 토큰, 이용 기록이 처리방침에 있다. |
| 연령 등급 | 운영자 확인 필요 | 사용자 생성 영상·댓글이 있다. |
| 수출 규정 | 코드상 비면제 암호화 없음 | Connect 설문은 제출 시 동일하게 맞춘다. |
| 최신 iOS 빌드 연결 | BLOCKED | EAS/서명/TestFlight 계정 없이 확인하지 못함. preview 프로필은 simulator 전용이다. |
| 인앱 상품 6개 함께 제출 | 운영자 작업 | 최초 심사에 상품을 같이 올리려면 Connect에서 각 상품을 제출 준비 상태로 두고 앱 버전에 연결해야 한다. |

## 결제 동작 (심사용)

- 클라이언트 성공만으로 크레딧을 지급하지 않는다. 서버가 Apple 서명 거래와 App Store Server API로 검증한 뒤에만 지급한다.
- Sandbox 거래는 TEST로 기록한다. Production 거래는 `APP_IAP_LIVE_ENABLED`가 켜지기 전에는 지급하지 않는다.
- 심사자는 Sandbox 구매 후 잔액 증가를 확인할 수 있다. 운영에서 TEST 크레딧은 실서비스 지원에 쓰이지 않으며, 심사 계정이 지원까지 해야 하면 `APP_IAP_TEST_CREDIT_SPEND_USER_IDS`에만 넣는다.
- 운영 런타임(2026-12-22): `liveCheckoutAllowed=false`, `appleSandboxCheckoutAllowed=true`, `appleCheckoutAllowed=true`, `googlePlayCheckoutAllowed=false`.
