package com.audition.platform.domain.iap;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "iap_store_products")
public class IapStoreProduct {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.RANDOM)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "credit_package_id", nullable = false)
    private UUID creditPackageId;

    @Column(name = "google_product_id", length = 120)
    private String googleProductId;

    @Column(name = "apple_product_id", length = 120)
    private String appleProductId;

    @Column(name = "google_enabled", nullable = false)
    private boolean googleEnabled;

    @Column(name = "apple_enabled", nullable = false)
    private boolean appleEnabled;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean active = true;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "android_target_price_usd", precision = 12, scale = 2)
    private BigDecimal androidTargetPriceUsd;

    @Column(name = "ios_target_price_usd", precision = 12, scale = 2)
    private BigDecimal iosTargetPriceUsd;

    @Column(name = "android_recorded_price_amount", precision = 12, scale = 2)
    private BigDecimal androidRecordedPriceAmount;

    @Column(name = "android_recorded_price_currency", length = 3)
    private String androidRecordedPriceCurrency;

    @Column(name = "ios_recorded_price_amount", precision = 12, scale = 2)
    private BigDecimal iosRecordedPriceAmount;

    @Column(name = "ios_recorded_price_currency", length = 3)
    private String iosRecordedPriceCurrency;

    @Column(name = "google_registration_status", nullable = false, length = 24)
    private String googleRegistrationStatus = "UNREGISTERED";

    @Column(name = "apple_registration_status", nullable = false, length = 24)
    private String appleRegistrationStatus = "UNREGISTERED";

    @Column(name = "price_example_15_usd", precision = 12, scale = 2)
    private BigDecimal priceExample15Usd;

    @Column(name = "price_example_30_usd", precision = 12, scale = 2)
    private BigDecimal priceExample30Usd;

    @Column(name = "target_price_basis", nullable = false, length = 32)
    private String targetPriceBasis = "UNCONFIRMED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getCreditPackageId() {
        return creditPackageId;
    }

    public void setCreditPackageId(UUID creditPackageId) {
        this.creditPackageId = creditPackageId;
    }

    public String getGoogleProductId() {
        return googleProductId;
    }

    public void setGoogleProductId(String googleProductId) {
        this.googleProductId = googleProductId;
    }

    public String getAppleProductId() {
        return appleProductId;
    }

    public void setAppleProductId(String appleProductId) {
        this.appleProductId = appleProductId;
    }

    public boolean isGoogleEnabled() {
        return googleEnabled;
    }

    public void setGoogleEnabled(boolean googleEnabled) {
        this.googleEnabled = googleEnabled;
    }

    public boolean isAppleEnabled() {
        return appleEnabled;
    }

    public void setAppleEnabled(boolean appleEnabled) {
        this.appleEnabled = appleEnabled;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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

    public BigDecimal getAndroidTargetPriceUsd() {
        return androidTargetPriceUsd;
    }

    public void setAndroidTargetPriceUsd(BigDecimal androidTargetPriceUsd) {
        this.androidTargetPriceUsd = androidTargetPriceUsd;
    }

    public BigDecimal getIosTargetPriceUsd() {
        return iosTargetPriceUsd;
    }

    public void setIosTargetPriceUsd(BigDecimal iosTargetPriceUsd) {
        this.iosTargetPriceUsd = iosTargetPriceUsd;
    }

    public BigDecimal getAndroidRecordedPriceAmount() {
        return androidRecordedPriceAmount;
    }

    public void setAndroidRecordedPriceAmount(BigDecimal androidRecordedPriceAmount) {
        this.androidRecordedPriceAmount = androidRecordedPriceAmount;
    }

    public String getAndroidRecordedPriceCurrency() {
        return androidRecordedPriceCurrency;
    }

    public void setAndroidRecordedPriceCurrency(String androidRecordedPriceCurrency) {
        this.androidRecordedPriceCurrency = androidRecordedPriceCurrency;
    }

    public BigDecimal getIosRecordedPriceAmount() {
        return iosRecordedPriceAmount;
    }

    public void setIosRecordedPriceAmount(BigDecimal iosRecordedPriceAmount) {
        this.iosRecordedPriceAmount = iosRecordedPriceAmount;
    }

    public String getIosRecordedPriceCurrency() {
        return iosRecordedPriceCurrency;
    }

    public void setIosRecordedPriceCurrency(String iosRecordedPriceCurrency) {
        this.iosRecordedPriceCurrency = iosRecordedPriceCurrency;
    }

    public String getGoogleRegistrationStatus() {
        return googleRegistrationStatus;
    }

    public void setGoogleRegistrationStatus(String googleRegistrationStatus) {
        this.googleRegistrationStatus = googleRegistrationStatus;
    }

    public String getAppleRegistrationStatus() {
        return appleRegistrationStatus;
    }

    public void setAppleRegistrationStatus(String appleRegistrationStatus) {
        this.appleRegistrationStatus = appleRegistrationStatus;
    }

    public BigDecimal getPriceExample15Usd() {
        return priceExample15Usd;
    }

    public void setPriceExample15Usd(BigDecimal priceExample15Usd) {
        this.priceExample15Usd = priceExample15Usd;
    }

    public BigDecimal getPriceExample30Usd() {
        return priceExample30Usd;
    }

    public void setPriceExample30Usd(BigDecimal priceExample30Usd) {
        this.priceExample30Usd = priceExample30Usd;
    }

    public String getTargetPriceBasis() {
        return targetPriceBasis;
    }

    public void setTargetPriceBasis(String targetPriceBasis) {
        this.targetPriceBasis = targetPriceBasis;
    }

    public String registrationStatusFor(com.audition.platform.application.iap.IapChannel channel) {
        return switch (channel) {
            case GOOGLE_PLAY -> googleRegistrationStatus;
            case APPLE_IAP -> appleRegistrationStatus;
        };
    }

    public String storeProductIdFor(com.audition.platform.application.iap.IapChannel channel) {
        return switch (channel) {
            case GOOGLE_PLAY -> googleProductId;
            case APPLE_IAP -> appleProductId;
        };
    }
}