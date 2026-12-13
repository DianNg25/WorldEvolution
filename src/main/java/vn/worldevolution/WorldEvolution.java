package vn.worldevolution;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import static vn.worldevolution.Region.Activity.*;
import vn.worldevolution.Region.Activity;

public final class WorldEvolution extends org.bukkit.plugin.java.JavaPlugin implements Listener {
    private static final String SHIELD = "wevo_shield", CLIMB = "wevo_climb";
    private static final Map<Activity,String> LABELS = Map.of(
        ARROWS, "Bắn cung", HIGH_BUILDS, "Xây trên cao", MINING, "Khai khoáng", LOGGING, "Chặt cây");
    private final Map<String,Region> regions = new HashMap<>();
    private final Map<Activity,Integer> limits = new EnumMap<>(Activity.class);
    private final Set<Zombie> climbing = Collections.newSetFromMap(new WeakHashMap<>());
    private Set<String> disabled;
    private Path file;
    private double rate;
    private boolean ready;

    @Override public void onEnable() {
        saveDefaultConfig();
        settings();
        file = getDataFolder().toPath().resolve("regions.properties");
        try {
            if (Files.exists(file)) {
                Properties data = new Properties();
                try (Reader reader = Files.newBufferedReader(file)) { data.load(reader); }
                for (String key : data.stringPropertyNames()) regions.put(key, Region.decode(data.getProperty(key)));
            }
        } catch (IOException | IllegalArgumentException ex) {
            getLogger().log(Level.SEVERE, "Không đọc được dữ liệu vùng. Đã dừng để bảo vệ dữ liệu.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        ready = true;
        for (World world : Bukkit.getWorlds()) track(world.getEntitiesByClass(Zombie.class));
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTaskTimer(this, this::climb, 5, 5);
        getServer().getScheduler().runTaskTimer(this, this::save, 1200, 1200);
    }

    private void settings() {
        disabled = new HashSet<>(getConfig().getStringList("disabled-worlds"));
        rate = Math.max(0, getConfig().getDouble("decay-per-hour", 4));
        if (!Double.isFinite(rate)) rate = 4;
        for (Activity a : Activity.values()) {
            String name = a.name().toLowerCase(Locale.ROOT).replace('_','-');
            limits.put(a, Math.max(1, getConfig().getInt("thresholds." + name, 50)));
        }
    }

    @Override public void onDisable() { if (ready) save(); }

    private void save() {
        long now = System.currentTimeMillis();
        Properties data = new Properties();
        regions.values().removeIf(r -> { r.decay(now, rate); return r.empty(); });
        regions.forEach((key,r) -> data.setProperty(key, r.encode()));
        Path tmp = file.resolveSibling("regions.tmp");
        try {
            try (Writer out = Files.newBufferedWriter(tmp)) { data.store(out, "WorldEvolution v1"); }
            try { Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException e) { getLogger().log(Level.SEVERE, "Lưu dữ liệu thất bại", e); }
    }

    private String key(Location l) { return Region.key(l.getWorld().getUID(), l.getBlockX(), l.getBlockZ()); }
    private boolean enabled(Location l) { return !disabled.contains(l.getWorld().getName()); }
    private boolean survival(Player p) { return p.getGameMode() == GameMode.SURVIVAL; }
    private boolean roll(String name) { return ThreadLocalRandom.current().nextInt(100) < getConfig().getInt(name + "-percent"); }

    private Region lookup(Location l) {
        Region r = regions.get(key(l));
        if (r != null) r.decay(System.currentTimeMillis(), rate);
        return r;
    }

    private boolean active(Location l, Activity a) {
        if (!enabled(l)) return false;
        Region r = lookup(l);
        return r != null && r.score(a) >= limits.get(a);
    }

    private void add(Location l, Activity a, int amount) {
        if (!enabled(l)) return;
        Region r = lookup(l);
        if (r == null) {
            if (amount < 0) return;
            r = new Region(System.currentTimeMillis());
            regions.put(key(l),r);
        }
        if (r.change(a, amount, limits.get(a))) {
            String message = switch (a) {
                case ARROWS -> "Zombie bắt đầu mang khiên chống tên.";
                case HIGH_BUILDS -> "Zombie bắt đầu học leo tường.";
                case MINING -> "Mỏ cạn dần. Quặng có thể rơi ít vật phẩm hơn.";
                case LOGGING -> "Rừng suy giảm. Cây trồng lớn chậm hơn.";
            };
            for (Player p : l.getWorld().getPlayers())
                if (key(p.getLocation()).equals(key(l))) p.sendMessage("§6[WorldEvolution] §e" + message);
        }
    }

    private boolean ore(Material m) { return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS; }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.MONITOR)
    public void broken(BlockBreakEvent e) {
        if (!survival(e.getPlayer())) return;
        Material m = e.getBlock().getType();
        if (ore(m)) add(e.getBlock().getLocation(), MINING, 1);
        if (Tag.LOGS.isTagged(m)) add(e.getBlock().getLocation(), LOGGING, 1);
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void drops(BlockDropItemEvent e) {
        if (!survival(e.getPlayer()) || !ore(e.getBlockState().getType())
            || !active(e.getBlock().getLocation(), MINING) || !roll("ore-penalty")) return;
        for (Item item : e.getItems()) {
            ItemStack stack = item.getItemStack();
            if (stack.getAmount() > 1 && !ore(stack.getType())) {
                stack.setAmount(stack.getAmount() - 1);
                item.setItemStack(stack);
                break;
            }
        }
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.MONITOR)
    public void placed(BlockPlaceEvent e) {
        Location l = e.getBlock().getLocation();
        if (e.canBuild() && survival(e.getPlayer()) && e.getBlock().getType().isSolid()
            && l.getBlockY() >= l.getWorld().getSeaLevel() + getConfig().getInt("height-above-sea"))
            add(l, HIGH_BUILDS, 1);
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.MONITOR)
    public void tree(StructureGrowEvent e) {
        if (e.getBlocks().stream().anyMatch(b -> Tag.LOGS.isTagged(b.getType()))) add(e.getLocation(), LOGGING, -6);
    }

    @EventHandler(ignoreCancelled=true)
    public void crop(BlockGrowEvent e) {
        switch (e.getBlock().getType()) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS -> {
                if (active(e.getBlock().getLocation(), LOGGING) && roll("crop-delay")) e.setCancelled(true);
            }
            default -> { }
        }
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.MONITOR)
    public void shot(EntityShootBowEvent e) {
        if (e.getEntity() instanceof Player p && survival(p) && e.getProjectile() instanceof AbstractArrow)
            add(p.getLocation(), ARROWS, 1);
    }

    @EventHandler(ignoreCancelled=true)
    public void spawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL
            || e.getEntityType() != EntityType.ZOMBIE || !(e.getEntity() instanceof Zombie z)) return;
        if (active(z.getLocation(), ARROWS) && roll("shield") && z.getEquipment().getItemInOffHand().getType().isAir()) {
            z.getEquipment().setItemInOffHand(new ItemStack(Material.SHIELD));
            z.getEquipment().setItemInOffHandDropChance(0);
            z.addScoreboardTag(SHIELD);
        }
        if (active(z.getLocation(), HIGH_BUILDS) && roll("climb")) {
            z.addScoreboardTag(CLIMB);
            climbing.add(z);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void hit(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Zombie z && z.getScoreboardTags().contains(SHIELD)
            && enabled(z.getLocation()) && z.getEquipment().getItemInOffHand().getType() == Material.SHIELD
            && e.getDamager() instanceof AbstractArrow arrow
            && z.getLocation().getDirection().dot(arrow.getVelocity()) < 0) e.setDamage(e.getDamage() * 0.4);
    }

    @EventHandler
    public void loaded(EntitiesLoadEvent e) { track(e.getEntities()); }

    private void track(Collection<? extends Entity> entities) {
        for (Entity entity : entities)
            if (entity instanceof Zombie z && z.getScoreboardTags().contains(CLIMB)) climbing.add(z);
    }

    private void climb() {
        climbing.removeIf(z -> !z.isValid());
        for (Zombie z : climbing) {
            if (!(z.getTarget() instanceof Player target)) continue;
            Location l = z.getLocation();
            if (!enabled(l) || !z.hasAI() || z.isInsideVehicle()) continue;
            Vector delta = target.getLocation().toVector().subtract(l.toVector());
            double rise = delta.getY();
            if (rise < -1 || delta.setY(0).lengthSquared() < 0.001) continue;
            Vector step = delta.normalize().multiply(0.55);
            Location ahead = l.clone().add(step);
            if (rise >= 0.25 && ahead.getBlock().getType().isSolid() && l.clone().add(0,2,0).getBlock().isPassable()) {
                z.setVelocity(step.multiply(0.3).setY(0.4));
            } else if (!z.isOnGround() && !z.isInWater() && ahead.getBlock().isPassable()
                    && ahead.clone().add(0,1,0).getBlock().isPassable()
                    && ahead.clone().subtract(0,1,0).getBlock().getType().isSolid()
                    && l.clone().subtract(0,1,0).getBlock().isPassable()) {
                // Horizontal motion is lost on wall collision. Move onto the ledge once clear.
                z.setVelocity(step.multiply(0.45).setY(z.getVelocity().getY()));
            }
        }
    }

    @Override public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String action = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        if (action.equals("reload") || action.equals("reset")) {
            if (!sender.hasPermission("worldevolution.admin")) {
                sender.sendMessage("§cBạn không có quyền quản trị.");
                return true;
            }
            if (action.equals("reload")) {
                save();
                reloadConfig();
                settings();
                sender.sendMessage("§aĐã nạp lại cấu hình.");
                return true;
            }
        }
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Lệnh này cần vị trí người chơi.");
            return true;
        }
        Location l = p.getLocation();
        if (action.equals("reset") && args.length == 2 && args[1].equalsIgnoreCase("confirm")) {
            regions.remove(key(l));
            save();
            p.sendMessage("§aĐã đặt lại vùng hiện tại.");
            return true;
        }
        if (!action.equals("status")) return false;
        if (!enabled(l)) { p.sendMessage("§7Thế giới này đã tắt tiến hóa."); return true; }
        Region r = lookup(l);
        p.sendMessage("§6WorldEvolution §f• Vùng " + Math.floorDiv(l.getBlockX(),128) + ", " + Math.floorDiv(l.getBlockZ(),128));
        for (Activity a : Activity.values()) {
            int value = r == null ? 0 : r.score(a);
            p.sendMessage((value >= limits.get(a) ? "§c● " : "§a○ ") + LABELS.get(a) + " §f" + value + "/" + limits.get(a));
        }
        p.sendMessage("§7● Đang thích nghi • Giảm " + rate + " điểm/giờ");
        return true;
    }
}
