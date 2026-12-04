package com.nvs.ams.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import com.nvs.ams.domain.models.Ticket;
import com.nvs.ams.domain.models.enums.TicketPriority;

class SlaServiceTest {

    @Test
    void calculatesContinuousPriorityDeadlinesFromOpeningTime() {
        SlaService service = serviceAt("2026-10-09T20:00:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:00:00Z", TicketPriority.P1);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(15, metrics.tmrTargetMinutes());
        assertEquals(120, metrics.tmsTargetMinutes());
        assertEquals(Instant.parse("2026-10-09T20:15:00Z"), metrics.tmrDeadlineAt());
        assertEquals(Instant.parse("2026-10-09T22:00:00Z"), metrics.tmsDeadlineAt());
    }

    @Test
    void countsP2CoverageOnSaturdayAndExcludesOvernightTime() {
        SlaService service = serviceAt("2026-10-09T20:45:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:45:00Z", TicketPriority.P2);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(Instant.parse("2026-10-10T11:15:00Z"), metrics.tmrDeadlineAt());
        assertEquals(Instant.parse("2026-10-10T16:45:00Z"), metrics.tmsDeadlineAt());
        assertEquals(0, metrics.tmrConsumedMinutes());
        assertFalse(metrics.tmrBreached());
    }

    @Test
    void countsP4CoverageOnlyOnWeekdays() {
        SlaService service = serviceAt("2026-10-09T20:00:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:00:00Z", TicketPriority.P4);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(Instant.parse("2026-10-12T14:00:00Z"), metrics.tmrDeadlineAt());
        assertEquals(Instant.parse("2026-10-21T12:00:00Z"), metrics.tmsDeadlineAt());
    }

    @Test
    void appliesP3TargetsWithinMondayThroughSaturdayCoverage() {
        SlaService service = serviceAt("2026-10-09T20:00:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:00:00Z", TicketPriority.P3);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(120, metrics.tmrTargetMinutes());
        assertEquals(1440, metrics.tmsTargetMinutes());
        assertEquals(Instant.parse("2026-10-10T12:00:00Z"), metrics.tmrDeadlineAt());
        assertEquals(Instant.parse("2026-10-13T14:00:00Z"), metrics.tmsDeadlineAt());
    }

    @Test
    void skipsConfiguredHolidaysForBusinessHourPriorities() {
        SlaService service = serviceAt("2026-10-09T20:45:00Z", "2026-10-10");
        Ticket ticket = ticket("2026-10-09T20:45:00Z", TicketPriority.P2);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(Instant.parse("2026-10-12T11:15:00Z"), metrics.tmrDeadlineAt());
    }

    @Test
    void calculatesConsumedTimeAndBreachFromEffectiveResponseTime() {
        SlaService service = serviceAt("2026-10-10T12:00:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:45:00Z", TicketPriority.P2);
        ticket.setFirstResponseAt(Instant.parse("2026-10-10T11:30:00Z"));

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(45, metrics.tmrConsumedMinutes());
        assertTrue(metrics.tmrBreached());
    }

    @Test
    void pausesSlaConsumptionAndExtendsDeadlinesWhileTicketWaits() {
        SlaService service = serviceAt("2026-10-09T20:30:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:00:00Z", TicketPriority.P1);
        ticket.setSlaPausedAt(Instant.parse("2026-10-09T20:10:00Z"));
        ticket.setTmrPauseEligible(true);
        ticket.setTmsPauseEligible(true);
        ticket.setTmrClockPaused(true);
        ticket.setTmsClockPaused(true);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(10, metrics.tmrConsumedMinutes());
        assertEquals(10, metrics.tmsConsumedMinutes());
        assertEquals(Instant.parse("2026-10-09T22:20:00Z"), metrics.tmsDeadlineAt());
        assertFalse(metrics.tmrBreached());
        assertFalse(metrics.tmsBreached());
    }

    @Test
    void retainsConsumedSlaAfterPausedIntervalIsResumed() {
        SlaService service = serviceAt("2026-10-09T20:30:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:00:00Z", TicketPriority.P1);
        ticket.setTmrPausedCoveredSeconds(600);
        ticket.setTmsPausedCoveredSeconds(600);
        ticket.setTmrPauseExtensionSeconds(600);
        ticket.setTmsPauseExtensionSeconds(600);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(20, metrics.tmrConsumedMinutes());
        assertEquals(20, metrics.tmsConsumedMinutes());
        assertTrue(metrics.tmrBreached());
        assertFalse(metrics.tmsBreached());
    }

    @Test
    void identifiesSlaWarningAtEightyPercentOfTarget() {
        SlaService service = serviceAt("2026-10-09T20:12:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:00:00Z", TicketPriority.P1);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertTrue(metrics.tmrWarningDue());
        assertFalse(metrics.tmsWarningDue());
    }

    @Test
    void keepsResolutionDeadlineAndBreachFixedAfterResolution() {
        SlaService service = serviceAt("2026-10-09T23:00:00Z", "");
        Ticket ticket = ticket("2026-10-09T20:00:00Z", TicketPriority.P1);
        ticket.setResolvedAt(Instant.parse("2026-10-09T22:01:00Z"));
        ticket.setSlaPausedAt(ticket.getResolvedAt());
        ticket.setTmsPauseEligible(true);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(Instant.parse("2026-10-09T22:00:00Z"), metrics.tmsDeadlineAt());
        assertTrue(metrics.tmsBreached());
    }

    @Test
    void usesConfiguredTargetsInsteadOfEnumDefaults() {
        SlaTargets configured = new SlaTargets() {
            @Override
            public java.time.Duration firstResponse(TicketPriority priority) {
                return java.time.Duration.ofMinutes(10);
            }

            @Override
            public java.time.Duration resolution(TicketPriority priority) {
                return java.time.Duration.ofMinutes(60);
            }
        };
        SlaService service = new SlaService(Clock.fixed(Instant.parse("2026-10-09T20:00:00Z"), ZoneOffset.UTC),
                "America/Recife", "", configured);
        Ticket ticket = ticket("2026-10-09T20:00:00Z", TicketPriority.P1);

        SlaService.SlaMetrics metrics = service.snapshot(ticket);

        assertEquals(10, metrics.tmrTargetMinutes());
        assertEquals(Instant.parse("2026-10-09T21:00:00Z"), metrics.tmsDeadlineAt());
    }

    private static SlaService serviceAt(String now, String holidays) {
        return new SlaService(
                Clock.fixed(Instant.parse(now), ZoneOffset.UTC),
                "America/Recife",
                holidays);
    }

    private static Ticket ticket(String openedAt, TicketPriority priority) {
        Ticket ticket = new Ticket();
        ticket.setOpenedAt(Instant.parse(openedAt));
        ticket.setPriority(priority);
        return ticket;
    }
}
