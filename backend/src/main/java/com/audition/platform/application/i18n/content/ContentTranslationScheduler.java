package com.audition.platform.application.i18n.content;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ContentTranslationScheduler {

    private final ContentTranslationWorker worker;
    private final EffectiveTranslationQueueLimits limits;

    public ContentTranslationScheduler(ContentTranslationWorker worker, EffectiveTranslationQueueLimits limits) {
        this.worker = worker;
        this.limits = limits;
    }

    @Scheduled(fixedDelayString = "${app.translation.queue.poll-ms:5000}")
    public void poll() {
        if (!limits.queueWorkerEnabled()) {
            return;
        }
        worker.drain();
    }
}
