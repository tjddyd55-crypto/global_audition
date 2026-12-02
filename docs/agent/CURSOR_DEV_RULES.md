# Cursor 개발 규칙 (persistent)

## Bugbot

`docs/agent/BUGBOT_POLICY.md` 및 `.cursor/rules/bugbot.mdc` 를 따른다.

## Flyway

- 기존 migration 수정 금지. 다음 번호만 추가.

## 번역 할당량

- 단일 출처: `platform_translation_quota_policy` + `EffectiveTranslationQueueLimits` (min(admin, env)).
- 슈퍼관리자 UI는 한국어만. 서비스 8개 언어 메시지 카탈로그는 유지.
- **운영 목표(월 $50)**: 전역 월 **2,500,000자**, 전역 일 **80,000자**, force 쿨다운 **600초**, 오디션 일 force **3회**. Dev application.yml 기본값(0=무제한·월 2M 등)은 변경하지 않는다. Prod는 Railway env 상한으로 적용.

## 결제·미성년

- `app.payment.minor-paid-purchase-allowed` (기본 false). 가입·무료 지원 정책과 분리.
- 유료 구매는 **fail-closed**: 생년월일 미등록·국가 미상·미성년(`country_minor_policies.adult_age`) 차단. 성년 연령은 DB `country_minor_policies` + 슈퍼관리자 수정(V71, V88 CN/TW).

## R2

- 운영: `R2_PRIVATE_BUCKET` + `R2_PRIVATE_ACCESS_KEY` + `R2_PRIVATE_SECRET_KEY` 필수. 계약 저장은 공개 버킷·공개 키 폴백 금지.