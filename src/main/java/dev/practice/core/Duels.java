package dev.practice.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Duels {
    public enum Phase { COUNTDOWN, LIVE, ENDED }

    public static class Duel {
        public final Player a, b;
        public final Kits.Kit kit;
        public final String arena;
        public Phase phase = Phase.COUNTDOWN;

        Duel(Player a, Player b, Kits.Kit kit, String arena) {
            this.a = a;
            this.b = b;
            this.kit = kit;
            this.arena = arena;
        }

        public Player other(Player p) {
            return p.equals(a) ? b : a;
        }
    }

    private record Request(UUID from, String kit, long expires) {}

    private final PracticeCore pl;
    private final Map<String, Deque<UUID>> queues = new HashMap<>();
    private final Map<UUID, String> queued = new HashMap<>();
    private final Map<UUID, Duel> active = new HashMap<>();
    private final Set<String> busy = new HashSet<>();
    private final Map<UUID, Request> requests = new HashMap<>();

    public Duels(PracticeCore pl) {
        this.pl = pl;
    }

    public boolean isQueued(Player p) {
        return queued.containsKey(p.getUniqueId());
    }

    public boolean inDuel(Player p) {
        return active.containsKey(p.getUniqueId());
    }

    public Duel duelOf(Player p) {
        return active.get(p.getUniqueId());
    }

    public int queueSize(String kitId) {
        Deque<UUID> q = queues.get(kitId);
        return q == null ? 0 : q.size();
    }

    public void joinQueue(Player p, Kits.Kit k) {
        if (inDuel(p)) {
            pl.msg(p, "&cYou are already in a duel.");
            return;
        }
        if (isQueued(p)) {
            pl.msg(p, "&cYou are already in a queue. Use the barrier item to leave it.");
            return;
        }
        Deque<UUID> q = queues.computeIfAbsent(k.id(), x -> new ArrayDeque<>());
        Player opp = null;
        while (!q.isEmpty()) {
            UUID u = q.poll();
            Player c = Bukkit.getPlayer(u);
            if (c != null && c.isOnline() && k.id().equals(queued.get(u))) {
                opp = c;
                break;
            }
        }
        if (opp != null) {
            queued.remove(opp.getUniqueId());
            start(p, opp, k);
            return;
        }
        q.add(p.getUniqueId());
        queued.put(p.getUniqueId(), k.id());
        pl.lobbyItems(p);
        pl.msg(p, "Joined the queue for " + PracticeCore.c(k.name()) + "&7. Waiting for an opponent...");
    }

    public void leaveQueue(Player p) {
        String id = queued.remove(p.getUniqueId());
        if (id == null) return;
        Deque<UUID> q = queues.get(id);
        if (q != null) q.remove(p.getUniqueId());
        pl.lobbyItems(p);
        pl.msg(p, "&7You left the queue.");
    }

    private String freeArena() {
        ConfigurationSection s = pl.getConfig().getConfigurationSection("arenas");
        if (s == null) return null;
        for (String key : s.getKeys(false)) {
            if (busy.contains(key)) continue;
            if (pl.getConfig().getLocation("arenas." + key + ".1") != null
                    && pl.getConfig().getLocation("arenas." + key + ".2") != null) return key;
        }
        return null;
    }

    public void start(Player a, Player b, Kits.Kit k) {
        String arena = freeArena();
        if (arena == null) {
            pl.msg(a, "&cNo free arena right now.");
            pl.msg(b, "&cNo free arena right now.");
            pl.toLobby(a);
            pl.toLobby(b);
            return;
        }
        Location l1 = pl.getConfig().getLocation("arenas." + arena + ".1");
        Location l2 = pl.getConfig().getLocation("arenas." + arena + ".2");
        Duel d = new Duel(a, b, k, arena);
        busy.add(arena);
        active.put(a.getUniqueId(), d);
        active.put(b.getUniqueId(), d);

        for (Player p : new Player[]{a, b}) {
            queued.remove(p.getUniqueId());
            p.closeInventory();
            p.setGameMode(GameMode.SURVIVAL);
            p.setHealth(p.getMaxHealth());
            p.setFoodLevel(20);
            p.setSaturation(20f);
            p.setFireTicks(0);
            for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(e.getType());
            pl.kits.apply(p, k);
            pl.msg(p, "Duel vs &f" + d.other(p).getName() + " &7- kit " + PracticeCore.c(k.name()));
        }
        a.teleport(l1);
        b.teleport(l2);

        new BukkitRunnable() {
            int t = 3;

            @Override
            public void run() {
                if (d.phase == Phase.ENDED) {
                    cancel();
                    return;
                }
                if (t > 0) {
                    a.sendTitle(PracticeCore.c("&e" + t), "", 0, 25, 0);
                    b.sendTitle(PracticeCore.c("&e" + t), "", 0, 25, 0);
                    t--;
                } else {
                    d.phase = Phase.LIVE;
                    a.sendTitle(PracticeCore.c("&aFight!"), "", 0, 20, 10);
                    b.sendTitle(PracticeCore.c("&aFight!"), "", 0, 20, 10);
                    cancel();
                }
            }
        }.runTaskTimer(pl, 0L, 20L);
    }

    public void end(Duel d, Player winner, Player loser) {
        if (d.phase == Phase.ENDED) return;
        d.phase = Phase.ENDED;
        active.remove(d.a.getUniqueId());
        active.remove(d.b.getUniqueId());
        if (loser.isOnline()) loser.setGameMode(GameMode.SPECTATOR);
        for (Player p : new Player[]{d.a, d.b}) {
            if (p.isOnline()) {
                pl.msg(p, "&6" + winner.getName() + " &7won the duel against &6" + loser.getName() + "&7!");
            }
        }
        Bukkit.getScheduler().runTaskLater(pl, () -> {
            busy.remove(d.arena);
            for (Player p : new Player[]{d.a, d.b}) {
                if (p.isOnline() && !inDuel(p)) pl.toLobby(p);
            }
        }, 60L);
    }

    public void onQuit(Player p) {
        leaveQueue(p);
        Duel d = duelOf(p);
        if (d != null) end(d, d.other(p), p);
    }

    public void request(Player from, Player to, Kits.Kit k) {
        if (from.equals(to)) {
            pl.msg(from, "&cYou can't duel yourself.");
            return;
        }
        if (inDuel(from) || inDuel(to)) {
            pl.msg(from, "&cA player is already in a duel.");
            return;
        }
        if (!pl.settings.get(to.getUniqueId(), "duel_requests", true)) {
            pl.msg(from, "&cThat player isn't accepting duel requests.");
            return;
        }
        requests.put(to.getUniqueId(), new Request(from.getUniqueId(), k.id(), System.currentTimeMillis() + 30000L));
        pl.msg(from, "Duel request sent to &f" + to.getName());
        Component m = PracticeCore.comp("&b" + from.getName() + " &7challenged you to " + k.name() + "&7. ")
                .append(PracticeCore.comp("&a[ACCEPT]").clickEvent(ClickEvent.runCommand("/duel accept " + from.getName())));
        to.sendMessage(m);
    }

    public void accept(Player me, String name) {
        Request r = requests.get(me.getUniqueId());
        Player from = Bukkit.getPlayerExact(name);
        if (r == null || from == null || !r.from().equals(from.getUniqueId()) || r.expires() < System.currentTimeMillis()) {
            pl.msg(me, "&cNo valid duel request from that player.");
            return;
        }
        requests.remove(me.getUniqueId());
        Kits.Kit k = pl.kits.kits.get(r.kit());
        if (k == null || inDuel(from) || inDuel(me)) {
            pl.msg(me, "&cThat duel can't start right now.");
            return;
        }
        leaveQueue(from);
        leaveQueue(me);
        start(from, me, k);
    }
}
