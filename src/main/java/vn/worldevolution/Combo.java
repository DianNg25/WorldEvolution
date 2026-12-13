package vn.worldevolution;

import org.bukkit.Material;
import vn.worldevolution.Region.Activity;
import java.util.Locale;
import java.util.Map;
import static vn.worldevolution.Region.Activity.*;

enum Combo {
    SIEGE(ARROWS, HIGH_BUILDS, 35, Material.SHIELD, "Công thành",
            "Zombie vừa mang khiên vừa leo tường."),
    IRON_GUARD(ARROWS, MINING, 40, Material.IRON_HELMET, "Giáp mỏ",
            "Bộ xương đội mũ sắt nếu còn trống."),
    STALKER(ARROWS, LOGGING, 35, Material.SPIDER_EYE, "Nhện săn đêm",
            "Nhện nhận Tốc độ I trong 60 giây."),
    MARKSMAN(ARROWS, HUNTING, 30, Material.SPECTRAL_ARROW, "Thiện xạ",
            "Hạ quái bằng tên nhận thêm 2 XP."),
    FIELD_TRAINING(ARROWS, HARVEST, 20, Material.TARGET, "Luyện tập đồng quê",
            "Thu hoạch cây chín nhận thêm 1 XP."),
    CLIFF_SPIDER(HIGH_BUILDS, MINING, 45, Material.RABBIT_FOOT, "Nhện núi",
            "Nhện nhận Nhảy cao II trong 60 giây."),
    CANOPY(HIGH_BUILDS, LOGGING, 100, Material.OAK_LEAVES, "Tán rừng",
            "Cây gỗ mọc giảm 6 điểm xây trên cao."),
    SOFT_LANDING(HIGH_BUILDS, HUNTING, 100, Material.FEATHER, "Tiếp đất",
            "Giảm 25% sát thương khi rơi."),
    TERRACES(HIGH_BUILDS, HARVEST, 30, Material.WHEAT, "Ruộng bậc thang",
            "Thu hoạch trên cao được thêm 1 nông sản."),
    DROUGHT(MINING, LOGGING, 20, Material.DEAD_BUSH, "Hoang hóa",
            "Thêm một lần xét trì hoãn cây lớn."),
    PROSPECTOR(MINING, HUNTING, 35, Material.EXPERIENCE_BOTTLE, "Thợ mỏ lão luyện",
            "Quặng có XP cho thêm 1 XP."),
    ROTATION(MINING, HARVEST, 25, Material.GOLDEN_HOE, "Luân canh",
            "Thu hoạch giảm 2 điểm khai khoáng."),
    SILK(LOGGING, HUNTING, 30, Material.STRING, "Tơ rừng",
            "Hạ nhện nhận thêm 1 sợi tơ."),
    REFOREST(LOGGING, HARVEST, 100, Material.OAK_SAPLING, "Tái sinh rừng",
            "Cây gỗ mọc giảm thêm 6 điểm chặt cây."),
    VITALITY(HUNTING, HARVEST, 20, Material.GOLDEN_CARROT, "Sức sống",
            "Hạ quái nhận Hồi phục I trong 3 giây.");

    static final Combo[] ALL = values();
    final Activity first, second;
    final int defaultChance;
    final Material icon;
    final String label, description;
    final String path;

    Combo(Activity first, Activity second, int chance, Material icon, String label, String description) {
        this.first = first;
        this.second = second;
        this.defaultChance = chance;
        this.icon = icon;
        this.label = label;
        this.description = description;
        this.path = "combos." + name().toLowerCase(Locale.ROOT).replace('_','-');
    }

    boolean requires(Activity a) { return first == a || second == a; }

    boolean active(Region region, Map<Activity,Integer> limits, int chance) {
        return chance > 0 && region != null && region.score(first) >= limits.get(first)
                && region.score(second) >= limits.get(second);
    }
}
