package com.audition.platform.application.credit;

import com.audition.platform.domain.credit.CreditPackage;
import com.audition.platform.domain.payment.PaymentOrder;

/**
 * Copies the commercial terms onto the order. Later package edits must not call this again.
 */
public final class CreditOrderSnapshot {

    private CreditOrderSnapshot() {
    }

    public static void capture(PaymentOrder order, CreditPackage pkg, CreditSaleChannel channel) {
        order.setProductCode(pkg.getProductCode());
        order.setPackageNameSnapshot(pkg.getName());
        order.setSaleChannel(channel.name());
    }
}
