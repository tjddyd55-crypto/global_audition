package com.audition.platform.application.audit;

/**
 * {@code admin_logs.action} 값.
 */
public final class AdminAuditAction {

    public static final String CREDIT_GRANT = "CREDIT_GRANT";
    public static final String CREDIT_GRANT_BULK = "CREDIT_GRANT_BULK";
    public static final String CREDIT_ADJUST = "CREDIT_ADJUST";
    public static final String CREDIT_POLICY_PATCH = "CREDIT_POLICY_PATCH";
    public static final String USER_UPDATE = "USER_UPDATE";
    public static final String CREDIT_PACKAGE_CREATE = "CREDIT_PACKAGE_CREATE";
    public static final String CREDIT_PACKAGE_UPDATE = "CREDIT_PACKAGE_UPDATE";
    public static final String CREDIT_PACKAGE_DELETE = "CREDIT_PACKAGE_DELETE";
    public static final String CREDIT_PURCHASE_POLICY_UPDATE = "CREDIT_PURCHASE_POLICY_UPDATE";
    public static final String CREDIT_CATALOG_RECONCILE = "CREDIT_CATALOG_RECONCILE";
    public static final String STORE_FEE_POLICY_UPDATE = "STORE_FEE_POLICY_UPDATE";
    public static final String RECOVERY_REISSUE = "RECOVERY_REISSUE";
    public static final String RECOVERY_REJECT = "RECOVERY_REJECT";
    public static final String PAYMENT_SETTINGS_PATCH = "PAYMENT_SETTINGS_PATCH";
    public static final String PAYMENT_ERROR_RESOLVE = "PAYMENT_ERROR_RESOLVE";
    public static final String PAYMENT_CONNECTION_TEST = "PAYMENT_CONNECTION_TEST";
    public static final String CUSTOMER_PAYMENT_LINK_ISSUE = "CUSTOMER_PAYMENT_LINK_ISSUE";
    public static final String CUSTOMER_PAYMENT_LINK_REVOKE = "CUSTOMER_PAYMENT_LINK_REVOKE";
    public static final String CUSTOMER_PAYMENT_LINK_REISSUE = "CUSTOMER_PAYMENT_LINK_REISSUE";

    private AdminAuditAction() {
    }
}
