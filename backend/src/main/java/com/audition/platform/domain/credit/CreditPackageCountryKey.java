package com.audition.platform.domain.credit;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class CreditPackageCountryKey implements Serializable {

    private UUID packageId;
    private String countryCode;

    public CreditPackageCountryKey() {
    }

    public CreditPackageCountryKey(UUID packageId, String countryCode) {
        this.packageId = packageId;
        this.countryCode = countryCode;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof CreditPackageCountryKey key)) {
            return false;
        }
        return Objects.equals(packageId, key.packageId) && Objects.equals(countryCode, key.countryCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(packageId, countryCode);
    }
}
