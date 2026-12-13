package dev.practice.core;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class Menus implements Listener {
    public static class MenuHolder implements InventoryHolder {
        public final String type;
        public final String data;
        private Inventory inv;

        MenuHolder(String type, String data) {
            this.type = type;
            this.data = data;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private final PracticeCore pl;

    public Menus(PracticeCore pl) {
        this.pl = pl;
    }

    private Inventory create(String type, String data, int size, String title) {
        MenuHolder h = new MenuHolder(type, data);
        Inventory inv = Bukkit.createInventory(h, size, PracticeCore.comp(title));
        h.inv = inv;
        return inv;
    }

    private ItemStack filler() {
        ItemStack it = new ItemStack(Material.BLUE_STAINED_GLASS_PANE);
        ItemMeta m = it.getItemMeta();
        if (m != null) {
            m.setDisplayName(" ");
            it.setItemMeta(m);
        }
        return it;
    }

    // ---------- Queue / kit select ----------
    public void openSelect(Player p, String mode) {
        boolean queue = mode.equals("queue");
        Inventory inv = create("select_" + mode, "", 45, queue ? "&9Queue Duels" : "&9Select Kit");
        for (int i = 0; i < 45; i++) {
            int row = i / 9, col = i % 9;
            if (row == 0 || row == 4 || col == 0 || col == 8) inv.setItem(i, filler());
        }
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
        int i = 0;
        for (Kits.Kit k : pl.kits.kits.values()) {
            if (i >= slots.length) break;
            ItemStack it = queue
                    ? pl.action(k.icon(), k.name(), "kit:" + k.id(), "&7Click to join the queue", "&7Queued: &f" + pl.duels.queueSize(k.id()))
                    : pl.action(k.icon(), k.name(), "kit:" + k.id(), "&7Click to edit your layout");
            inv.setItem(slots[i++], it);
        }
        p.openInventory(inv);
    }

    // ---------- Kit editor ----------
    private static int toGui(int playerSlot) {
        return playerSlot < 9 ? 27 + playerSlot : playerSlot - 9;
    }

    private static int toPlayer(int guiSlot) {
        return guiSlot >= 27 ? guiSlot - 27 : guiSlot + 9;
    }

    public void openEditor(Player p, Kits.Kit k) {
        Inventory inv = create("editor", k.id(), 54, "&9Editing: " + k.name());
        for (int i = 36; i < 54; i++) inv.setItem(i, filler());
        for (Map.Entry<Integer, ItemStack> e : pl.kits.layout(p.getUniqueId(), k).entrySet()) {
            int slot = e.getKey();
            if (slot >= 0 && slot < 36) inv.setItem(toGui(slot), e.getValue().clone());
        }
        inv.setItem(48, pl.action(Material.LIME_DYE, "&aSave Layout", "save", "&7Saves your arrangement"));
        inv.setItem(50, pl.action(Material.RED_DYE, "&cReset Layout", "reset", "&7Back to the default layout"));
        p.openInventory(inv);
    }

    private void editorClick(InventoryClickEvent e, Player p, MenuHolder h) {
        e.setCancelled(true);
        Inventory top = e.getView().getTopInventory();
        if (e.getClickedInventory() != top) return;
        int raw = e.getRawSlot();
        if (raw >= 0 && raw < 36) {
            ClickType c = e.getClick();
            if (c == ClickType.LEFT || c == ClickType.RIGHT) e.setCancelled(false);
            return;
        }
        Kits.Kit k = pl.kits.kits.get(h.data);
        if (k == null) return;
        UUID u = p.getUniqueId();
        if (raw == 48) {
            Map<Integer, ItemStack> m = new LinkedHashMap<>();
            for (int g = 0; g < 36; g++) {
                ItemStack it = top.getItem(g);
                if (it != null && it.getType() != Material.AIR) m.put(toPlayer(g), it.clone());
            }
            pl.kits.saveLayout(u, k, m);
            pl.msg(p, "&aLayout saved for " + PracticeCore.c(k.name()));
            Bukkit.getScheduler().runTask(pl, (Runnable) p::closeInventory);
        } else if (raw == 50) {
            pl.kits.resetLayout(u, k);
            pl.msg(p, "&7Layout reset.");
            Bukkit.getScheduler().runTask(pl, (Runnable) () -> openEditor(p, k));
        }
    }

    // ---------- Settings ----------
    public void openSettings(Player p) {
        Inventory inv = create("settings", "", 27, "&cSettings");
        for (int i = 0; i < 27; i++) inv.setItem(i, filler());
        String[][] opts = {
                {"duel_requests", "Duel Requests", "Let players challenge you"},
                {"party_invites", "Party Invites", "Let players invite you to parties"},
                {"day_time", "Lobby Time: Day", "Off = night"}
        };
        int[] slots = {11, 13, 15};
        for (int i = 0; i < opts.length; i++) {
            boolean on = pl.settings.get(p.getUniqueId(), opts[i][0], true);
            inv.setItem(slots[i], pl.action(on ? Material.LIME_DYE : Material.GRAY_DYE,
                    (on ? "&a" : "&c") + opts[i][1], "set:" + opts[i][0],
                    "&7" + opts[i][2], "&7Status: " + (on ? "&aON" : "&cOFF")));
        }
        p.openInventory(inv);
    }

    // ---------- Events ----------
    @EventHandler
    public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder h)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (h.type.equals("editor")) {
            editorClick(e, p, h);
            return;
        }
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        String a = pl.actionOf(e.getCurrentItem());
        if (a == null) return;
        if (a.startsWith("kit:")) {
            Kits.Kit k = pl.kits.kits.get(a.substring(4));
            if (k == null) return;
            if (h.type.equals("select_queue")) {
                Bukkit.getScheduler().runTask(pl, (Runnable) () -> {
                    p.closeInventory();
                    pl.duels.joinQueue(p, k);
                });
            } else if (h.type.equals("select_edit")) {
                Bukkit.getScheduler().runTask(pl, (Runnable) () -> openEditor(p, k));
            }
        } else if (a.startsWith("set:")) {
            String key = a.substring(4);
            pl.settings.toggle(p.getUniqueId(), key);
            if (key.equals("day_time")) pl.applyTime(p);
            Bukkit.getScheduler().runTask(pl, (Runnable) () -> openSettings(p));
        }
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder h)) return;
        if (h.type.equals("editor")) {
            for (int raw : e.getRawSlots()) {
                if (raw >= 36) {
                    e.setCancelled(true);
                    return;
                }
            }
        } else {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void close(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof MenuHolder h && h.type.equals("editor")
                && e.getPlayer() instanceof Player p) {
            p.setItemOnCursor(null); // never let kit items leak into the lobby inventory
        }
    }
}
