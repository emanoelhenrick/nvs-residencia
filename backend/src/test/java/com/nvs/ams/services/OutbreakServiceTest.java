package com.nvs.ams.services;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.nvs.ams.domain.models.Ticket;

class OutbreakServiceTest {

    private static final Duration WINDOW = Duration.ofMinutes(15);

    private Ticket at(long id, String instant) {
        Ticket t = new Ticket();
        t.setId(id);
        t.setOpenedAt(Instant.parse(instant));
        return t;
    }

    @Test
    void groupsThreeTicketsOpenedWithinFifteenMinutes() {
        Ticket a = at(1, "2026-10-09T12:00:00Z");
        Ticket b = at(2, "2026-10-09T12:07:00Z");
        Ticket c = at(3, "2026-10-09T12:15:00Z");

        List<Ticket> cluster = OutbreakService.largestCluster(List.of(a, b, c), c, WINDOW);

        assertEquals(List.of(a, b, c), cluster);
    }

    @Test
    void doesNotStretchTheWindowBeyondFifteenMinutes() {
        Ticket a = at(1, "2026-10-09T12:00:00Z");
        Ticket b = at(2, "2026-10-09T12:10:00Z");
        Ticket c = at(3, "2026-10-09T12:20:00Z");

        // a e c estão a 20 min: o maior grupo com b tem só 2 chamados.
        assertEquals(2, OutbreakService.largestCluster(List.of(a, b, c), b, WINDOW).size());
    }

    @Test
    void countsTargetOnceEvenWhenItIsAlsoACandidate() {
        Ticket a = at(1, "2026-10-09T12:00:00Z");
        Ticket sameAsA = at(1, "2026-10-09T12:00:00Z");

        assertEquals(1, OutbreakService.largestCluster(List.of(sameAsA), a, WINDOW).size());
    }

    @Test
    void returnsOnlyTargetWhenThereAreNoNeighbours() {
        Ticket a = at(1, "2026-10-09T12:00:00Z");

        assertEquals(List.of(a), OutbreakService.largestCluster(List.of(), a, WINDOW));
    }
}
