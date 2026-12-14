package vn.worldevolution;

import org.bukkit.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import static vn.worldevolution.Combo.*;
import static vn.worldevolution.Region.Activity.*;

final class Reactions implements Listener {
    private final WorldEvolution plugin;

    Reactions(WorldEvolution plugin) { this.plugin = plugin; }

    static boolean crop(Material type) {
        return switch (type) {
            case WHEAT, POTATOES, CARROTS, BEETROOTS -> true;
            default -> false;
        };
    }

    static boolean ripe(BlockData data) {
        return data instanceof Ageable age && age.getAge() == age.getMaximumAge();
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void bonusExperience(BlockBreakEvent e) {
        if (!e.isDropItems() || !plugin.survival(e.getPlayer())) return;
        Material type = e.getBlock().getType();
        boolean ore = plugin.ore(type) && e.getExpToDrop() > 0;
        if (!ore && (!crop(type) || !ripe(e.getBlock().getBlockData()))) return;
        Location l = e.getBlock().getLocation();
        if (plugin.enabled(l) && plugin.triggers(plugin.lookup(l), ore ? PROSPECTOR : FIELD_TRAINING))
            e.setExpToDrop(e.getExpToDrop() + 1);
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void terraces(BlockDropItemEvent e) {
        Material type = e.getBlockState().getType();
        if (!crop(type) || !plugin.survival(e.getPlayer()) || !ripe(e.getBlockState().getBlockData())) return;
        Location l = e.getBlock().getLocation();
        if (!plugin.enabled(l)) return;
        int extra = plugin.events.bonusHarvest(l.getWorld()) ? 1 : 0;
        if (plugin.high(l) && plugin.triggers(plugin.lookup(l), TERRACES)) extra++;
        if (extra == 0) return;
        Material produce = switch (type) {
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case BEETROOTS -> Material.BEETROOT;
            default -> Material.WHEAT;
        };
        for (Item item : e.getItems()) {
            ItemStack stack = item.getItemStack();
            if (stack.getType() == produce && stack.getAmount() < stack.getMaxStackSize()) {
                stack.setAmount(Math.min(stack.getMaxStackSize(),stack.getAmount()+extra));
                item.setItemStack(stack);
                break;
            }
        }
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.MONITOR)
    public void tree(StructureGrowEvent e) {
        Location l = e.getLocation();
        if (!plugin.enabled(l) || e.getBlocks().stream().noneMatch(b -> Tag.LOGS.isTagged(b.getType()))) return;
        Region region = plugin.lookup(l);
        if (region == null) return;
        boolean canopy = plugin.triggers(region, CANOPY);
        int recovery = plugin.triggers(region, REFOREST) ? 12 : 6;
        plugin.add(l, LOGGING, -recovery-plugin.events.treeBonus(l.getWorld()));
        if (canopy) plugin.add(l, HIGH_BUILDS, -6);
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void fall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL
                || !(e.getEntity() instanceof Player p) || !plugin.survival(p)) return;
        Location l = p.getLocation();
        if (plugin.enabled(l) && plugin.triggers(plugin.lookup(l), SOFT_LANDING))
            e.setDamage(e.getDamage() * 0.75);
    }

    @EventHandler(ignoreCancelled=true)
    public void spawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;
        LivingEntity mob = e.getEntity();
        if (mob.getType() != EntityType.SKELETON && !(mob instanceof Spider)) return;
        Location l = mob.getLocation();
        if (!plugin.enabled(l)) return;
        Region region = plugin.lookup(l);
        if (mob instanceof Spider spider) {
            if (plugin.triggers(region, STALKER))
                spider.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,1200,0));
            if (plugin.triggers(region, CLIFF_SPIDER))
                spider.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST,1200,1));
        } else if (plugin.triggers(region, IRON_GUARD)) {
            var equipment = mob.getEquipment();
            ItemStack helmet = equipment.getHelmet();
            if (helmet == null || helmet.getType().isAir()) {
                equipment.setHelmet(new ItemStack(Material.IRON_HELMET));
                equipment.setHelmetDropChance(0);
            }
        }
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.HIGH)
    public void kill(EntityDeathEvent e) {
        if (!(e.getEntity() instanceof Monster mob)) return;
        Player killer = mob.getKiller();
        if (killer == null || !plugin.survival(killer)) return;
        Location l = mob.getLocation();
        if (!plugin.enabled(l)) return;
        Region r = plugin.lookup(l);
        if (e.getDroppedExp() > 0 && e.getDamageSource().getDirectEntity() instanceof AbstractArrow arrow
                && killer.equals(arrow.getShooter()) && plugin.triggers(r, MARKSMAN))
            e.setDroppedExp(e.getDroppedExp() + 2);
        if (mob instanceof Spider && plugin.triggers(r, SILK)
                && Boolean.TRUE.equals(l.getWorld().getGameRuleValue(GameRule.DO_MOB_LOOT)))
            e.getDrops().add(new ItemStack(Material.STRING));
        if (plugin.triggers(r, VITALITY))
            killer.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION,60,0));
    }

    @EventHandler(ignoreCancelled=true, priority=EventPriority.MONITOR)
    public void countKill(EntityDeathEvent e) {
        if (e.getEntity() instanceof Monster mob && mob.getKiller() instanceof Player p && plugin.survival(p))
            plugin.add(mob.getLocation(), HUNTING, 1);
    }
}
