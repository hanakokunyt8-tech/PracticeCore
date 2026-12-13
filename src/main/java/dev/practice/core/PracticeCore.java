package dev.practice.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.List;

public class PracticeCore extends JavaPlugin {
    public Kits kits;
    public Settings settings;
    public Parties parties;
    public Duels duels;
    public Menus menus;
    public NamespacedKey actionKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        actionKey = new NamespacedKey(this, "action");

        kits = new Kits(this);
        settings = new Settings(this);
        parties = new Parties(this);
        duels = new Duels(this);
        menus = new Menus(this);

        getServer().getPluginManager().registerEvents(new Listeners(this), this);
        getServer().getPluginManager().registerEvents(menus, this);

        Commands cmds = new Commands(this);
        for (String n : new String[]{"party", "duel", "practice", "spawn"}) {
            PluginCommand cmd = getCommand(n);
            if (cmd != null) {
                cmd.setExecutor(cmds);
            } else {
                getLogger().warning("Command '" + n + "' is missing from plugin.yml!");
            }
        }
    }

    public static String c(String s) {
        return ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
    }

    public static Component comp(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s == null ? "" : s);
    }

    public void msg(CommandSender s, String text) {
        if (s == null) return;
        String prefix = getConfig().getString("prefix", "&b[Practice] &7");
        s.sendMessage(c(prefix + text));
    }

    public Location spawn() {
        Location l = getConfig().getLocation("spawn");
        if (l != null) {
            return l;
        }
        List<World> worlds = Bukkit.getWorlds();
        return worlds.isEmpty() ? null : worlds.get(0).getSpawnLocation();
    }

    /** Creates a menu/lobby item tagged with an action. */
    public ItemStack action(Material m, String name, String action, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;

        meta.setDisplayName(c(name));
        if (lore != null && lore.length > 0) {
            List<String> l = new ArrayList<>();
            for (String s : lore) {
                l.add(c(s));
            }
            meta.setLore(l);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, action);
        it.setItemMeta(meta);
        return it;
    }

    public String actionOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return null;
        return meta.getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);
    }

    /** Hotbar items shown in the lobby (changes when queued / in a party). */
    public void lobbyItems(Player p) {
        if (p == null) return;
        PlayerInventory inv = p.getInventory();
        inv.clear();

        if (duels.isQueued(p)) {
            inv.setItem(0, action(Material.BARRIER, "&cLeave Queue", "leave_queue"));
        } else {
            inv.setItem(0, action(Material.IRON_SWORD, "&bQueue Duels &7(Right Click)", "queue"));
        }

        if (parties.inParty(p)) {
            inv.setItem(1, action(Material.BARRIER, "&cLeave Party", "party_leave"));
        } else {
            inv.setItem(1, action(Material.GOAT_HORN, "&dCreate Party &7(Right Click)", "party_create"));
        }

        inv.setItem(4, action(Material.NETHER_STAR, "&eKit Editor &7(Right Click)", "editor"));
        inv.setItem(6, action(Material.BOOK, "&aSettings &7(Right Click)", "settings"));
        inv.setHeldItemSlot(0);
    }

    /** Refresh lobby items, but never while the player is in a duel. */
    public void refresh(Player p) {
        if (p == null || duels.inDuel(p)) return;
        lobbyItems(p);
    }

    public void applyTime(Player p) {
        if (p == null) return;
        p.setPlayerTime(settings.get(p.getUniqueId(), "day_time", true) ? 6000L : 18000L, false);
    }

    public void toLobby(Player p) {
        if (p == null) return;
        p.setGameMode(GameMode.SURVIVAL);
        p.setHealth(p.getMaxHealth());
        p.setFoodLevel(20);
        p.setSaturation(20f);
        p.setFireTicks(0);
        p.setFallDistance(0f);

        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) {
            p.removePotionEffect(e.getType());
        }

        Location targetSpawn = spawn();
        if (targetSpawn != null) {
            p.teleport(targetSpawn);
        }

        lobbyItems(p);
        applyTime(p);
    }
}
