package vn.worldevolution;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static vn.worldevolution.Region.Activity.*;

class RegionTest {
    @Test void boundaries() {
        UUID world = UUID.randomUUID();
        assertEquals(Region.key(world,-128,127), Region.key(world,-1,0));
        assertNotEquals(Region.key(world,-1,0), Region.key(world,0,0));
        assertNotEquals(Region.key(world,0,128), Region.key(world,0,127));
        assertNotEquals(Region.key(world,0,0), Region.key(UUID.randomUUID(),0,0));
    }

    @Test void crossingOnlyOnce() {
        Region r = new Region(0);
        assertFalse(r.change(ARROWS,23,24));
        assertTrue(r.change(ARROWS,1,24));
        assertFalse(r.change(ARROWS,80,24));
        assertEquals(48,r.score(ARROWS));
        assertEquals(0,r.score(MINING));
    }

    @Test void twoActionsWithDecayActivateAtTwo() {
        for (var activity : Region.Activity.values()) {
            Region r = new Region(0);
            r.change(activity,1,2);
            r.decay(750,4);
            assertEquals(1,r.score(activity));
            assertTrue(r.change(activity,1,2));
            r.decay(1500,4);
            assertEquals(2,r.score(activity));
            Region restored = Region.decode(r.encode());
            restored.decay(900001,4);
            assertEquals(1,restored.score(activity));
        }
    }

    @Test void repeatedReadsDoNotEraseFractionalDecay() {
        Region r = new Region(0);
        for (int i = 0; i < 5; i++) {
            r.change(MINING,1,10);
            r.decay((i+1)*240000L,4);
        }
        assertEquals(4,r.score(MINING));
    }

    @Test void recovery() {
        Region r = new Region(0);
        r.change(LOGGING,9,80);
        r.change(LOGGING,-6,80);
        assertEquals(3,r.score(LOGGING));
        r.change(LOGGING,-6,80);
        assertTrue(r.empty());
    }

    @Test void restartAndOfflineDecay() {
        Region r = new Region(0);
        r.change(HIGH_BUILDS,50,40);
        r.decay(1800000,4);
        Region restored = Region.decode(r.encode());
        restored.decay(3600000,4);
        assertEquals(46,restored.score(HIGH_BUILDS));
        restored.decay(0,4);
        assertEquals(46,restored.score(HIGH_BUILDS));
        restored.decay(86400000,4);
        assertTrue(restored.empty());
    }

    @Test void rejectsBrokenRecords() {
        for (String s : new String[]{"1,2", "1,0,NaN,1,2", "0,0,0,-2,0", "x,1,2,3,4"})
            assertThrows(IllegalArgumentException.class, () -> Region.decode(s));
    }
}
