package com.audition.platform.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class CreditPackageResponse {

    private String id;
    private String name;
    private BigDecimal price;
    private long credits;
    private long bonusCredits;
    private boolean active;
    private int sortOrder;
    private Instant createdAt;
    private Instant updatedAt;
    private String productCode;
    private String description;
    private boolean featured;
    private Instant saleStartsAt;
    private Instant saleEndsAt;
    private boolean tossEnabled;
    private boolean paypalEnabled;
    private boolean personalLinkEnabled;
    private List<String> countryCodes;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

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

    public long getCredits() {
        return credits;
    }

    public void setCredits(long credits) {
        this.credits = credits;
    }

    public long getBonusCredits() {
        return bonusCredits;
    }

    public void setBonusCredits(long bonusCredits) {
        this.bonusCredits = bonusCredits;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean featured) { this.featured = featured; }
    public Instant getSaleStartsAt() { return saleStartsAt; }
    public void setSaleStartsAt(Instant saleStartsAt) { this.saleStartsAt = saleStartsAt; }
    public Instant getSaleEndsAt() { return saleEndsAt; }
    public void setSaleEndsAt(Instant saleEndsAt) { this.saleEndsAt = saleEndsAt; }
    public boolean isTossEnabled() { return tossEnabled; }
    public void setTossEnabled(boolean tossEnabled) { this.tossEnabled = tossEnabled; }
    public boolean isPaypalEnabled() { return paypalEnabled; }
    public void setPaypalEnabled(boolean paypalEnabled) { this.paypalEnabled = paypalEnabled; }
    public boolean isPersonalLinkEnabled() { return personalLinkEnabled; }
    public void setPersonalLinkEnabled(boolean personalLinkEnabled) { this.personalLinkEnabled = personalLinkEnabled; }
    public List<String> getCountryCodes() { return countryCodes; }
    public void setCountryCodes(List<String> countryCodes) { this.countryCodes = countryCodes; }
}
