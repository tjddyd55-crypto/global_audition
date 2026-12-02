package com.audition.platform.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class CreditPackageUpsertRequest {

    @NotBlank
    private String name;

    /** 패키지 판매가 (정수 USD 달러). */
    @NotNull
    @DecimalMin(value = "1", inclusive = true)
    @Digits(integer = 12, fraction = 0)
    private BigDecimal price;

    @NotNull
    @Min(0)
    private Long credits;

    @NotNull
    @Min(0)
    private Long bonusCredits;

    @NotNull
    private Boolean active;

    /** 정렬 (작을수록 먼저). 미입력 시 0 */
    @Min(0)
    private Integer sortOrder;

    private String description;
    private String productCode;
    private Boolean featured;
    private Instant saleStartsAt;
    private Instant saleEndsAt;
    private Boolean clearSaleWindow;
    private Boolean tossEnabled;
    private Boolean paypalEnabled;
    private Boolean personalLinkEnabled;
    /** Null keeps the current allow-list. An empty list clears it. */
    private List<String> countryCodes;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public Long getCredits() {
        return credits;
    }

    public void setCredits(Long credits) {
        this.credits = credits;
    }

    public Long getBonusCredits() {
        return bonusCredits;
    }

    public void setBonusCredits(Long bonusCredits) {
        this.bonusCredits = bonusCredits;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public int sortOrderOrDefault() {
        return sortOrder == null ? 0 : sortOrder;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public Boolean getFeatured() {
        return featured;
    }

    public void setFeatured(Boolean featured) {
        this.featured = featured;
    }

    public Instant getSaleStartsAt() {
        return saleStartsAt;
    }

    public void setSaleStartsAt(Instant saleStartsAt) {
        this.saleStartsAt = saleStartsAt;
    }

    public Instant getSaleEndsAt() {
        return saleEndsAt;
    }

    public void setSaleEndsAt(Instant saleEndsAt) {
        this.saleEndsAt = saleEndsAt;
    }

    public Boolean getClearSaleWindow() {
        return clearSaleWindow;
    }

    public void setClearSaleWindow(Boolean clearSaleWindow) {
        this.clearSaleWindow = clearSaleWindow;
    }

    public Boolean getTossEnabled() {
        return tossEnabled;
    }

    public void setTossEnabled(Boolean tossEnabled) {
        this.tossEnabled = tossEnabled;
    }

    public Boolean getPaypalEnabled() {
        return paypalEnabled;
    }

    public void setPaypalEnabled(Boolean paypalEnabled) {
        this.paypalEnabled = paypalEnabled;
    }

    public Boolean getPersonalLinkEnabled() {
        return personalLinkEnabled;
    }

    public void setPersonalLinkEnabled(Boolean personalLinkEnabled) {
        this.personalLinkEnabled = personalLinkEnabled;
    }

    public List<String> getCountryCodes() {
        return countryCodes;
    }

    public void setCountryCodes(List<String> countryCodes) {
        this.countryCodes = countryCodes;
    }
}
