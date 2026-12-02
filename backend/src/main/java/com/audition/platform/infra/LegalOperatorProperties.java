package com.audition.platform.infra;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
@ConfigurationProperties(prefix = "app.legal")
public class LegalOperatorProperties {

    private String operatorNameKo = "올인원솔루션";
    private String operatorNameEn = "allinonesolution";
    private String representativeName = "박성용";
    private String businessRegistrationNumber = "232-51-00991";
    private String addressKo = "";
    private String addressEn = "";
    private String contactEmail = "tjddyd55@gmail.com";
    private String contactPhone = "";
    private String privacyEffectiveDate = "2026-12-02";
    private String termsEffectiveDate = "2026-12-02";

    public Map<String, Object> toPublicMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("operatorNameKo", operatorNameKo);
        out.put("operatorNameEn", operatorNameEn);
        out.put("representativeName", representativeName);
        out.put("businessRegistrationNumber", businessRegistrationNumber);
        out.put("addressKo", blankToNull(addressKo));
        out.put("addressEn", blankToNull(addressEn));
        out.put("contactEmail", blankToNull(contactEmail));
        out.put("contactPhone", blankToNull(contactPhone));
        out.put("privacyEffectiveDate", privacyEffectiveDate);
        out.put("termsEffectiveDate", termsEffectiveDate);
        return out;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public String getOperatorNameKo() {
        return operatorNameKo;
    }

    public void setOperatorNameKo(String operatorNameKo) {
        this.operatorNameKo = operatorNameKo;
    }

    public String getOperatorNameEn() {
        return operatorNameEn;
    }

    public void setOperatorNameEn(String operatorNameEn) {
        this.operatorNameEn = operatorNameEn;
    }

    public String getRepresentativeName() {
        return representativeName;
    }

    public void setRepresentativeName(String representativeName) {
        this.representativeName = representativeName;
    }

    public String getBusinessRegistrationNumber() {
        return businessRegistrationNumber;
    }

    public void setBusinessRegistrationNumber(String businessRegistrationNumber) {
        this.businessRegistrationNumber = businessRegistrationNumber;
    }

    public String getAddressKo() {
        return addressKo;
    }

    public void setAddressKo(String addressKo) {
        this.addressKo = addressKo;
    }

    public String getAddressEn() {
        return addressEn;
    }

    public void setAddressEn(String addressEn) {
        this.addressEn = addressEn;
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

    public String getPrivacyEffectiveDate() {
        return privacyEffectiveDate;
    }

    public void setPrivacyEffectiveDate(String privacyEffectiveDate) {
        this.privacyEffectiveDate = privacyEffectiveDate;
    }

    public String getTermsEffectiveDate() {
        return termsEffectiveDate;
    }

    public void setTermsEffectiveDate(String termsEffectiveDate) {
        this.termsEffectiveDate = termsEffectiveDate;
    }
}