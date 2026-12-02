package com.audition.platform.application.credit;

import com.audition.platform.api.dto.CreditPackageCatalogItemDto;
import com.audition.platform.domain.credit.CreditPackage;
import com.audition.platform.domain.credit.CreditPackageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class CreditCatalogService {

    private final CreditPackageRepository creditPackageRepository;
    private final CreditProductPolicy policy;

    public CreditCatalogService(CreditPackageRepository creditPackageRepository, CreditProductPolicy policy) {
        this.creditPackageRepository = creditPackageRepository;
        this.policy = policy;
    }

    @Transactional(readOnly = true)
    public List<CreditPackageCatalogItemDto> listActivePackages() {
        return listForSale("WEB", null);
    }

    @Transactional(readOnly = true)
    public List<CreditPackageCatalogItemDto> listForSale(String channel, String country) {
        CreditSaleChannel saleChannel = CreditProductPolicy.parseCatalogChannel(channel);
        List<CreditPackage> rows = creditPackageRepository.findByActiveTrueOrderBySortOrderAscPriceAsc();
        Map<UUID, Set<String>> countries = policy.countriesByPackage(rows.stream().map(CreditPackage::getId).toList());
        int min = policy.minCredits();
        List<CreditPackageCatalogItemDto> out = new ArrayList<>();
        for (CreditPackage pkg : rows) {
            if (!sellableListing(pkg, saleChannel, countries.get(pkg.getId()), country, min)) {
                continue;
            }
            out.add(toCatalogItem(pkg));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public CreditPackage getActivePackageOrThrow(UUID packageId) {
        CreditPackage pkg = load(packageId);
        policy.assertCommon(pkg);
        if (!policy.visibleOn(pkg, CreditSaleChannel.WEB)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CHANNEL_UNAVAILABLE");
        }
        return pkg;
    }

    @Transactional(readOnly = true)
    public CreditPackageCatalogItemDto getActivePackageDto(UUID packageId) {
        CreditPackage pkg = load(packageId);
        if (!sellableListing(pkg, CreditSaleChannel.WEB, policy.countriesByPackage(List.of(packageId)).get(packageId), null, policy.minCredits())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "판매 중이 아닌 패키지입니다.");
        }
        return toCatalogItem(pkg);
    }

    private CreditPackage load(UUID packageId) {
        return creditPackageRepository.findById(packageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "패키지를 찾을 수 없습니다."));
    }

    private boolean sellableListing(CreditPackage pkg, CreditSaleChannel channel, Set<String> allowed, String country, int min) {
        if (!pkg.isActive() || pkg.getCredits() < min || !policy.withinSaleWindow(pkg, java.time.Instant.now())) {
            return false;
        }
        if (!policy.visibleOn(pkg, channel)) {
            return false;
        }
        return policy.countryAllowed(allowed, country);
    }

    private static CreditPackageCatalogItemDto toCatalogItem(CreditPackage pkg) {
        CreditPackageCatalogItemDto dto = new CreditPackageCatalogItemDto();
        dto.setId(pkg.getId().toString());
        dto.setName(pkg.getName());
        dto.setDescription(pkg.getDescription());
        dto.setPrice(pkg.getPrice());
        dto.setCurrency("USD");
        dto.setCredits(pkg.getCredits());
        dto.setBonusCredits(pkg.getBonusCredits());
        dto.setFeatured(pkg.isFeatured());
        dto.setTossEnabled(pkg.isTossEnabled());
        dto.setPaypalEnabled(pkg.isPaypalEnabled());
        return dto;
    }
}
