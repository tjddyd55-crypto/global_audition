-- 서비스 언어 대응 국가 성년 연령(Dev 기본값 · 법무 검토 전). 슈퍼관리자 화면에서 수정 가능.
INSERT INTO country_minor_policies (country_code, adult_age, guardian_consent_under_age, note) VALUES
    ('CN', 18, 18, 'Dev 기본값: 법률 검토·확정 전 — 사용자/법무 확인 필요'),
    ('TW', 18, 18, 'Dev 기본값: 법률 검토·확정 전 — 사용자/법무 확인 필요')
ON CONFLICT (country_code) DO NOTHING;