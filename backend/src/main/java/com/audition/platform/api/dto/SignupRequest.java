package com.audition.platform.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class SignupRequest {
    @Size(max = 36)
    private String inviteCode;

    public String getInviteCode() { return inviteCode; }
    public void setInviteCode(String inviteCode) {
        this.inviteCode = inviteCode == null || inviteCode.isBlank() ? null : inviteCode.trim();
    }


    @NotBlank
    @Email
    private String email;

    @NotBlank
    @Size(min = 6)
    private String password;

    @NotBlank
    @Pattern(regexp = "APPLICANT|AGENCY")
    private String role;

    /**
     * 화면용 닉네임(선택). 비우면 서버가 고유 닉네임을 만든다(로그인 아이디는 이메일).
     * 보내면 {@link com.audition.platform.domain.user.NicknamePolicy} 규칙을 그대로 검사한다.
     */
    @Size(min = 2, max = 20)
    @Pattern(regexp = "^[a-zA-Z0-9가-힣._]+$")
    private String nickname;

    /** 실명 등(선택). 하위 호환: 기획사 신청에서 legalName 이 없으면 계약 법인명으로 쓴다. */
    @Size(max = 120)
    private String name;

    /** ISO 3166-1 alpha-2. 기획사는 필수, 일반 지원자는 선택. UI 언어와 무관하다. */
    @Size(max = 8)
    private String countryCode;

    /** IANA 시간대. 비어 있으면 저장하지 않는다. UI 언어와 무관하다. */
    @Size(max = 64)
    private String timezone;

    /** 기획사 표시명(회사명). */
    @Size(max = 200)
    private String companyName;

    /** 계약 법인명. */
    @Size(max = 200)
    private String legalName;

    /** 사업자등록번호. */
    @Size(max = 80)
    private String businessRegistrationNumber;

    /** 대표자명. */
    @Size(max = 120)
    private String representativeName;

    /** 기획사 연락 이메일(없으면 가입 이메일을 쓴다). */
    @Size(max = 255)
    private String contactEmail;

    /** 기획사 연락 전화번호. */
    @Size(max = 40)
    private String contactPhone;

    @Size(max = 500)
    private String website;

    /** 사업장 도시. */
    @Size(max = 120)
    private String businessCity;

    @Size(max = 80)
    private String taxId;

    @Size(max = 500)
    private String businessAddress;

    @Min(1800)
    @Max(2100)
    private Integer establishedYear;

    @Size(max = 1000)
    private String businessLicenseDocumentUrl;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        // 빈 문자열은 '입력 안 함'으로 본다(서버가 닉네임을 만든다).
        this.nickname = nickname == null || nickname.isBlank() ? null : nickname;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public void setCountryCode(String countryCode) {
        this.countryCode = countryCode;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getLegalName() {
        return legalName;
    }

    public void setLegalName(String legalName) {
        this.legalName = legalName;
    }

    public String getBusinessRegistrationNumber() {
        return businessRegistrationNumber;
    }

    public void setBusinessRegistrationNumber(String businessRegistrationNumber) {
        this.businessRegistrationNumber = businessRegistrationNumber;
    }

    public String getRepresentativeName() {
        return representativeName;
    }

    public void setRepresentativeName(String representativeName) {
        this.representativeName = representativeName;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public void setContactEmail(String contactEmail) {
        this.contactEmail = contactEmail;
    }

    public String getContactPhone() {
        return contactPhone;
    }

    public void setContactPhone(String contactPhone) {
        this.contactPhone = contactPhone;
    }

    public String getWebsite() {
        return website;
    }

    public void setWebsite(String website) {
        this.website = website;
    }

    public String getBusinessCity() {
        return businessCity;
    }

    public void setBusinessCity(String businessCity) {
        this.businessCity = businessCity;
    }

    public String getTaxId() {
        return taxId;
    }

    public void setTaxId(String taxId) {
        this.taxId = taxId;
    }

    public String getBusinessAddress() {
        return businessAddress;
    }

    public void setBusinessAddress(String businessAddress) {
        this.businessAddress = businessAddress;
    }

    public Integer getEstablishedYear() {
        return establishedYear;
    }

    public void setEstablishedYear(Integer establishedYear) {
        this.establishedYear = establishedYear;
    }

    public String getBusinessLicenseDocumentUrl() {
        return businessLicenseDocumentUrl;
    }

    public void setBusinessLicenseDocumentUrl(String businessLicenseDocumentUrl) {
        this.businessLicenseDocumentUrl = businessLicenseDocumentUrl;
    }

    /** 생년월일(YYYY-MM-DD). 지원자 가입 필수(국가별 미성년자 정책 판정). 공개 응답에 내보내지 않는다. */
    @Size(max = 10)
    private String birthDate;

    /** 성별(선택): FEMALE | MALE | NON_BINARY | UNDISCLOSED. 공개는 회원이 따로 켠다. */
    @Size(max = 20)
    private String gender;

    /** 서비스 이용약관(필수). */
    private Boolean agreeTerms;

    /** 개인정보 수집·이용(필수). */
    private Boolean agreePrivacyCollection;

    /** 개인정보 공개 범위 안내(지원자 필수). 실제 공개 항목은 회원이 설정에서 고른다. */
    private Boolean agreePrivacyDisclosure;

    /** 마케팅 수신(선택). */
    private Boolean agreeMarketing;

    public String getBirthDate() { return birthDate; }
    public void setBirthDate(String birthDate) { this.birthDate = birthDate; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public Boolean getAgreeTerms() { return agreeTerms; }
    public void setAgreeTerms(Boolean agreeTerms) { this.agreeTerms = agreeTerms; }
    public Boolean getAgreePrivacyCollection() { return agreePrivacyCollection; }
    public void setAgreePrivacyCollection(Boolean agreePrivacyCollection) { this.agreePrivacyCollection = agreePrivacyCollection; }
    public Boolean getAgreePrivacyDisclosure() { return agreePrivacyDisclosure; }
    public void setAgreePrivacyDisclosure(Boolean agreePrivacyDisclosure) { this.agreePrivacyDisclosure = agreePrivacyDisclosure; }
    public Boolean getAgreeMarketing() { return agreeMarketing; }
    public void setAgreeMarketing(Boolean agreeMarketing) { this.agreeMarketing = agreeMarketing; }
}
