package com.audition.platform.domain.credit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CreditPackageCountryRepository extends JpaRepository<CreditPackageCountry, CreditPackageCountryKey> {

    List<CreditPackageCountry> findByPackageId(UUID packageId);

    List<CreditPackageCountry> findByPackageIdIn(Collection<UUID> packageIds);

    void deleteByPackageId(UUID packageId);
}
