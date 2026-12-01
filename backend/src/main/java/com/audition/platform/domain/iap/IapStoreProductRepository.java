package com.audition.platform.domain.iap;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IapStoreProductRepository extends JpaRepository<IapStoreProduct, UUID> {

    Optional<IapStoreProduct> findByCreditPackageId(UUID creditPackageId);

    List<IapStoreProduct> findAllByOrderBySortOrderAscCreatedAtAsc();

    List<IapStoreProduct> findByActiveTrueAndGoogleEnabledTrueOrderBySortOrderAsc();

    List<IapStoreProduct> findByActiveTrueAndAppleEnabledTrueOrderBySortOrderAsc();

    Optional<IapStoreProduct> findByGoogleProductIdAndActiveTrue(String googleProductId);

    Optional<IapStoreProduct> findByAppleProductIdAndActiveTrue(String appleProductId);
}