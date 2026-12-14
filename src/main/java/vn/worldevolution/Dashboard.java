package vn.worldevolution;

import org.bukkit.*;
import org.bukkit.boss.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import java.util.*;
import vn.worldevolution.Region.Activity;

final class Dashboard implements Listener {
    private static final Activity[] METRICS = Activity.values();
    private static final int[] SLOTS = {1,2,3,5,6,7};
    private static final Material[] ICONS = {Material.BOW,Material.SCAFFOLDING,Material.IRON_PICKAXE,
            Material.OAK_LOG,Material.ZOMBIE_HEAD,Material.WHEAT};
    private static final int REFRESH=47, BAR=49, CLOSE=51;
    private final WorldEvolution plugin;
    private final NamespacedKey hidden;
    private final Map<UUID,BossBar> bars = new HashMap<>();
    private final Map<View,ItemStack[]> templates = new LinkedHashMap<>();
    private final Map<UUID,Inventory> pending = new LinkedHashMap<>();
    private static final int OPEN_BUDGET = 4;
    private int opened;
    private List<Integer> layout;
    private boolean gui, boss;

    private static final class Menu implements InventoryHolder {
        private final Inventory inv = Bukkit.createInventory(this,54,"§2§lWorldEvolution §8• Tiến hóa");
        private View shown;
        @Override public Inventory getInventory() { return inv; }
    }

    private record View(UUID world, int x, int z, List<Integer> scores, boolean visible, EventCycle.Kind event) {}

    Dashboard(WorldEvolution plugin) {
        this.plugin = plugin;
        hidden = new NamespacedKey(plugin,"hide_bar");
        settings();
        layout = layoutSettings();
        Bukkit.getScheduler().runTaskTimer(plugin,this::drain,1,1);
    }

    private void settings() {
        gui = plugin.getConfig().getBoolean("gui-enabled", true);
        boss = plugin.getConfig().getBoolean("bossbar-enabled", true);
    }

    private List<Integer> layoutSettings() {
        List<Integer> values = new ArrayList<>();
        values.add(boss ? 1 : 0);
        for (Activity a : METRICS) values.add(plugin.limits.get(a));
        for (Combo c : Combo.ALL) values.add(plugin.chance(c));
        return values;
    }

    private boolean visible(Player p) {
        return boss && !p.getPersistentDataContainer().has(hidden, PersistentDataType.BYTE);
    }

    void toggle(Player p) {
        if (!boss) { p.sendMessage("§7Máy chủ đã tắt BossBar."); return; }
        var data = p.getPersistentDataContainer();
        if (visible(p)) data.set(hidden,PersistentDataType.BYTE,(byte)1);
        else data.remove(hidden);
        p.sendMessage(visible(p) ? "§aĐã bật BossBar." : "§7Đã ẩn BossBar.");
        update(p);
    }

    private static ItemStack item(Material icon, String title, String... lore) {
        ItemStack stack = new ItemStack(icon);
        var meta = stack.getItemMeta();
        meta.setDisplayName(title);
        meta.setLore(List.of(lore));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }

    private int count(Region region) {
        int n=0;
        for (Combo c : Combo.ALL) if (c.active(region,plugin.limits,plugin.chance(c))) n++;
        return n;
    }

    private ItemStack[] build(View view, Region region) {
        ItemStack[] items = new ItemStack[54];
        ItemStack pane = item(Material.GRAY_STAINED_GLASS_PANE," ");
        for (int i=0;i<54;i++) if (i%9==0 || i%9==8 || i/9==1 || i/9==5) items[i]=pane;
        items[13]=item(switch(view.event) {
            case BLOODMOON -> Material.REDSTONE_BLOCK;
            case VEINS -> Material.DIAMOND_ORE;
            case HARVEST -> Material.HAY_BLOCK;
            case RENEWAL -> Material.OAK_SAPLING;
            default -> Material.CLOCK;
        }, "§6"+view.event.title, "§f"+view.event.description,"§7/wevo event • Chi tiết sự kiện");
        items[4]=item(Material.COMPASS,"§6§lVùng "+view.x+", "+view.z,
                "§7Mỗi vùng rộng 128 × 128 block.","§bĐang hoạt động §f"+count(region)+" tổ hợp",
                "§7Di chuột lên biểu tượng để xem điều kiện.");
        for (Activity a : METRICS) {
            int i=a.ordinal(), score=view.scores.get(i), limit=plugin.limits.get(a);
            int filled=(int)Math.min(10,10.0*score/limit);
            items[SLOTS[i]]=item(ICONS[i],"§f§l"+a.label,
                    "§a"+"▰".repeat(filled)+"§8"+"▰".repeat(10-filled),
                    "§f"+score+" §7/ §f"+limit, score>=limit ? "§aĐạt ngưỡng" : "§eCòn thiếu "+(limit-score));
        }
        for (Combo c : Combo.ALL) {
            int chance=plugin.chance(c);
            boolean active=c.active(region,plugin.limits,chance);
            String state=chance==0 ? "§8Máy chủ đã tắt" : active ? "§a● Đang hoạt động" : "§e○ Chưa đủ điểm";
            int slot=20+(c.ordinal()/5)*9+c.ordinal()%5;
            items[slot]=item(chance==0 ? Material.GRAY_DYE : c.icon,(active?"§a§l":"§7")+c.label,
                    state,"§7"+c.first.label+" + "+c.second.label,"§f"+c.description,"§bXác suất §f"+chance+"%");
        }
        items[REFRESH]=item(Material.CLOCK,"§bCập nhật ngay","§7Bảng tự cập nhật mỗi giây.");
        items[BAR]=item(view.visible?Material.LIME_DYE:Material.GRAY_DYE,"§eBossBar",
                !boss?"§7Máy chủ đã tắt":view.visible?"§aĐang hiện • Nhấn để ẩn":"§7Đang ẩn • Nhấn để hiện");
        items[CLOSE]=item(Material.BARRIER,"§cĐóng bảng");
        return items;
    }

    private void render(Player player, Menu menu, Location l, Region region) {
        List<Integer> scores=new ArrayList<>(METRICS.length);
        for (Activity a : METRICS) scores.add(region==null?0:region.score(a));
        View key=new View(l.getWorld().getUID(),l.getBlockX()>>7,l.getBlockZ()>>7,scores,visible(player),plugin.events.current(l.getWorld()));
        if (key.equals(menu.shown)) return;
        if (templates.size()>=64) templates.remove(templates.keySet().iterator().next());
        menu.inv.setContents(templates.computeIfAbsent(key,k->build(k,region)));
        menu.shown=key;
    }

    boolean open(Player p) {
        if (!gui) return false;
        Inventory current = p.getOpenInventory().getTopInventory();
        if (current.getHolder() instanceof Menu) {
            update(p);
            return true;
        }
        if (opened>=OPEN_BUDGET || !pending.isEmpty()) pending.put(p.getUniqueId(),current);
        else show(p);
        return true;
    }

    // Spread simultaneous first opens over several ticks. Don't replace a
    // different inventory if the player has moved on while waiting.
    private void drain() {
        opened=0;
        while (opened<OPEN_BUDGET && !pending.isEmpty()) {
            UUID id=pending.keySet().iterator().next();
            Inventory expected=pending.remove(id);
            Player p=Bukkit.getPlayer(id);
            if (gui && p!=null && p.isOnline() && !p.isDead() && plugin.enabled(p.getLocation())
                    && expected.equals(p.getOpenInventory().getTopInventory())) show(p);
        }
    }

    private void show(Player p) {
        opened++;
        Menu menu=new Menu();
        Location l=p.getLocation();
        render(p,menu,l,plugin.lookup(l));
        p.openInventory(menu.inv);
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player p) || event.getClick()!=ClickType.LEFT) return;
        int slot=event.getRawSlot();
        if (slot!=CLOSE && slot!=BAR && slot!=REFRESH) return;
        Bukkit.getScheduler().runTask(plugin,()->{
            if (!p.isOnline() || p.getOpenInventory().getTopInventory().getHolder()!=menu) return;
            if (slot==CLOSE) p.closeInventory();
            else if (slot==BAR) toggle(p);
            else { menu.shown=null; update(p); }
        });
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    private void hide(Player p) {
        BossBar bar=bars.remove(p.getUniqueId());
        if (bar!=null) bar.removeAll();
    }

    @EventHandler public void quit(PlayerQuitEvent e) {
        pending.remove(e.getPlayer().getUniqueId());
        hide(e.getPlayer());
    }

    void update() { for (Player p:Bukkit.getOnlinePlayers()) update(p); }

    private void update(Player p) {
        InventoryHolder holder=p.getOpenInventory().getTopInventory().getHolder();
        Location l=p.getLocation();
        boolean enabled=plugin.enabled(l);
        if (holder instanceof Menu && (!enabled || !gui)) { p.closeInventory(); holder=null; }
        if (!enabled || !visible(p)) {
            hide(p);
            if (!(holder instanceof Menu)) return;
        }
        Region r=plugin.lookup(l);
        if (holder instanceof Menu menu) render(p,menu,l,r);
        if (!visible(p)) return;
        double sum=0;
        if (r!=null) for (Activity a:METRICS)
            sum+=Math.min(1.0,(double)r.score(a)/plugin.limits.get(a));
        double progress=sum/METRICS.length;
        EventCycle.Kind event=plugin.events.current(l.getWorld());
        boolean moon=event==EventCycle.Kind.BLOODMOON;
        String prefix=event==EventCycle.Kind.NONE ? "" : (moon?"§c":"§a")+event.title+" §8• ";
        String title=prefix+"§fVùng "+(l.getBlockX()>>7)+", "+(l.getBlockZ()>>7)
                +" §8• §bTiến hóa "+Math.round(progress*100)+"% §8• §e"+count(r)+" tổ hợp";
        BarColor color=moon || progress>=0.8?BarColor.RED:progress>=0.5?BarColor.YELLOW:BarColor.GREEN;
        BossBar bar=bars.computeIfAbsent(p.getUniqueId(),id->{
            BossBar created=Bukkit.createBossBar(title,color,BarStyle.SEGMENTED_10);
            created.setProgress(progress);
            created.addPlayer(p);
            return created;
        });
        if (moon && !bar.hasFlag(BarFlag.DARKEN_SKY)) bar.addFlag(BarFlag.DARKEN_SKY);
        if (!moon && bar.hasFlag(BarFlag.DARKEN_SKY)) bar.removeFlag(BarFlag.DARKEN_SKY);
        if (!title.equals(bar.getTitle())) bar.setTitle(title);
        if (color!=bar.getColor()) bar.setColor(color);
        if (Math.abs(progress-bar.getProgress())>0.00001) bar.setProgress(progress);
    }

    void reload() {
        settings();
        if (!gui) pending.clear();
        List<Integer> next = layoutSettings();
        if (!layout.equals(next)) {
            layout = next;
            templates.clear();
            for (Player p:Bukkit.getOnlinePlayers())
                if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu m) m.shown=null;
        }
        update();
    }

    void close() {
        pending.clear();
        bars.values().forEach(BossBar::removeAll);
        bars.clear();
        for (Player p:Bukkit.getOnlinePlayers())
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof Menu) p.closeInventory();
    }
}
