-- 기획사로 가입한 계정은 신청 국가를 users.country_code(거주 국가)에 저장하지 않았다.
-- 비어 있는 값(NULL/빈 문자열)만 기획사 신청 국가로 채운다. 이미 값이 있는 계정, 지원자·데모·일반 계정은 건드리지 않는다.
-- 이전 마이그레이션은 수정하지 않는다.
SET search_path TO public;

UPDATE public.users u
SET country_code = TRIM(c.country_code),
    updated_at = now()
FROM public.crm_agencies c
WHERE c.linked_user_id = u.id
  AND u.signup_intent = 'AGENCY'
  AND (u.country_code IS NULL OR TRIM(u.country_code) = '')
  AND c.country_code IS NOT NULL
  AND TRIM(c.country_code) <> '';
