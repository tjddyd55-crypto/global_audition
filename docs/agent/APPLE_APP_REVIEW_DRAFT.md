# Apple App Review 제출 자료 초안

이 문서는 초안이다. App Store Connect에 제출하거나 Add for Review를 누르지 않는다. 계정 비밀번호, API 키, 심사 계정 비밀번호는 적지 않는다.

확인일: 2026-12-22. 코드·공개 URL 기준. 콘솔 계약·빌드 연결은 이 실행에서 로그인하지 못해 운영자가 확인해야 한다.

## 앱 식별

| 항목 | 값 |
| --- | --- |
| 앱 이름 | GLOBAL AUDITION |
| Bundle ID | `com.globalaudition.app` |
| SKU 상품 | 소모성 크레딧 6종. Product ID는 내부 `product_code`와 같다. |
| 수출 규정 | `ITSAppUsesNonExemptEncryption: false` (`frontend/mobile/app.config.ts`) |
| 결제 | StoreKit / `expo-iap`. 디지털 크레딧은 Apple IAP만 사용한다. |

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

## 심사 메모 초안

```
GLOBAL AUDITION sells consumable credits used to apply to auditions.
Digital credits on iOS are purchased only with Apple In-App Purchase.

Reviewer path:
1. Sign in with the review account supplied in App Store Connect.
2. Open Credits.
3. Choose a credit package and complete the StoreKit purchase.
4. Confirm the credit balance increases only after server verification.

Sandbox / TestFlight purchases are verified with Apple and recorded as TEST.
Live App Store charges stay disabled until a separate production approval.

Account deletion: Profile → Account deletion, or https://frontend-production-8613a.up.railway.app/en/account-deletion
Privacy: https://frontend-production-8613a.up.railway.app/en/privacy
Terms: https://frontend-production-8613a.up.railway.app/en/terms
Support: tjddyd55@gmail.com
```

운영 웹 호스트가 바뀌면 위 URL을 제출 직전에 다시 확인한다.

## 공개 URL

| 항목 | URL | 이번 확인 |
| --- | --- | --- |
| 개인정보처리방침 | https://frontend-production-8613a.up.railway.app/ko/privacy | 공개 페이지 응답 확인 |
| 이용약관 | https://frontend-production-8613a.up.railway.app/ko/terms | 공개 페이지 응답 확인 |
| 계정 삭제 안내 | https://frontend-production-8613a.up.railway.app/ko/account-deletion | 공개 페이지 응답 확인 |
| 고객지원 | 이메일 `tjddyd55@gmail.com` (처리방침·삭제 안내에 기재) | 전용 `/support` 페이지는 404 |
| 앱 내 탈퇴 | `frontend/mobile/app/account-deletion.tsx` | 코드 존재. 실기기 미실행 |

## 스크린샷

이번 실행에서는 실기기·시뮬레이터 캡처를 하지 못했다. 제출 전에 아래를 운영자가 준비한다.

앱 스크린샷 (iPhone 6.7" 및 필요한 추가 크기):

1. 홈
2. 오디션 목록
3. 오디션 상세
4. 크레딧 잔액·패키지 목록 (스토어 현지 가격이 보이는 상태)
5. 로그인

인앱 상품 심사용 스크린샷:

1. 크레딧 패키지 6개가 보이는 화면
2. 한 상품의 결제 확인 직전 화면 (상품명, 지급 크레딧, 스토어 가격)

가짜 결제 성공 화면은 만들지 않는다.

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
- 운영 런타임(2026-12-22): `liveCheckoutAllowed=false`, `appleSandboxCheckoutAllowed=true`, `appleCheckoutAllowed=true`.
