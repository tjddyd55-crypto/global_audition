# Phase 2: 영상 링크 검증, 공유 딥링크, 추천 보상

기존 YouTube/Bilibili 임베드와 포인트 초대 코드는 유지한다. 이번 단계는 검증 메타데이터, Universal/App Links, 추천 보상 정책을 한곳에서 다룬다.

## Flyway

- `V107__video_link_validation.sql` — `application_videos` / `channel_videos` 검증 상태·공급자·정규 URL·재생시간·검사 시각
- `V108__referral_rewards.sql` — 추천 코드, 귀속, 보상 정책(기본 비활성), 감사 기록

기존 마이그레이션 파일은 수정하지 않는다.

## 백엔드 환경 변수

| 변수 | 설명 |
| --- | --- |
| `APP_VIDEO_METADATA_CHECK_ENABLED` | `false`면 외부 oEmbed를 호출하지 않고 `UNVERIFIED`로 저장한다. 기본 `true`. |
| `APP_VIDEO_METADATA_CONNECT_TIMEOUT_MS` | 연결 제한. 기본 3000 |
| `APP_VIDEO_METADATA_READ_TIMEOUT_MS` | 읽기 제한. 기본 4000 |
| `APP_VIDEO_METADATA_MAX_BYTES` | 응답 최대 크기. 기본 262144 |
| `APP_VIDEO_BILIBILI_ENABLED` | 기존 Bilibili 허용 플래그 |

검증기는 공개 HTTPS와 허용 호스트만 조회한다. 사설·루프백·링크로컬 주소와 허용 목록 밖 리다이렉트는 거부한다.

## 웹 환경 변수

| 변수 | 설명 |
| --- | --- |
| `APPLE_APP_LINK_TEAM_ID` | 기본 `HVK2UWPBY9` |
| `IOS_APP_BUNDLE_ID` | 기본 `com.globalaudition.app` |
| `IOS_APP_LINK_HOSTS` | 값이 있으면 해당 Host에서만 AASA를 반환 |
| `ANDROID_APP_LINK_SHA256_FINGERPRINTS` | Play/업로드 키 SHA-256. 저장소에 가짜 값을 넣지 않는다. |
| `ANDROID_PREVIEW_APP_LINK_SHA256` | preview 빌드용 지문 |
| `ANDROID_APP_LINK_HOSTS` | 값이 있으면 해당 Host에서만 assetlinks를 반환 |

지문이 없으면 `/.well-known/assetlinks.json`은 404다.

## 모바일 환경 변수

| 변수 | 설명 |
| --- | --- |
| `EXPO_PUBLIC_APP_LINK_HOST` | 운영 App Link 호스트 |
| `EXPO_PUBLIC_APP_LINK_AUTO_VERIFY` | Android autoVerify |
| `IOS_ASSOCIATED_DOMAINS` | `applinks:` 목록 |

번들 ID `com.globalaudition.app`는 변경하지 않는다.

## API

- `POST /api/me/video-links/validate` `{ url, purpose? }`
- `POST /api/applications/{id}/videos/recheck`
- `POST /api/me/applications/{id}/videos/recheck`
- `GET/POST /api/me/referrals`
- `GET/PATCH /api/admin/referral-policy`

추천 보상은 기본 비활성이다. 자기 추천은 무시하고, 신규 회원 1명당 추천인은 한 명만 기록한다. 지급은 기존 포인트 또는 크레딧 원장에 한 번만 기록한다.

## 관리자

슈퍼관리자 **추천 보상 정책** 화면에서 사용 여부, 원장(포인트/크레딧), 수량, 1인 상한, 지급 시점(자격 가입 / 첫 지원)을 저장한다. 관리자 UI는 한국어만 사용한다.
