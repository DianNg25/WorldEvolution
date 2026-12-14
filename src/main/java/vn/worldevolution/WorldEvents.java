package vn.worldevolution;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.world.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import static vn.worldevolution.EventCycle.Kind.*;
import vn.worldevolution.EventCycle.Kind;

final class WorldEvents implements Listener {
    private final WorldEvolution plugin;
    private final NamespacedKey clockKey, bossKey;
    private final Map<UUID,EventCycle> clocks = new HashMap<>();
    private final Set<Zombie> bosses = Collections.newSetFromMap(new WeakHashMap<>());
    private final EnumSet<Kind> allowed = EnumSet.noneOf(Kind.class);
    private static final String MOON = "events.bloodmoon.";
    private static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(210,30,38),1.2f);
    private EventCycle.Rules rules;
    private int duration, bonus, damage, cropChance, veinsXp, recovery, bossMinimum, bossChance, lifetime;
    private boolean particles;

    WorldEvents(WorldEvolution plugin) {
        this.plugin=plugin;
        clockKey=new NamespacedKey(plugin,"world_cycle");
        bossKey=new NamespacedKey(plugin,"moon_boss_until");
        settings();
        for (World w:Bukkit.getWorlds()) track(w.getEntitiesByClass(Zombie.class));
    }

    private static int percent(FileConfiguration cfg,String key) {
        return Math.clamp(cfg.getInt(key),0,100);
    }

    private int chance(FileConfiguration cfg,Kind kind) {
        return allowed.contains(kind) ? percent(cfg,"events."+kind.id()+".chance") : 0;
    }

    void settings() {
        FileConfiguration cfg=plugin.getConfig();
        allowed.clear();
        if (cfg.getBoolean("events.enabled"))
            for (Kind k:Kind.values())
                if (k!=NONE && cfg.getBoolean("events."+k.id()+".enabled")) allowed.add(k);
        rules=new EventCycle.Rules(percent(cfg,MOON+"base-percent"),percent(cfg,MOON+"per-kill-percent"),
                allowed.contains(BLOODMOON)?percent(cfg,MOON+"max-percent"):0,
                chance(cfg,HARVEST),chance(cfg,VEINS),chance(cfg,RENEWAL));
        duration=Math.clamp(cfg.getInt("events.manual-duration"),20,24000);
        damage=Math.clamp(cfg.getInt(MOON+"damage-bonus-percent"),0,200);
        bonus=Math.clamp(cfg.getInt(MOON+"bonus-xp"),0,100);
        particles=cfg.getBoolean(MOON+"particles");
        cropChance=percent(cfg,"events.harvest.extra-drop-percent");
        veinsXp=Math.clamp(cfg.getInt("events.veins.bonus-xp"),0,100);
        recovery=Math.clamp(cfg.getInt("events.renewal.extra-recovery"),0,1000);
        bossMinimum=Math.max(1,cfg.getInt(MOON+"boss.min-kills"));
        bossChance=cfg.getBoolean(MOON+"boss.enabled") ? percent(cfg,MOON+"boss.chance") : 0;
        lifetime=Math.clamp(cfg.getInt(MOON+"boss.lifetime-seconds"),10,3600);
    }

    private boolean available(World w) {
        return !allowed.isEmpty() && w.getEnvironment()==World.Environment.NORMAL && plugin.enabled(w);
    }

    private EventCycle clock(World w) {
        return clocks.computeIfAbsent(w.getUID(),id->{
            String data=w.getPersistentDataContainer().get(clockKey,PersistentDataType.STRING);
            try { return EventCycle.decode(data); }
            catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Đặt lại bộ đếm sự kiện lỗi của "+w.getName());
                return new EventCycle();
            }
        });
    }

    private void persist(World w,EventCycle state) {
        var data=w.getPersistentDataContainer();
        String next=state.encode();
        if (!next.equals(data.get(clockKey,PersistentDataType.STRING)))
            data.set(clockKey,PersistentDataType.STRING,next);
    }

    // A kill can happen between the last clock update and a server save.
    void flush() {
        for (World w:Bukkit.getWorlds()) {
            EventCycle state=clocks.get(w.getUID());
            if (state!=null) persist(w,state);
        }
    }

    @EventHandler public void saving(WorldSaveEvent e) {
        EventCycle state=clocks.get(e.getWorld().getUID());
        if (state!=null) persist(e.getWorld(),state);
    }

    Kind current(World w) {
        if (!available(w)) return NONE;
        EventCycle state=clock(w);
        return allowed.contains(state.active()) ? state.active() : NONE;
    }

    int treeBonus(World w) { return current(w)==RENEWAL ? recovery : 0; }

    private static int roll() { return ThreadLocalRandom.current().nextInt(100); }

    void update() {
        for (World w:Bukkit.getWorlds()) {
            if (w.getEnvironment()!=World.Environment.NORMAL) continue;
            EventCycle state=clock(w);
            long now=w.getFullTime();
            if (!available(w) || (state.active()!=NONE && !allowed.contains(state.active()))) {
                if (state.active()!=NONE) {
                    state.stop(now);
                    persist(w,state);
                }
                continue;
            }
            Kind before=state.active();
            EventCycle.End ended=state.advance(now,rules,WorldEvents::roll);
            persist(w,state);
            if (ended!=null) {
                announce(w,"§7Đã kết thúc "+ended.kind().title+".");
                if (ended.kind()==BLOODMOON && ended.kills()>=bossMinimum && roll()<bossChance)
                    spawnBoss(w);
            }
            if (state.active()!=NONE && (before!=state.active() || ended!=null)) begin(w,state.active());
            if (state.active()==BLOODMOON && particles)
                for (Player p:w.getPlayers())
                    p.spawnParticle(Particle.DUST,p.getLocation().add(0,2,0),6,3,1.5,3,0,RED);
        }
        for (Iterator<Zombie> it=bosses.iterator();it.hasNext();) {
            Zombie z=it.next();
            if (!z.isValid()) { it.remove(); continue; }
            Long expiry=z.getPersistentDataContainer().get(bossKey,PersistentDataType.LONG);
            if (expiry==null) it.remove();
            else if (expiry<=System.currentTimeMillis() || !available(z.getWorld())
                    || !allowed.contains(BLOODMOON) || bossChance==0) {
                z.remove();
                it.remove();
            }
        }
    }

    private void announce(World w,String text) {
        for (Player p:w.getPlayers()) p.sendMessage("§6[WorldEvolution] "+text);
    }

    private void begin(World w,Kind kind) {
        announce(w,(kind==BLOODMOON?"§c":"§a")+kind.title+" §7• "+kind.description);
        if (kind==BLOODMOON)
            for (Player p:w.getPlayers()) p.playSound(p.getLocation(),Sound.ENTITY_WOLF_HOWL,0.65f,0.8f);
    }

    private void spawnBoss(World w) {
        if (w.getDifficulty()==Difficulty.PEACEFUL) return;
        for (Zombie other:bosses) if (other.isValid() && other.getWorld()==w) return;
        List<Player> candidates=new ArrayList<>(w.getPlayers());
        Collections.shuffle(candidates);
        for (Player p:candidates) {
            if (!plugin.survival(p) || p.isDead()) continue;
            Location origin=p.getLocation();
            for (int i=0;i<8;i++) {
                double angle=i*Math.PI/4;
                int x=origin.getBlockX()+(int)Math.round(12*Math.cos(angle));
                int z=origin.getBlockZ()+(int)Math.round(12*Math.sin(angle));
                if (!w.isChunkLoaded(x>>4,z>>4)) continue;
                int y=w.getHighestBlockYAt(x,z,HeightMap.MOTION_BLOCKING_NO_LEAVES)+1;
                if (y<=w.getMinHeight() || y+1>=w.getMaxHeight() || Math.abs(y-origin.getY())>6) continue;
                Block floor=w.getBlockAt(x,y-1,z);
                Location at=new Location(w,x+0.5,y,z+0.5);
                if (!floor.getType().isSolid() || !w.getWorldBorder().isInside(at)
                        || !at.getBlock().getType().isAir() || !w.getBlockAt(x,y+1,z).getType().isAir()) continue;
                Zombie boss=w.spawn(at,Zombie.class,entity->{
                    entity.setAdult();
                    entity.setCustomName("§c§lChúa Trăng Máu");
                    entity.setCustomNameVisible(true);
                    entity.getAttribute(Attribute.MAX_HEALTH).setBaseValue(60);
                    entity.setHealth(60);
                    entity.setCanPickupItems(false);
                    entity.setRemoveWhenFarAway(false);
                    ItemStack helmet=new ItemStack(Material.IRON_HELMET);
                    var meta=helmet.getItemMeta();
                    meta.setUnbreakable(true);
                    helmet.setItemMeta(meta);
                    entity.getEquipment().setHelmet(helmet);
                    entity.getEquipment().setHelmetDropChance(0);
                    entity.getPersistentDataContainer().set(bossKey,PersistentDataType.LONG,
                            System.currentTimeMillis()+1000L*lifetime);
                });
                if (!boss.isValid()) return;
                bosses.add(boss);
                announce(w,"§cChúa Trăng Máu xuất hiện gần "+p.getName()+"!");
                return;
            }
        }
    }

    private void track(Collection<? extends Entity> entities) {
        for (Entity e:entities)
            if (e instanceof Zombie z && z.getPersistentDataContainer().has(bossKey,PersistentDataType.LONG))
                bosses.add(z);
    }

    @EventHandler public void loaded(EntitiesLoadEvent e) { track(e.getEntities()); }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.MONITOR)
    public void unload(WorldUnloadEvent e) {
        EventCycle state=clocks.remove(e.getWorld().getUID());
        if (state!=null) persist(e.getWorld(),state);
    }

    @EventHandler
    public void damage(EntityDamageByEntityEvent e) {
        if (e.isCancelled() || !(e.getEntity() instanceof Player p) || !plugin.survival(p)
                || current(p.getWorld())!=BLOODMOON) return;
        Entity source=e.getDamager();
        if (source instanceof Monster || (source instanceof Projectile arrow && arrow.getShooter() instanceof Monster))
            e.setDamage(e.getDamage()*(1+damage/100.0));
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void loot(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Monster monster)) return;
        Player p=monster.getKiller();
        World w=monster.getWorld();
        if (p==null || !plugin.survival(p) || !available(w)) return;
        if (current(w)==BLOODMOON && e.getDroppedExp()>0) e.setDroppedExp(e.getDroppedExp()+bonus);
        if (monster.getPersistentDataContainer().has(bossKey,PersistentDataType.LONG)
                && Boolean.TRUE.equals(w.getGameRuleValue(GameRule.DO_MOB_LOOT))) {
            e.getDrops().add(new ItemStack(Material.AMETHYST_SHARD,3));
            if (e.getDroppedExp()>0) e.setDroppedExp(e.getDroppedExp()+20);
        }
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.MONITOR)
    public void killed(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Monster mob)) return;
        Player p=mob.getKiller();
        if (p!=null && plugin.survival(p) && available(mob.getWorld()) && allowed.contains(BLOODMOON))
            clock(mob.getWorld()).kill();
    }

    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void mine(BlockBreakEvent e) {
        if (e.getExpToDrop()>0 && e.isDropItems() && plugin.ore(e.getBlock().getType())
                && plugin.survival(e.getPlayer()) && current(e.getBlock().getWorld())==VEINS)
            e.setExpToDrop(e.getExpToDrop()+veinsXp);
    }

    boolean bonusHarvest(World w) { return current(w)==HARVEST && roll()<cropChance; }

    void status(Player p) {
        World w=p.getWorld();
        if (!available(w)) { p.sendMessage("§7Sự kiện thế giới đang tắt."); return; }
        EventCycle state=clock(w);
        Kind kind=current(w);
        p.sendMessage("§6"+w.getName()+" §7• §f"+kind.title);
        if (kind!=NONE) p.sendMessage("§7"+kind.description+" • còn "+state.remaining(w.getFullTime())+" tick thế giới");
        if (kind==BLOODMOON) p.sendMessage("§cĐã hạ "+state.kills()+" quái trong đêm.");
        else if (allowed.contains(BLOODMOON))
            p.sendMessage("§dTrăng máu • "+rules.bloodChance(state.pressure())+"% • "+state.pressure()+" quái đã hạ");
    }

    boolean command(CommandSender sender,String[] args) {
        if (args.length==1 || args[1].equalsIgnoreCase("status")) {
            if (sender instanceof Player p) status(p);
            else for (World w:Bukkit.getWorlds()) if (available(w))
                sender.sendMessage(w.getName()+" • "+current(w).title);
            return true;
        }
        if (!sender.hasPermission("worldevolution.admin")) {
            sender.sendMessage("§cBạn không có quyền quản trị.");
            return true;
        }
        boolean start=args[1].equalsIgnoreCase("start");
        int index=start?3:2;
        if ((!start && !args[1].equalsIgnoreCase("stop")) || args.length<index || args.length>index+1) {
            sender.sendMessage("§e/wevo event start <bloodmoon|harvest|veins|renewal> [world] hoặc /wevo event stop [world]");
            return true;
        }
        World w=args.length>index ? Bukkit.getWorld(args[index]) : sender instanceof Player p?p.getWorld():null;
        if (w==null || !available(w)) { sender.sendMessage("§cHãy chọn một thế giới đang bật sự kiện."); return true; }
        EventCycle state=clock(w);
        if (start) {
            Kind kind;
            try { kind=Kind.valueOf(args[2].toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException e) { kind=NONE; }
            if (!allowed.contains(kind)) { sender.sendMessage("§cSự kiện không tồn tại hoặc đã tắt."); return true; }
            if (state.active()!=NONE) { sender.sendMessage("§eHãy dừng sự kiện hiện tại trước."); return true; }
            state.start(kind,w.getFullTime(),duration);
            begin(w,kind);
        } else {
            state.stop(w.getFullTime());
            announce(w,"§7Quản trị viên đã dừng sự kiện.");
        }
        persist(w,state);
        sender.sendMessage("§a"+w.getName()+" • "+state.active().title);
        return true;
    }
}
