# 인앱결제 모바일 출시 준비 체크리스트

Issue #216. 기준 커밋은 작업 브랜치의 `origin/develop`이다. 이 문서는 화면 안내와 읽기 전용 점검 결과만 기록한다. 서명, EAS 프로필, 스토어 상품, 서버 결제 승인, 실결제, 유료 빌드는 변경하지 않았다.

상태 뜻: `READY` 저장소 안에서 확인됨, `GAP` 설정이 비어 있으나 이번 범위에서 수정하지 않음, `BLOCKED` 비용·서명·계정·콘솔 권한이 있어야 진행, `NOT TESTED` 이번 실행에서 증거가 없음.

## 화면에서 확인한 비금융 안내

구매 순서(주문 생성 → 스토어 구매 → 서버 검증 → consume-ack → 기기 finish → 크레딧 잔액 쿼리 무효화)와 구매 버튼 비활성 조건은 그대로다. 중복 구매를 막는 서버 영수증 유니크와 버튼의 `busy` 잠금은 코드 경로를 바꾸지 않고 테스트로 순서를 고정했다.

| 상태 | 화면 | 재시도 |
| --- | --- | --- |
| 테스트/샌드박스 | `testCheckoutAllowed`이면 LIVE 청구가 아니라고 표시. 서버 `createOrder`는 `resolveOrderEnvironment(false)`라 테스트가 열려 있으면 TEST 주문이다. | 없음 |
| 결제 가능 여부 조회 실패 | 비활성 문구 대신 조회 실패 | 런타임 다시 조회 |
| 채널 비활성 | 환경 플래그가 꺼지면 기존 비활성 문구. 그 채널 검증 설정까지 없으면 Google Play 또는 App Store가 꺼졌다고 알리고, 다른 결제수단은 열지 않는다고 적는다. | 구매 버튼은 기존처럼 비활성 |
| 상품 매핑 없음 / 목록 실패 | 스토어 상품에 연결되지 않았거나 목록 조회 실패 | 목록만 다시 조회 |
| 스토어 가격 조회 중/실패 | 대기 문구 또는 조회 실패 | 상품 조회만 다시 실행 |
| 사용자 취소 | 결제되지 않았다고 알림 | 기존 스토어 구매 버튼 |
| 스토어 대기(pending, deferred, 진행 중) | 크레딧은 스토어 처리 전에 반영되지 않음 | 다시 결제하라고 안내하지 않음 |
| 이미 보유/중복 구매 코드 | 다시 결제하지 말고 크레딧 화면에서 잔액 확인 | 다시 결제하라고 안내하지 않음 |
| 서버 검증 실패 | 기존 검증 실패 문구 | 구매 순서 변경 없음 |

8개 공식 언어(ko, en, mn, km, uz, zh-CN, zh-TW, ja)의 웹 카탈로그 키는 서로 같고, 결제 문구는 비어 있지 않으며 키 문자열이 그대로 보이지 않는다. 이번 상태 문구는 모바일 오버레이라 웹 카탈로그의 기존 결제 문장을 바꾸지 않는다.

## Android

| 항목 | 상태 | 근거 |
| --- | --- | --- |
| 패키지명 `com.globalaudition.app` | READY | `frontend/mobile/app.config.ts` |
| expo-iap 플러그인 | READY | `app.config.ts` plugins, `package.json` `expo-iap` `^6.7.1`, lock `6.7.1` |
| Expo SDK 54 / RN 0.81 | READY | `expo` `~54.0.37`, `react-native` `0.81.5`. 실제 네이티브 컴파일은 NOT TESTED |
| preview 프로필 | READY (내부 APK) | `eas.json` `preview.android.buildType=apk`, develop 웹 URL. 스토어 제출용 AAB가 아님 |
| production AAB | READY (프로필만) | `production.android.buildType=app-bundle`. 빌드 실행은 BLOCKED |
| production-apk | GAP | 내부 APK. Play 제출 형식이 아님 |
| versionCode | GAP | `app.config.ts`에 `android.versionCode` 없음. `eas.json` `cli.appVersionSource=remote`, `production.autoIncrement=true`. preview/production-apk는 autoIncrement 없음. 원격 빌드 번호는 EAS 계정 없이 확인 불가 |
| runtimeVersion | GAP | `policy: appVersion`. production/local 버전 `1.0.0`, preview(develop URL)만 `1.2.0`. expo-iap는 네이티브 모듈이라 OTA로 넣을 수 없음 |
| App Links | GAP | production `EXPO_PUBLIC_APP_LINK_HOST`가 빈 문자열이고 `EXPO_PUBLIC_APP_LINK_AUTO_VERIFY=false`. 호스트가 없으면 production https intent filter가 생기지 않음. preview는 develop 호스트에 autoVerify |
| 결제 스킴 | READY | `globalaudition://payments/success|fail` intent filter. 인앱 구매 화면은 이 스킴으로 외부 결제를 열지 않음 |
| 푸시 | GAP | `expo-notifications` 플러그인은 preview(`developmentLinks`)에만 붙음. production은 `GOOGLE_SERVICES_JSON`이 있을 때만 `googleServicesFile`. 시크릿 값은 확인하지 않음 |
| 실기기 / Play 내부 테스트 / 라이선스 테스터 | BLOCKED | 콘솔 계정, 서명, 유료 빌드 없음. 실행하지 않음 |
| AAB 업로드·제출 | BLOCKED | `eas.json` `submit.production`이 빈 객체. `eas submit` 실행하지 않음 |

## iOS

| 항목 | 상태 | 근거 |
| --- | --- | --- |
| 번들 ID `com.globalaudition.app` | READY | `app.config.ts` `ios.bundleIdentifier` |
| 암호화 수출 플래그 | READY | `ITSAppUsesNonExemptEncryption: false` |
| StoreKit / expo-iap | READY (선언만) | 플러그인 선언. prebuild·서명 빌드로 capability를 확인하지 않음 → NOT TESTED |
| preview 빌드 | BLOCKED (실기기) | `eas.json` `preview.ios.simulator=true`. 시뮬레이터 빌드는 App Store 샌드박스 구매 실기기를 대체하지 못함 |
| production IPA / archive | GAP | production 프로필에 `ios` 블록이 없고 `package.json`에 iOS production 빌드 스크립트가 없음. `build:ios:preview`는 simulator 프로필을 사용 |
| 빌드 번호 | GAP | `ios.buildNumber` 없음. Android와 같이 EAS remote autoIncrement는 production 프로필에만 있음 |
| Associated Domains / Universal Links | GAP | `ios.associatedDomains` 없음. Android production App Link 호스트도 비어 있음 |
| 푸시 | GAP | production 플러그인에 `expo-notifications`가 없고 APNs 설정이 없음 |
| TestFlight / Sandbox 계정 / 실기기 | BLOCKED | Apple 서명·콘솔 계정 없음. 실행하지 않음 |
| App Store 제출 | BLOCKED | submit 자격 증명이 저장소에 없고, 이번 작업에서 제출하지 않음 |

## 공통 blocker

실제 `eas build`와 `eas submit`은 Expo 계정, 스토어 서명, 빌드 비용이 필요하다. Issue 지시대로 실행하지 않았고 결과는 `BLOCKED`다. Mock/Sandbox 화면 문구를 LIVE 청구로 표시하지 않는다. LIVE 플래그를 켜거나 스토어 상품·가격을 바꾸는 작업은 하지 않았다.

## 고위험 후속 항목

이번 PR에서 설정 파일을 고치지 않는다. 아래는 후속 high-risk 이슈로 나눌 항목이다.

1. iOS 실기기용 EAS 프로필. 현재 preview는 `ios.simulator=true`라 샌드박스 구매를 검증할 수 없다.
2. iOS production archive/IPA 프로필, 서명, `eas submit` 자격.
3. production App Links 호스트와 `assetlinks.json` / AASA. 호스트를 비운 채 autoVerify를 켜지 말 것.
4. production 푸시. `expo-notifications` 플러그인, `GOOGLE_SERVICES_JSON`, APNs. 시크릿은 저장소에 넣지 말 것.
5. 스토어 제출 전 EAS 원격 versionCode/buildNumber 확인. preview `1.2.0`과 production `1.0.0`이 다르다. expo-iap가 들어 있는 네이티브 빌드 없이 JS OTA만 배포하지 말 것.
6. Play Console / App Store Connect의 consumable SKU, 라이선스 테스터, Sandbox 계정, 유료 계약. 가격·지급량 변경 금지.
7. 실기기 샌드박스 구매, 취소, 대기, 상품 조회 실패, 비활성 채널을 각각 한 번씩 확인. 자동화 테스트는 그 증거를 대신하지 않는다.

## 로컬 검증 (네이티브 빌드 제외)

작업 디렉터리 `frontend/mobile`. 의존성 설치는 CI와 같이 `npm ci --legacy-peer-deps`.

| 명령 | 결과 |
| --- | --- |
| `npx jest --ci` | PASS. 31 suites, 125 tests |
| `npx tsc --noEmit` | PASS |
| `npm run lint` | exit 0. 기존 경고 6건(이번 상태 문구 파일의 error 0). `useNativeIap`의 `skus.join` 의존성 경고는 수정 전부터 있던 형태 |
| `npx expo-doctor` (1.21.9) | 18/18 checks passed |
| `npx expo export --platform android --output-dir dist-export` | PASS. JS 번들만 생성. expo-iap config 플러그인이 로드됨. AAB/IPA·서명이 아님 |

`frontend-checks`의 mobile job은 `tsc`와 `jest`만 실행한다. 린트와 export는 그 워크플로에 없다.

## 이번 실행에서 하지 않은 것

- EAS preview/production 빌드, 스토어 업로드, 실기기, 실결제: `NOT TESTED` / `BLOCKED`
- 백엔드 승인·지급·환불·원장, DB, 시크릿, 네이티브 서명, `eas.json`, `app.config.ts` 변경: 없음
