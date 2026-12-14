package vn.worldevolution;

import java.util.Locale;
import java.util.function.IntSupplier;

/** One persistent clock per world. Time is the world's full day time, not wall time. */
final class EventCycle {
    enum Kind {
        NONE("Yên bình","Không có sự kiện"),
        BLOODMOON("Trăng máu","Quái mạnh hơn và cho thêm XP"),
        HARVEST("Mùa bội thu","Cây chín có thể cho thêm nông sản"),
        VEINS("Mạch quặng","Quặng có XP cho thêm kinh nghiệm"),
        RENEWAL("Rừng hồi sinh","Cây mọc phục hồi rừng nhanh hơn");

        final String title, description;
        Kind(String title, String description) { this.title=title; this.description=description; }
        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    record Rules(int base, int increment, int cap, int harvest, int veins, int renewal) {
        int bloodChance(int kills) {
            return (int)Math.min(cap, base + (long)increment * kills);
        }

        Kind day(int roll) {
            if (roll < harvest) return Kind.HARVEST;
            if (roll < harvest + veins) return Kind.VEINS;
            if (roll < harvest + veins + renewal) return Kind.RENEWAL;
            return Kind.NONE;
        }
    }

    record End(Kind kind, int kills) {}
    private long phase = Long.MIN_VALUE;
    private long until;
    private int pressure, kills;
    private Kind active = Kind.NONE;

    Kind active() { return active; }
    int pressure() { return pressure; }
    int kills() { return kills; }
    long remaining(long now) { return Math.max(0, until-now); }

    void kill() {
        if (active == Kind.BLOODMOON) kills = Math.min(1000000, kills+1);
        else pressure = Math.min(1000000, pressure+1);
    }

    private static long phase(long now) {
        return Math.floorDiv(now,24000)*2 + (Math.floorMod(now,24000)>=13000 ? 1 : 0);
    }

    void start(Kind kind, long now, long duration) {
        phase = phase(now);
        active = kind;
        until = now + duration;
        kills = 0;
        if (kind == Kind.BLOODMOON) pressure=0;
    }

    void stop(long now) {
        phase = phase(now);
        active = Kind.NONE;
        kills = 0;
        until = 0;
    }

    End advance(long now, Rules rules, IntSupplier roll) {
        long current = phase(now);
        if (current < phase) { stop(now); return null; }
        End ended = null;
        if (active != Kind.NONE && now >= until) {
            ended = new End(active,kills);
            active = Kind.NONE;
            until = 0;
            kills = 0;
        }
        if (current == phase) return ended;
        phase = current;
        if (active != Kind.NONE) return ended;
        int time = Math.floorMod(now,24000);
        if (time>=13000) {
            int chance = rules.bloodChance(pressure);
            pressure=0;
            if (roll.getAsInt() < chance) start(Kind.BLOODMOON,now,24000-time);
        } else if (time<12000) {
            Kind choice = rules.day(roll.getAsInt());
            if (choice != Kind.NONE) start(choice,now,12000-time);
        }
        return ended;
    }

    String encode() { return phase + "," + active.name() + "," + until + "," + pressure + "," + kills; }

    static EventCycle decode(String text) {
        EventCycle cycle = new EventCycle();
        if (text==null) return cycle;
        String[] fields=text.split(",",-1);
        if (fields.length!=5) throw new IllegalArgumentException("Invalid event state");
        cycle.phase=Long.parseLong(fields[0]);
        cycle.active=Kind.valueOf(fields[1]);
        cycle.until=Long.parseLong(fields[2]);
        cycle.pressure=Integer.parseInt(fields[3]);
        cycle.kills=Integer.parseInt(fields[4]);
        if (cycle.pressure<0 || cycle.kills<0) throw new IllegalArgumentException("Invalid counters");
        return cycle;
    }
}
