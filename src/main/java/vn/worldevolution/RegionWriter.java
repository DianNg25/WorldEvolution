package vn.worldevolution;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.*;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Only detached region copies cross the thread boundary. No Bukkit calls here. */
final class RegionWriter implements AutoCloseable {
    private final Path file;
    private final Logger log;
    private final AtomicBoolean failed = new AtomicBoolean();
    // Every task holds a complete snapshot. A newer one can replace a queued
    // snapshot, but must never race a write already in progress.
    private final ExecutorService worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(1), Thread.ofPlatform().name("WorldEvolution-save").daemon().factory(),
            new ThreadPoolExecutor.DiscardOldestPolicy());

    RegionWriter(Path file, Logger log) {
        this.file = file;
        this.log = log;
    }

    boolean needsRetry() { return failed.get(); }

    void submit(Map<String, Region> regions, long now, double rate) {
        Map<String, Region> snapshot = java.util.HashMap.newHashMap(regions.size());
        var entries = regions.entrySet().iterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            Region r = entry.getValue();
            r.decay(now, rate);
            if (r.empty()) entries.remove();
            else snapshot.put(entry.getKey(), r.copy());
        }
        worker.execute(() -> {
            try {
                write(snapshot);
                failed.set(false);
            } catch (IOException | RuntimeException ex) {
                failed.set(true);
                log.log(Level.SEVERE, "Không thể lưu dữ liệu vùng vào " + file, ex);
            }
        });
    }

    private void write(Map<String, Region> snapshot) throws IOException {
        Properties data = new Properties(snapshot.size());
        snapshot.forEach((key, region) -> data.setProperty(key, region.encode()));
        Path tmp = file.resolveSibling("regions.tmp");
        try (Writer out = Files.newBufferedWriter(tmp)) { data.store(out, "WorldEvolution v1"); }
        try {
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // Java 21 waits for the active and the latest pending write before shutdown.
    @Override public void close() { worker.close(); }
}
