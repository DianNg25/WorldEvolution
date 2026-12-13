package vn.worldevolution;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.bukkit.configuration.file.YamlConfiguration;
import vn.worldevolution.Region.Activity;
import static vn.worldevolution.Region.Activity.*;

class ComboTest {
    @Test void legacyRegionsPreserveEveryOldColumn() {
        Region old = Region.decode("42,2.25,5.25,8.25,11.25");
        assertEquals(3,old.score(ARROWS));
        assertEquals(6,old.score(HIGH_BUILDS));
        assertEquals(9,old.score(MINING));
        assertEquals(12,old.score(LOGGING));
        assertEquals(0,old.score(HUNTING));
        assertEquals(0,old.score(HARVEST));
        assertEquals("42,2.25,5.25,8.25,11.25,0.0,0.0",old.encode());
        assertThrows(IllegalArgumentException.class,()->Region.decode("42,1,2,3,4,5"));
    }

    @Test void everyPairHasOneConfigurableEffect() throws Exception {
        var config = new YamlConfiguration();
        try (var reader = new java.io.InputStreamReader(getClass().getResourceAsStream("/config.yml"),
                java.nio.charset.StandardCharsets.UTF_8)) { config.load(reader); }
        Set<Set<Activity>> pairs = new HashSet<>();
        for (Combo combo : Combo.ALL) {
            assertTrue(pairs.add(Set.of(combo.first,combo.second)));
            assertTrue(config.getBoolean(combo.path+".enabled"));
            assertEquals(combo.defaultChance,config.getInt(combo.path+".chance"));
            assertTrue(combo.defaultChance>0 && combo.defaultChance<=100);
        }
        assertEquals(15,pairs.size());
        assertEquals(15,config.getConfigurationSection("combos").getKeys(false).size());
    }

    @Test void allActivationPatternsRespectDisabledPairs() {
        var limits = new EnumMap<Activity,Integer>(Activity.class);
        for (Activity a : Activity.values()) limits.put(a, 10);
        for (int mask=0; mask<64; mask++) {
            Region region = new Region(0);
            for (Activity a : Activity.values())
                region.change(a,(mask & (1 << a.ordinal()))!=0 ? 10 : 9,10);
            int count=0;
            for (Combo c : Combo.ALL) {
                assertFalse(c.active(null,limits,100));
                assertFalse(c.active(region,limits,0));
                boolean expected = region.score(c.first)>=10 && region.score(c.second)>=10;
                assertEquals(expected,c.active(region,limits,1));
                if (c.active(region,limits,100)) count++;
            }
            int n=Integer.bitCount(mask);
            assertEquals(n*(n-1)/2,count);
            region.decay(3600000,1);
            for (Combo c : Combo.ALL) assertFalse(c.active(region,limits,100));
        }
    }
}
