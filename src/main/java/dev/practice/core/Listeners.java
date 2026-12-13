package dev.practice.core;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;

public class Listeners implements Listener {
    private final PracticeCore pl;

    public Listeners(PracticeCore pl) {
        this.pl = pl;
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        e.joinMessage(null);
        pl.toLobby(e.getPlayer());
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        e.quitMessage(null);
        pl.duels.onQuit(e.getPlayer());
        if (pl.parties.inParty(e.getPlayer())) pl.parties.leave(e.getPlayer());
    }

    @EventHandler
    public void interact(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        String a = pl.actionOf(e.getItem());
        if (a == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        switch (a) {
            case "queue" -> pl.menus.openSelect(p, "queue");
            case "leave_queue" -> pl.duels.leaveQueue(p);
            case "party_create" -> pl.parties.create(p);
            case "party_leave" -> pl.parties.leave(p);
            case "editor" -> pl.menus.openSelect(p, "edit");
            case "settings" -> pl.menus.openSettings(p);
            default -> { }
        }
    }

    // ----- world protection -----
    @EventHandler
    public void place(BlockPlaceEvent e) {
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) e.setCancelled(true);
    }

    @EventHandler
    public void breakBlock(BlockBreakEvent e) {
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) e.setCancelled(true);
    }

    @EventHandler
    public void drop(PlayerDropItemEvent e) {
        if (e.getPlayer().getGameMode() != GameMode.CREATIVE) e.setCancelled(true);
    }

    @EventHandler
    public void swap(PlayerSwapHandItemsEvent e) {
        if (!pl.duels.inDuel(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void pickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && p.getGameMode() != GameMode.CREATIVE) e.setCancelled(true);
    }

    @EventHandler
    public void food(FoodLevelChangeEvent e) {
        e.setCancelled(true);
    }

    @EventHandler
    public void lobbyClick(InventoryClickEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menus.MenuHolder) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (p.getGameMode() == GameMode.CREATIVE || pl.duels.inDuel(p)) return;
        e.setCancelled(true);
    }

    @EventHandler
    public void lobbyDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menus.MenuHolder) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (p.getGameMode() == GameMode.CREATIVE || pl.duels.inDuel(p)) return;
        e.setCancelled(true);
    }

    // ----- combat -----
    private boolean hasTotem(Player p) {
        return p.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || p.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void damage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Duels.Duel d = pl.duels.duelOf(p);
        if (d == null) {
            e.setCancelled(true);
            if (e.getCause() == EntityDamageEvent.DamageCause.VOID) p.teleport(pl.spawn());
            return;
        }
        if (d.phase != Duels.Phase.LIVE) {
            e.setCancelled(true);
            return;
        }
        if (hasTotem(p)) return; // let the totem pop normally
        if (p.getHealth() - e.getFinalDamage() <= 0) {
            e.setCancelled(true);
            pl.duels.end(d, d.other(p), p);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void pvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Entity dmg = e.getDamager();
        if (dmg instanceof Projectile pr && pr.getShooter() instanceof Entity shooter) dmg = shooter;
        if (dmg instanceof Player attacker) {
            Duels.Duel d = pl.duels.duelOf(victim);
            if (d == null || d != pl.duels.duelOf(attacker)) e.setCancelled(true);
        }
    }

    @EventHandler
    public void move(PlayerMoveEvent e) {
        Duels.Duel d = pl.duels.duelOf(e.getPlayer());
        if (d == null || d.phase != Duels.Phase.COUNTDOWN) return;
        Location f = e.getFrom();
        Location t = e.getTo();
        if (t != null && (f.getX() != t.getX() || f.getZ() != t.getZ())) {
            e.setTo(new Location(f.getWorld(), f.getX(), f.getY(), f.getZ(), t.getYaw(), t.getPitch()));
        }
    }
}
