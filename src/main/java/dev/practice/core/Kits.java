package dev.practice.core;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Kits {
    public record Kit(String id, String name, Material icon, ItemStack[] armor, Map<Integer, ItemStack> items) {}

    private final PracticeCore pl;
    public final Map<String, Kit> kits = new LinkedHashMap<>();
    private final File file;
    private final YamlConfiguration layouts;

    public Kits(PracticeCore pl) {
        this.pl = pl;
        pl.getDataFolder().mkdirs();
        file = new File(pl.getDataFolder(), "layouts.yml");
        layouts = YamlConfiguration.loadConfiguration(file);
        load();
    }

    public void load() {
        kits.clear();
        ConfigurationSection s = pl.getConfig().getConfigurationSection("kits");
        if (s == null) return;
        for (String id : s.getKeys(false)) {
            ConfigurationSection k = s.getConfigurationSection(id);
            if (k == null) continue;
            Material icon = Material.matchMaterial(k.getString("icon", "IRON_SWORD"));
            if (icon == null) icon = Material.IRON_SWORD;

            ItemStack[] armor = new ItemStack[4]; // boots, leggings, chestplate, helmet
            List<String> a = k.getStringList("armor"); // listed helmet -> boots
            for (int i = 0; i < Math.min(4, a.size()); i++) armor[3 - i] = parse(a.get(i));

            Map<Integer, ItemStack> items = new LinkedHashMap<>();
            ConfigurationSection is = k.getConfigurationSection("items");
            if (is != null) {
                for (String slot : is.getKeys(false)) {
                    ItemStack it = parse(is.getString(slot, ""));
                    if (it == null) continue;
                    try {
                        items.put(Integer.parseInt(slot), it);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            String fill = k.getString("fill");
            if (fill != null) {
                for (int slot = 0; slot < 36; slot++) {
                    if (!items.containsKey(slot)) {
                        ItemStack it = parse(fill);
                        if (it != null) items.put(slot, it);
                    }
                }
            }
            String kid = id.toLowerCase();
            kits.put(kid, new Kit(kid, k.getString("name", id), icon, armor, items));
        }
    }

    private ItemStack parse(String s) {
        if (s == null || s.isBlank()) return null;
        String[] t = s.trim().split("\\s+");
        Material m = Material.matchMaterial(t[0]);
        if (m == null) {
            pl.getLogger().warning("Unknown material in kit config: " + t[0]);
            return null;
        }
        ItemStack it = new ItemStack(m);
        for (int i = 1; i < t.length; i++) {
            String[] kv = t[i].split("=", 2);
            if (kv.length < 2) continue;
            try {
                switch (kv[0].toLowerCase()) {
                    case "amount" -> it.setAmount(Integer.parseInt(kv[1]));
                    case "potion" -> {
                        ItemMeta meta = it.getItemMeta();
                        if (meta instanceof PotionMeta pm) {
                            pm.setBasePotionType(PotionType.valueOf(kv[1].toUpperCase()));
                            it.setItemMeta(pm);
                        }
                    }
                    case "ench" -> {
                        for (String e : kv[1].split(",")) {
                            String[] x = e.split(":");
                            Enchantment en = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(x[0].toLowerCase()));
                            if (en != null) it.addUnsafeEnchantment(en, x.length > 1 ? Integer.parseInt(x[1]) : 1);
                        }
                    }
                    default -> { }
                }
            } catch (IllegalArgumentException ex) {
                pl.getLogger().warning("Bad item option '" + t[i] + "' in kit config");
            }
        }
        return it;
    }

    /** The player's saved layout for a kit, or the kit default. */
    public Map<Integer, ItemStack> layout(UUID u, Kit k) {
        ConfigurationSection s = layouts.getConfigurationSection(u + "." + k.id());
        if (s == null) return k.items();
        Map<Integer, ItemStack> m = new LinkedHashMap<>();
        for (String key : s.getKeys(false)) {
            ItemStack it = s.getItemStack(key);
            if (it != null) {
                try {
                    m.put(Integer.parseInt(key), it);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return m;
    }

    public void saveLayout(UUID u, Kit k, Map<Integer, ItemStack> m) {
        String path = u + "." + k.id();
        layouts.set(path, null);
        for (Map.Entry<Integer, ItemStack> e : m.entrySet()) layouts.set(path + "." + e.getKey(), e.getValue());
        save();
    }

    public void resetLayout(UUID u, Kit k) {
        layouts.set(u + "." + k.id(), null);
        save();
    }

    private void save() {
        try {
            layouts.save(file);
        } catch (IOException e) {
            pl.getLogger().warning("Could not save layouts: " + e.getMessage());
        }
    }

    public void apply(Player p, Kit k) {
        PlayerInventory inv = p.getInventory();
        inv.clear();
        ItemStack[] arm = new ItemStack[4];
        for (int i = 0; i < 4; i++) arm[i] = k.armor()[i] == null ? null : k.armor()[i].clone();
        inv.setArmorContents(arm);
        for (Map.Entry<Integer, ItemStack> e : layout(p.getUniqueId(), k).entrySet()) {
            int slot = e.getKey();
            if (slot >= 0 && slot < 36) inv.setItem(slot, e.getValue().clone());
        }
    }
}
