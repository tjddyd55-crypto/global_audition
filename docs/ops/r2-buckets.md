# Cloudflare R2 운영 버킷 역할과 토큰 절차

> 키·시크릿 값은 저장소·채팅·보고서에 쓰지 않는다. Railway Prod Backend 비밀 변수로만 관리한다.

## 1. 버킷 역할
| 버킷 | 환경 | 용도 | 공개 여부 | 접근 방식 |
| --- | --- | --- | --- | --- |
| `global-audition-dev` | Development | Dev 전체(기존 유지) | 기존 설정 유지 | 변경 금지 |
| `global-audition-prod` | Production | 공개 공고 이미지(`audition/`), 공개 프로필 이미지(`profile/`), 썸네일(`thumbnail/`) + 파생본(`m/`, `t/`) | 운영 도메인 확정 후 커스텀 도메인 `cdn.<운영도메인>`으로만 공개(현재 비공개) | `R2_PUBLIC_URL` |
| `global-audition-prod-private` | Production | 계약서(`contracts/{계약ID}/{파일ID}`), 비공개 개인정보 관련 파일 | **공개 금지**(r2.dev·커스텀 도메인 없음) | 권한 확인 후 Backend가 발급하는 **5분 서명 GET 링크**만 |
| 그 외(`platform-assets` 등) | 다른 프로젝트 | — | — | **GA 토큰 접근 불가** |

두 Prod 버킷: 2026-12-01 생성, Standard, 위치 ENAM(자동 배정), 공개 접근 없음.

## 2. 토큰 (대시보드에서 사용자 작업)
현재 코드는 R2 자격 증명 **한 쌍**(`R2_ACCESS_KEY`/`R2_SECRET_KEY`)으로 두 버킷을 모두 쓴다(`app.r2.*`, PR #198). 따라서 지금은 **두 버킷에만 걸린 토큰 1개**를 쓴다. 용도별 토큰 2개 분리는 비공개 버킷 전용 자격 증명 변수(예: `R2_PRIVATE_ACCESS_KEY`/`R2_PRIVATE_SECRET_KEY`)를 추가하는 코드 변경 후 가능(Cursor 작업, 아래 3).

현재 방식(토큰 1개):
1. Cloudflare 대시보드 → **R2 Object Storage** → **Manage API tokens**(R2 API 토큰) → **Create Account API token**(또는 User API token).
2. 이름: `global-audition-prod-backend`.
3. Permissions: **Object Read & Write**(Admin 권한 금지).
4. Specify bucket(s): **Apply to specific buckets only** → `global-audition-prod`, `global-audition-prod-private` 두 개만 선택.
5. TTL: 사용자 결정(무기한이면 연 1회 교체 권장). Client IP 제한은 Railway 고정 IP가 없으면 비움.
6. 생성 화면의 **Access Key ID / Secret Access Key**를 바로 Railway Prod Backend 변수에 입력(복사본을 채팅·메일에 남기지 않음). 화면을 닫으면 시크릿은 다시 볼 수 없다.

용도별 분리(코드 변경 후):
- 토큰 A `global-audition-prod-public`: Object Read & Write, `global-audition-prod`만.
- 토큰 B `global-audition-prod-private`: Object Read & Write, `global-audition-prod-private`만.

## 3. 코드 보완 필요(Cursor)
1. Production에서 `R2_PRIVATE_BUCKET` 미설정 시 계약서가 공개 이미지 버킷으로 **조용히 폴백**됨(`R2ContractStorage`). Production에서는 미설정이면 계약 저장을 거부(fail-closed)해야 함.
2. 비공개 버킷 전용 자격 증명 변수(선택)로 토큰 분리 지원.

## 4. Railway Prod Backend 변수 체크리스트 (값은 아직 넣지 않음)
| 변수 | 값 |
| --- | --- |
| `R2_ENDPOINT` | `https://<Cloudflare 계정 ID>.r2.cloudflarestorage.com` |
| `R2_BUCKET` | `global-audition-prod` |
| `R2_PRIVATE_BUCKET` | `global-audition-prod-private` |
| `R2_ACCESS_KEY` | 토큰 Access Key ID(비밀) |
| `R2_SECRET_KEY` | 토큰 Secret Access Key(비밀) |
| `R2_PUBLIC_URL` | `https://cdn.<운영도메인>`(도메인 확정 후. 그 전에는 Prod 이미지 공개 불가) |
| `AWS_REGION` | 비우거나 `auto` |
레거시 `AWS_*`/`AWS_S3_*`·`AWS_BUCKET=global-audition`은 R2_*가 우선. 정리는 별도 승인.
