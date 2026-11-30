# Cursor 개발 규칙 (persistent)

## Bugbot

`docs/agent/BUGBOT_POLICY.md` 및 `.cursor/rules/bugbot.mdc` 를 따른다.

## Flyway

- 기존 migration 수정 금지. 다음 번호만 추가.

## 번역 할당량

- 단일 출처: `platform_translation_quota_policy` + `EffectiveTranslationQueueLimits` (min(admin, env)).
- 슈퍼관리자 UI는 한국어만. 서비스 8개 언어 메시지 카탈로그는 유지.

## 결제·미성년

- `app.payment.minor-paid-purchase-allowed` (기본 false). 가입·무료 지원 정책과 분리.