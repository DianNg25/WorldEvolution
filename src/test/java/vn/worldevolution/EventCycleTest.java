package vn.worldevolution;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static vn.worldevolution.EventCycle.Kind.*;

class EventCycleTest {
    private final EventCycle.Rules rules = new EventCycle.Rules(10,1,70,15,12,13);

    @Test void dayRangesAreExclusive() {
        assertEquals(HARVEST,rules.day(14));
        assertEquals(VEINS,rules.day(15));
        assertEquals(VEINS,rules.day(26));
        assertEquals(RENEWAL,rules.day(27));
        assertEquals(RENEWAL,rules.day(39));
        assertEquals(NONE,rules.day(40));
    }

    @Test void huntingIncreasesTheNextRollOnly() {
        EventCycle cycle=new EventCycle();
        cycle.advance(1000,rules,()->99);
        for(int i=0;i<6;i++) cycle.kill();
        assertEquals(16,rules.bloodChance(cycle.pressure()));
        assertEquals(70,rules.bloodChance(Integer.MAX_VALUE));
        cycle.advance(13000,rules,()->15);
        assertEquals(BLOODMOON,cycle.active());
        assertEquals(0,cycle.pressure());
        cycle.kill();
        cycle.kill();
        assertEquals(2,cycle.kills());
        assertEquals(0,cycle.pressure());
        EventCycle copy=EventCycle.decode(cycle.encode());
        copy.advance(18000,rules,()->fail("second night roll"));
        assertEquals(6000,copy.remaining(18000));
        var end=copy.advance(24000,rules,()->14);
        assertEquals(new EventCycle.End(BLOODMOON,2),end);
        assertEquals(HARVEST,copy.active());
        assertNull(copy.advance(24001,rules,()->fail("duplicate roll")));
        assertEquals(0,copy.kills());
    }

    @Test void stoppedNightDoesNotRestartOnReloadOrSleep() {
        EventCycle cycle=new EventCycle();
        cycle.advance(13500,rules,()->0);
        cycle.stop(14000);
        EventCycle copy=EventCycle.decode(cycle.encode());
        copy.advance(14999,rules,()->fail("duplicate roll"));
        assertNull(copy.advance(24000,rules,()->99));
        assertEquals(NONE,copy.active());
    }

    @Test void manualEventDoesNotOverlapNaturalEvent() {
        EventCycle cycle=new EventCycle();
        cycle.start(RENEWAL,11900,3000);
        cycle.advance(13500,rules,()->fail("overlap"));
        assertEquals(RENEWAL,cycle.active());
        assertEquals(RENEWAL,cycle.advance(14900,rules,()->0).kind());
        assertEquals(NONE,cycle.active());
        cycle.advance(15000,rules,()->fail("same phase"));
    }

    @Test void missesDuskAndDisabledEventsStayOff() {
        EventCycle cycle=new EventCycle();
        cycle.advance(12000,rules,()->fail("dusk"));
        assertEquals(NONE,cycle.active());
        var off=new EventCycle.Rules(10,1,0,0,0,0);
        cycle.advance(13000,off,()->0);
        cycle.advance(24000,off,()->0);
        assertEquals(NONE,cycle.active());
    }

    @Test void rewindAndCorruptState() {
        EventCycle cycle=new EventCycle();
        cycle.start(BLOODMOON,40000,200);
        assertNull(cycle.advance(0,rules,()->0));
        assertEquals(NONE,cycle.active());
        assertThrows(IllegalArgumentException.class,()->EventCycle.decode("bad"));
        assertThrows(IllegalArgumentException.class,()->EventCycle.decode("1,NONE,100,0,-1"));
    }
}
