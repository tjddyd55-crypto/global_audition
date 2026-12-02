package com.audition.platform.application.iap;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class IapGoogleServerConsumeEventListener {

    private final IapGoogleServerConsumeService consumeService;

    IapGoogleServerConsumeEventListener(IapGoogleServerConsumeService consumeService) {
        this.consumeService = consumeService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void onConsumeRequested(GoogleServerConsumeRequested event) {
        consumeService.tryConsumeReceipt(event.receiptId());
    }
}