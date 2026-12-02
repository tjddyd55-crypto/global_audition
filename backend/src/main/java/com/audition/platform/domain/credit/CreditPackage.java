package com.audition.platform.domain.credit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_packages")
public class CreditPackage {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.RANDOM)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String name;

    /** 패키지 판매가 (정수 USD 달러). */
    @Column(nullable = false)
    private BigDecimal price;

    @Column(nullable = false)
    private long credits;

    @Column(name = "bonus_credits", nullable = false)
    private long bonusCredits = 0;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    /** Stable base product id, for example credits_010. Null for legacy rows that are not in the catalog. */
    @Column(name = "product_code", length = 32)
    private String productCode;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private boolean featured;

    @Column(name = "sale_starts_at")
    private Instant saleStartsAt;

    @Column(name = "sale_ends_at")
    private Instant saleEndsAt;

    @Column(name = "toss_enabled", nullable = false)
    private boolean tossEnabled = true;

    @Column(name = "paypal_enabled", nullable = false)
    private boolean paypalEnabled = true;

    @Column(name = "personal_link_enabled", nullable = false)
    private boolean personalLinkEnabled = true;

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

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isFeatured() {
        return featured;
    }

    public void setFeatured(boolean featured) {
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

    public boolean isTossEnabled() {
        return tossEnabled;
    }

    public void setTossEnabled(boolean tossEnabled) {
        this.tossEnabled = tossEnabled;
    }

    public boolean isPaypalEnabled() {
        return paypalEnabled;
    }

    public void setPaypalEnabled(boolean paypalEnabled) {
        this.paypalEnabled = paypalEnabled;
    }

    public boolean isPersonalLinkEnabled() {
        return personalLinkEnabled;
    }

    public void setPersonalLinkEnabled(boolean personalLinkEnabled) {
        this.personalLinkEnabled = personalLinkEnabled;
    }
}
