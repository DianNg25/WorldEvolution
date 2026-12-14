package vn.worldevolution;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.configuration.file.YamlConfiguration;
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
    private final Map<Combo,Integer> chances = new EnumMap<>(Combo.class);
    private Dashboard dashboard;
    WorldEvents events;
    private boolean announce;
    private final Map<String,Region> regions = new HashMap<>();
    final Map<Activity,Integer> limits = new EnumMap<>(Activity.class);
    private final Set<Zombie> climbing = Collections.newSetFromMap(new WeakHashMap<>());
    private Set<String> disabled;
    private RegionWriter writer;
    private boolean dirty;
    private int shieldChance, climbChance, oreChance, cropChance, height;
    private double rate;

    @Override public void onEnable() {
        saveDefaultConfig();
        Path file = getDataFolder().toPath().resolve("regions.properties");
        try {
            // Preserve the original files when upgrading an older installation.
            Path config = file.resolveSibling("config.yml");
            if (!getConfig().contains("events", true)) {
                YamlConfiguration validated = new YamlConfiguration();
                validated.load(config.toFile());
                Path backup = file.resolveSibling("config-pre-1.2.yml");
                if (!Files.exists(backup)) Files.copy(config, backup);
                getConfig().options().copyDefaults(true);
                saveConfig();
            }
            settings();
            if (Files.exists(file)) {
                Properties data = new Properties();
                try (Reader reader = Files.newBufferedReader(file)) { data.load(reader); }
                boolean legacy = false;
                for (String key : data.stringPropertyNames()) {
                    String record = data.getProperty(key);
                    regions.put(key, Region.decode(record));
                    if (!legacy && record.split(",", -1).length == 5) legacy = true;
                }
                Path backup = file.resolveSibling("regions-pre-1.1.properties");
                if (legacy && !Files.exists(backup)) Files.copy(file, backup);
            }
        } catch (IOException | IllegalArgumentException | org.bukkit.configuration.InvalidConfigurationException ex) {
            getLogger().log(Level.SEVERE, "Không thể nạp cấu hình hoặc dữ liệu vùng. Đã dừng để bảo vệ dữ liệu.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        writer = new RegionWriter(file, getLogger());
        for (World world : Bukkit.getWorlds()) track(world.getEntitiesByClass(Zombie.class));
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Reactions(this), this);
        events = new WorldEvents(this);
        getServer().getPluginManager().registerEvents(events,this);
        getServer().getScheduler().runTaskTimer(this,events::update,1,20);
        dashboard = new Dashboard(this);
        getServer().getPluginManager().registerEvents(dashboard, this);
        getServer().getScheduler().runTaskTimer(this, dashboard::update, 20, 20);
        getServer().getScheduler().runTaskTimer(this, this::climb, 5, 5);
        getServer().getScheduler().runTaskTimer(this, () -> {
            if (dirty || writer.needsRetry()) save();
        }, 1200, 1200);
    }

    private void settings() {
        announce = getConfig().getBoolean("combo-messages", true);
        boolean master = getConfig().getBoolean("combos-enabled", true);
        for (Combo c : Combo.ALL) {
            int chance = getConfig().getInt(c.path + ".chance", c.defaultChance);
            chances.put(c, master && getConfig().getBoolean(c.path + ".enabled", true)
                    ? Math.clamp(chance, 0, 100) : 0);
        }
        disabled = new HashSet<>(getConfig().getStringList("disabled-worlds"));
        shieldChance = getConfig().getInt("shield-percent");
        climbChance = getConfig().getInt("climb-percent");
        oreChance = getConfig().getInt("ore-penalty-percent");
        cropChance = getConfig().getInt("crop-delay-percent");
        height = getConfig().getInt("height-above-sea");
        rate = Math.max(0, getConfig().getDouble("decay-per-hour", 4));
        if (!Double.isFinite(rate)) rate = 4;
        for (Activity a : Activity.values()) {
            String name = a.name().toLowerCase(Locale.ROOT).replace('_','-');
            limits.put(a, Math.max(1, getConfig().getInt("thresholds." + name)));
        }
    }

    @Override public void onDisable() {
        if (events != null) events.flush();
        if (dashboard != null) dashboard.close();
        if (writer == null) return;
        try { save(); }
        finally { writer.close(); }
    }

    private void save() {
        writer.submit(regions, System.currentTimeMillis(), rate);
        dirty = false;
    }

    private String key(Location l) { return Region.key(l.getWorld().getUID(), l.getBlockX(), l.getBlockZ()); }
    boolean enabled(World w) { return !disabled.contains(w.getName()); }
    boolean enabled(Location l) { return enabled(l.getWorld()); }
    boolean survival(Player p) { return p.getGameMode() == GameMode.SURVIVAL; }
    private boolean roll(int chance) { return ThreadLocalRandom.current().nextInt(100) < chance; }

    Region lookup(Location l) {
        Region r = regions.get(key(l));
        if (r != null) r.decay(System.currentTimeMillis(), rate);
        return r;
    }

    private boolean active(Location l, Activity a) {
        if (!enabled(l)) return false;
        Region r = lookup(l);
        return r != null && r.score(a) >= limits.get(a);
    }

    int chance(Combo c) { return chances.get(c); }

    boolean triggers(Region region, Combo c) {
        int chance = chance(c);
        return c.active(region, limits, chance) && roll(chance);
    }

    boolean high(Location l) { return l.getBlockY() >= l.getWorld().getSeaLevel() + height; }

    void add(Location l, Activity a, int amount) {
        if (!enabled(l)) return;
        String regionKey = key(l);
        Region r = regions.get(regionKey);
        long now = System.currentTimeMillis();
        if (r == null) {
            if (amount < 0) return;
            r = new Region(now);
            regions.put(regionKey, r);
        } else r.decay(now, rate);
        dirty = true;
        if (r.change(a, amount, limits.get(a))) {
            String message = switch (a) {
                case ARROWS -> "Zombie bắt đầu mang khiên chống tên.";
                case HIGH_BUILDS -> "Zombie bắt đầu học leo tường.";
                case MINING -> "Mỏ cạn dần. Quặng có thể rơi ít vật phẩm hơn.";
                case LOGGING -> "Rừng suy giảm. Cây trồng lớn chậm hơn.";
                case HUNTING -> "Săn quái đạt ngưỡng.";
                case HARVEST -> "Thu hoạch đạt ngưỡng.";
            };
            if (announce) {
                StringJoiner names = new StringJoiner(", ");
                for (Combo c : Combo.ALL)
                    if (c.requires(a) && c.active(r, limits, chance(c))) names.add(c.label);
                if (names.length() > 0) message += " §bKết hợp • " + names;
            }
            int rx = l.getBlockX() >> 7, rz = l.getBlockZ() >> 7;
            for (Player p : l.getWorld().getPlayers()) {
                Location pos = p.getLocation();
                if ((pos.getBlockX() >> 7) == rx && (pos.getBlockZ() >> 7) == rz)
                    p.sendMessage("§6[WorldEvolution] §e" + message);
            }
        }
    }

    boolean ore(Material m) { return m.name().endsWith("_ORE") || m == Material.ANCIENT_DEBRIS; }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.MONITOR)
    public void broken(BlockBreakEvent e) {
        if (!survival(e.getPlayer())) return;
        Material m = e.getBlock().getType();
        if (ore(m)) add(e.getBlock().getLocation(), MINING, 1);
        else if (Tag.LOGS.isTagged(m)) add(e.getBlock().getLocation(), LOGGING, 1);
        else if (Reactions.crop(m) && Reactions.ripe(e.getBlock().getBlockData())) {
            Location l = e.getBlock().getLocation();
            add(l, HARVEST, 1);
            if (enabled(l) && triggers(lookup(l), Combo.ROTATION)) add(l, MINING, -2);
        }
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void drops(BlockDropItemEvent e) {
        if (!survival(e.getPlayer()) || !ore(e.getBlockState().getType())
            || !roll(oreChance) || !active(e.getBlock().getLocation(), MINING)) return;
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
            && high(l))
            add(l, HIGH_BUILDS, 1);
    }

    @EventHandler(ignoreCancelled=true)
    public void crop(BlockGrowEvent e) {
        switch (e.getBlock().getType()) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS -> {
                Location l = e.getBlock().getLocation();
                if (!enabled(l)) return;
                Region r = lookup(l);
                if (r != null && r.score(LOGGING) >= limits.get(LOGGING)
                        && (roll(cropChance) || triggers(r, Combo.DROUGHT))) e.setCancelled(true);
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
        Location location = z.getLocation();
        if (!enabled(location)) return;
        Region region = lookup(location);
        if (region == null) return;
        boolean siege = triggers(region, Combo.SIEGE);
        if ((siege || (region.score(ARROWS) >= limits.get(ARROWS) && roll(shieldChance)))
                && z.getEquipment().getItemInOffHand().getType().isAir()) {
            z.getEquipment().setItemInOffHand(new ItemStack(Material.SHIELD));
            z.getEquipment().setItemInOffHandDropChance(0);
            z.addScoreboardTag(SHIELD);
        }
        if (siege || (region.score(HIGH_BUILDS) >= limits.get(HIGH_BUILDS) && roll(climbChance))) {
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
        for (Iterator<Zombie> it = climbing.iterator(); it.hasNext();) {
            Zombie z = it.next();
            if (!z.isValid()) { it.remove(); continue; }
            if (!(z.getTarget() instanceof Player target)) continue;
            Location l = z.getLocation();
            if (!enabled(l) || !z.hasAI() || z.isInsideVehicle()) continue;
            Location goal = target.getLocation();
            double rise = goal.getY() - l.getY();
            if (rise < -1 || (rise < 0.25 && z.isOnGround())) continue;
            Vector delta = new Vector(goal.getX()-l.getX(), 0, goal.getZ()-l.getZ());
            if (delta.lengthSquared() < 0.001) continue;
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
        if (action.equals("event")) return events.command(sender,args);
        if (action.equals("reload") || action.equals("reset")) {
            if (!sender.hasPermission("worldevolution.admin")) {
                sender.sendMessage("§cBạn không có quyền quản trị.");
                return true;
            }
            if (action.equals("reload")) {
                double previousRate = rate;
                reloadConfig();
                settings();
                // Apply elapsed time at the old rate only when changing rates.
                // Ordinary reloads leave pending changes for the periodic writer.
                if (previousRate != rate) {
                    writer.submit(regions, System.currentTimeMillis(), previousRate);
                    dirty = false;
                }
                events.settings();
                events.update();
                dashboard.reload();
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
        if (!action.equals("status") && !action.equals("bar")) return false;
        if (!enabled(l)) { p.sendMessage("§7Thế giới này đã tắt tiến hóa."); return true; }
        if (action.equals("bar")) { dashboard.toggle(p); return true; }
        if (args.length == 0 && dashboard.open(p)) return true;
        Region r = lookup(l);
        p.sendMessage("§6WorldEvolution §f• Vùng " + Math.floorDiv(l.getBlockX(),128) + ", " + Math.floorDiv(l.getBlockZ(),128));
        for (Activity a : Activity.values()) {
            int value = r == null ? 0 : r.score(a);
            p.sendMessage((value >= limits.get(a) ? "§c● " : "§a○ ") + a.label + " §f" + value + "/" + limits.get(a));
        }
        StringJoiner activeNames = new StringJoiner(", ");
        for (Combo combo : Combo.ALL)
            if (combo.active(r, limits, chance(combo))) activeNames.add(combo.label);
        if (activeNames.length() > 0) p.sendMessage("§bKết hợp • " + activeNames);
        events.status(p);
        p.sendMessage("§7● Đang thích nghi • Giảm " + rate + " điểm/giờ");
        return true;
    }
}
