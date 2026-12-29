# Apple App Review 인앱결제 스크린샷

아이폰 없이 GitHub Actions `macos-15`의 실제 iOS 시뮬레이터에서 크레딧 상품 6종의 심사용 스크린샷을 만든다. 합성 화면, 가짜 가격, 가짜 로그인은 쓰지 않는다.

## 비용

저장소가 public이면 표준 러너 `macos-15`는 GitHub Actions 무료 한도에 포함된다. larger runner(`macos_l`, `macos_xl`)는 쓰지 않는다.

## 필요한 GitHub Secrets

| 이름 | 용도 |
| --- | --- |
| `GA_REVIEWER_EMAIL` | 심사용 지원자 계정 이메일 |
| `GA_REVIEWER_PASSWORD` | 심사용 지원자 계정 비밀번호 |

값은 워크플로 로그·저장소·PR에 적지 않는다.

## 실행

1. 이 워크플로 파일이 기본 브랜치(`main`)에 있어야 Actions 화면의 **Run workflow**가 나타난다.
2. GitHub → Actions → `ios-iap-review-screenshots` → Run workflow.
3. 실행할 브랜치를 고른다. 트리거는 `workflow_dispatch`만 있다.
4. 성공하면 artifact `apple-iap-review-screenshots`에 `credits_005.png` … `credits_150.png`가 올라간다.

기본 브랜치에 워크플로가 올라가기 전에는 수동 실행 버튼이 보이지 않는다.

## 캡처 방식

- 러너: `macos-15`, Xcode 26.x, 기기: iPhone 16 Pro Max (`1320x2868`)
- `expo-iap`의 OpenIAP Swift Package가 `libExpoIap.a`에 두 번 들어가지 않도록 SPM 의존성을 정리하고, 필요하면 아카이브에서 `OpenIAP.o`를 한 개만 남긴다.
- 상품 가격: Xcode StoreKit Testing 설정 `frontend/mobile/storekit/GlobalAuditionCredits.storekit`
- 앱 화면: `frontend/mobile`의 실제 Credits / checkout 화면. StoreKit `displayPrice`가 보여야 구매 버튼이 열린다.
- 자동화: prebuild 이후 UI 테스트가 `SKTestSession`으로 같은 `.storekit` 파일을 적용하고, 로그인 뒤 각 상품 checkout에서 상품 ID와 판매 가격을 확인한 다음 캡처한다.

운영 API(`https://frontend-production-8613a.up.railway.app/api`)의 카탈로그를 사용한다. 개발 API는 Apple checkout이 꺼져 있다.
