package com.audition.platform.domain.iap;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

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

    public String storeProductIdFor(com.audition.platform.application.iap.IapChannel channel) {
        return switch (channel) {
            case GOOGLE_PLAY -> googleProductId;
            case APPLE_IAP -> appleProductId;
        };
    }
}