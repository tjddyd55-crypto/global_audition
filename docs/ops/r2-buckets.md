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

## 2. 토큰 — **두 쌍 분리(권장·운영 필수)**

| 토큰 | Railway 변수 | 버킷 | 비고 |
| --- | --- | --- | --- |
| 공개 이미지 | `R2_ACCESS_KEY`, `R2_SECRET_KEY` | `global-audition-prod` | Object Read & Write, 해당 버킷만 |
| 비공개 계약 | `R2_PRIVATE_ACCESS_KEY`, `R2_PRIVATE_SECRET_KEY` | `global-audition-prod-private` | 공개 키 재사용 **금지** |

`R2_ENDPOINT`는 공통. 비공개 전용 엔드포인트가 다르면 `R2_PRIVATE_ENDPOINT`(선택) 사용.

대시보드 절차(각 토큰):
1. Cloudflare → **R2** → **Manage API tokens** → **Create Account API token**.
2. Permissions: **Object Read & Write** (Admin 금지).
3. **Apply to specific buckets only** → 위 표의 **한 버킷만** 선택.
4. Access Key ID / Secret Access Key를 Railway Prod Backend에 입력(값 출력 금지).

Development: `R2_PRIVATE_*` 미설정 시 코드가 **공개 버킷·키로 폴백**(문서화된 Dev 동작). Production: `R2ProductionGuards` + `R2ContractStorage` 가 미설정·공개 폴백 시 **기동 거부** 또는 요청 시 `503`.

## 3. Railway Prod Backend 변수 체크리스트
| 변수 | 값 |
| --- | --- |
| `R2_ENDPOINT` | `https://<Cloudflare 계정 ID>.r2.cloudflarestorage.com` |
| `R2_BUCKET` | `global-audition-prod` |
| `R2_PRIVATE_BUCKET` | `global-audition-prod-private` |
| `R2_ACCESS_KEY` / `R2_SECRET_KEY` | 공개 버킷 토큰(비밀) |
| `R2_PRIVATE_ACCESS_KEY` / `R2_PRIVATE_SECRET_KEY` | 비공개 버킷 토큰(비밀) |
| `R2_PUBLIC_URL` | `https://cdn.<운영도메인>`(도메인 확정 전 Prod 이미지 공개 불가) |
| `AWS_REGION` | 비우거나 `auto` |
레거시 `AWS_*`/`AWS_S3_*`·`AWS_BUCKET=global-audition`은 R2_* 우선. 정리는 별도 승인.