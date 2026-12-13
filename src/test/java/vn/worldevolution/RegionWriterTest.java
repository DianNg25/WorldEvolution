package vn.worldevolution;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static vn.worldevolution.Region.Activity.*;

class RegionWriterTest {
    @TempDir Path dir;
    private final Logger log = Logger.getAnonymousLogger();

    private Properties read(Path file) throws IOException {
        Properties data = new Properties();
        try (var reader = Files.newBufferedReader(file)) { data.load(reader); }
        return data;
    }

    @Test void savesDetachedStateAndPrunesExpiredRegions() throws IOException {
        Path file = dir.resolve("regions.properties");
        var regions = new HashMap<String,Region>();
        Region live = new Region(0);
        live.change(MINING, 12, 20);
        regions.put("live",live);
        Region expired = new Region(0);
        expired.change(LOGGING, 1, 20);
        regions.put("expired",expired);
        try (var writer = new RegionWriter(file,log)) {
            writer.submit(regions,3600000,4);
            assertFalse(regions.containsKey("expired"));
            live.change(MINING, 8, 20);
            regions.clear();
        }
        Properties data = read(file);
        assertEquals(1,data.size());
        assertEquals(8,Region.decode(data.getProperty("live")).score(MINING));
        assertFalse(Files.exists(dir.resolve("regions.tmp")));
    }

    @Test void latestSnapshotWinsOnShutdownEvenAfterManyResets() throws IOException {
        Path file = dir.resolve("regions.properties");
        var regions = new HashMap<String,Region>();
        try (var writer = new RegionWriter(file,log)) {
            for (int i=0; i<100; i++) {
                regions.clear();
                Region r = new Region(i);
                r.change(ARROWS,i+1,100);
                regions.put("zone"+i,r);
                writer.submit(regions,i,0);
            }
        }
        Properties data = read(file);
        assertEquals(1,data.size());
        assertEquals(100,Region.decode(data.getProperty("zone99")).score(ARROWS));
    }

    @Test void emptySnapshotPersistsLastRegionReset() throws IOException {
        Path file = dir.resolve("regions.properties");
        Files.writeString(file,"old=0,1,2,3,4");
        try (var writer = new RegionWriter(file,log)) {
            writer.submit(new HashMap<>(),1000,4);
        }
        assertTrue(read(file).isEmpty());
    }

    @Test void writeFailurePreservesPreviousFileAndRequestsRetry() throws IOException {
        Path file = dir.resolve("regions.properties");
        Files.writeString(file,"old=0,1,2,3,4");
        Files.createDirectory(dir.resolve("regions.tmp"));
        log.setUseParentHandlers(false);
        var writer = new RegionWriter(file,log);
        try (writer) { writer.submit(new HashMap<>(),1,4); }
        assertTrue(writer.needsRetry());
        assertEquals("0,1,2,3,4",read(file).getProperty("old"));
    }
}
