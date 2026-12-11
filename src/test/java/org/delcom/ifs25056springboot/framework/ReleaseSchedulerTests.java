package org.delcom.ifs25056springboot.framework;

import org.delcom.ifs25056springboot.usecase.ReleaseUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ReleaseSchedulerTests {
    @Test
    void scheduledTaskDelegatesEvaluationWithInjectedClockTime() throws Exception {
        ReleaseUseCase useCase = mock(ReleaseUseCase.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-11T12:30:00Z"), ZoneOffset.UTC);
        ReleaseScheduler scheduler = new ReleaseScheduler(useCase, clock);

        scheduler.evaluateReleases();

        verify(useCase).evaluate(LocalDateTime.of(2026, 12, 11, 12, 30));
        Scheduled scheduled = ReleaseScheduler.class.getMethod("evaluateReleases").getAnnotation(Scheduled.class);
        assertNotNull(scheduled);
        assertEquals("#{${app.release-check-seconds:60} * 1000}", scheduled.fixedDelayString());
    }
}
