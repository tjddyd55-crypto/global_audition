package com.audition.platform.application.iap;

/**
 * Apple App Store certificate policy extension OIDs (App Store Server API / Server Notifications V2).
 */
public final class IapAppleCertificateOids {

    /** In-App Purchase / StoreKit leaf signing certificate. */
    public static final String LEAF_STORE_SIGNING = "1.2.840.113635.100.6.11.1";
    /** Apple WWDR intermediate (App Store chain). */
    public static final String INTERMEDIATE_WWDR = "1.2.840.113635.100.6.2.1";

    private IapAppleCertificateOids() {}
}