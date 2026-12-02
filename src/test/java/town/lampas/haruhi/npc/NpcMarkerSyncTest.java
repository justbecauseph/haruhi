package town.lampas.haruhi.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NpcMarkerSyncTest {
    @Test
    void coalescesBurstyUpdatesToOncePerCooldownWindow() {
        NpcMarkerSync.Coalescer coalescer = new NpcMarkerSync.Coalescer();
        assertFalse(coalescer.tick());

        // First change flushes on the next tick and starts the 20-tick cooldown.
        coalescer.markDirty();
        assertTrue(coalescer.tick());
        assertFalse(coalescer.isDirty());

        // Repeated bursts during cooldown coalesce into a single flush at tick 20.
        int flushes = 0;
        for (int t = 1; t < NpcMarkerSync.Coalescer.INTERVAL_TICKS; t++) {
            coalescer.markDirty();
            if (coalescer.tick()) {
                flushes++;
            }
        }
        assertEquals(0, flushes);
        assertTrue(coalescer.isDirty());
        assertTrue(coalescer.tick());
        assertFalse(coalescer.isDirty());

        // Advancing passively past the cooldown allows the next isolated change to flush right away.
        for (int t = 0; t < NpcMarkerSync.Coalescer.INTERVAL_TICKS; t++) {
            assertFalse(coalescer.tick());
        }
        coalescer.markDirty();
        assertTrue(coalescer.tick());
    }

    @Test
    void immediateSyncStartsCooldownAndResetClearsState() {
        NpcMarkerSync.Coalescer coalescer = new NpcMarkerSync.Coalescer();
        coalescer.markDirty();
        coalescer.markSyncedNow();
        assertFalse(coalescer.isDirty());

        coalescer.markDirty();
        assertFalse(coalescer.tick());

        coalescer.reset();
        assertFalse(coalescer.isDirty());
        coalescer.markDirty();
        assertTrue(coalescer.tick());
    }
}
