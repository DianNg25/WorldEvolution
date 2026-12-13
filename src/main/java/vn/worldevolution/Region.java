package vn.worldevolution;

import java.util.UUID;

final class Region {
    // Append only. Column order is part of the regions.properties format.
    enum Activity {
        ARROWS("Bắn cung"), HIGH_BUILDS("Xây trên cao"), MINING("Khai khoáng"),
        LOGGING("Chặt cây"), HUNTING("Săn quái"), HARVEST("Thu hoạch");

        final String label;
        Activity(String label) { this.label = label; }
    }
    private final double[] scores = new double[Activity.values().length];
    private long updated;

    Region(long now) { updated = now; }

    Region copy() {
        Region result = new Region(updated);
        System.arraycopy(scores, 0, result.scores, 0, scores.length);
        return result;
    }

    static String key(UUID world, int x, int z) {
        return world + "_" + Math.floorDiv(x, 128) + "_" + Math.floorDiv(z, 128);
    }

    void decay(long now, double rate) {
        if (now <= updated) return;
        double loss = (now - updated) / 3600000.0 * rate;
        for (int i = 0; i < scores.length; i++) scores[i] = Math.max(0, scores[i] - loss);
        updated = now;
    }

    // Retain fractional decay on disk, but charge only completed points in game.
    int score(Activity activity) { return (int) Math.ceil(scores[activity.ordinal()]); }

    boolean change(Activity activity, double amount, int threshold) {
        int before = score(activity);
        int i = activity.ordinal();
        scores[i] = Math.clamp(scores[i] + amount, 0, threshold * 2.0);
        return before < threshold && score(activity) >= threshold;
    }

    boolean empty() {
        for (double value : scores) if (value > 0) return false;
        return true;
    }

    String encode() {
        StringBuilder line = new StringBuilder(Long.toString(updated));
        for (double score : scores) line.append(',').append(score);
        return line.toString();
    }

    static Region decode(String line) {
        String[] fields = line.split(",", -1);
        Region result = new Region(Long.parseLong(fields[0]));
        if ((fields.length != 5 && fields.length != result.scores.length + 1) || result.updated < 0)
            throw new IllegalArgumentException("Invalid region");
        for (int i = 0; i < fields.length - 1; i++) {
            double value = Double.parseDouble(fields[i + 1]);
            if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid score");
            result.scores[i] = value;
        }
        return result;
    }
}
