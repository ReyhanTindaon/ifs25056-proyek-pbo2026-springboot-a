package org.delcom.ifs25056springboot.framework;

import org.delcom.ifs25056springboot.usecase.ReleaseUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
public class ReleaseScheduler {
    private final ReleaseUseCase releaseUseCase;
    private final Clock clock;

    public ReleaseScheduler(ReleaseUseCase releaseUseCase, Clock clock) {
        this.releaseUseCase = releaseUseCase;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "#{${app.release-check-seconds:60} * 1000}")
    public void evaluateReleases() {
        releaseUseCase.evaluate(LocalDateTime.now(clock));
    }
}
