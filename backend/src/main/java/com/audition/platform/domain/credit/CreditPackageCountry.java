package com.audition.platform.domain.credit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "credit_package_countries")
@IdClass(CreditPackageCountryKey.class)
public class CreditPackageCountry {

    @Id
    @Column(name = "package_id", nullable = false)
    private UUID packageId;

    @Id
    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    public UUID getPackageId() {
        return packageId;
    }

    public void setPackageId(UUID packageId) {
        this.packageId = packageId;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public void setCountryCode(String countryCode) {
        this.countryCode = countryCode;
    }
}
