package dev.practice.core;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class Commands implements CommandExecutor {
    private final PracticeCore pl;

    public Commands(PracticeCore pl) {
        this.pl = pl;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        switch (cmd.getName().toLowerCase()) {
            case "spawn":
                return spawn(s);
            case "party":
                return party(s, a);
            case "duel":
                return duel(s, a);
            case "practice":
                return admin(s, a);
            default:
                return false;
        }
    }

    private boolean spawn(CommandSender s) {
        if (!(s instanceof Player p)) return true;
        if (pl.duels.inDuel(p)) {
            pl.msg(p, "&cYou can't do that during a duel.");
            return true;
        }
        pl.duels.leaveQueue(p);
        p.teleport(pl.spawn());
        return true;
    }

    private boolean party(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) return true;
        if (a.length == 0) {
            pl.msg(p, "/party create | invite <player> | accept | leave | kick <player> | list");
            return true;
        }
        switch (a[0].toLowerCase()) {
            case "create" -> pl.parties.create(p);
            case "invite" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (t == null) pl.msg(p, "&cPlayer not found.");
                else pl.parties.invite(p, t);
            }
            case "accept" -> pl.parties.accept(p);
            case "leave" -> pl.parties.leave(p);
            case "kick" -> {
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (t == null) pl.msg(p, "&cPlayer not found.");
                else pl.parties.kick(p, t);
            }
            case "list" -> pl.parties.list(p);
            default -> pl.msg(p, "&cUnknown subcommand.");
        }
        return true;
    }

    private boolean duel(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) return true;
        if (a.length == 0) {
            pl.msg(p, "/duel <player> <kit>  |  /duel accept <player>");
            return true;
        }
        if (a[0].equalsIgnoreCase("accept")) {
            if (a.length < 2) pl.msg(p, "/duel accept <player>");
            else pl.duels.accept(p, a[1]);
            return true;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        Kits.Kit k = a.length > 1 ? pl.kits.kits.get(a[1].toLowerCase()) : null;
        if (t == null || k == null) {
            pl.msg(p, "&cUsage: /duel <player> <kit>. Kits: " + String.join(", ", pl.kits.kits.keySet()));
        } else {
            pl.duels.request(p, t, k);
        }
        return true;
    }

    private boolean admin(CommandSender s, String[] a) {
        if (!s.hasPermission("practice.admin")) {
            pl.msg(s, "&cNo permission.");
            return true;
        }
        if (a.length == 0) {
            pl.msg(s, "/practice setspawn | setarena <name> <1|2> | reload");
            return true;
        }
        switch (a[0].toLowerCase()) {
            case "setspawn" -> {
                if (!(s instanceof Player p)) return true;
                pl.getConfig().set("spawn", p.getLocation());
                pl.saveConfig();
                pl.msg(p, "&aLobby spawn set.");
            }
            case "setarena" -> {
                if (!(s instanceof Player p)) return true;
                if (a.length < 3 || !(a[2].equals("1") || a[2].equals("2"))) {
                    pl.msg(p, "/practice setarena <name> <1|2>");
                    return true;
                }
                pl.getConfig().set("arenas." + a[1].toLowerCase() + "." + a[2], p.getLocation());
                pl.saveConfig();
                pl.msg(p, "&aArena &f" + a[1] + " &aspawn " + a[2] + " set.");
            }
            case "reload" -> {
                pl.reloadConfig();
                pl.kits.load();
                pl.msg(s, "&aReloaded config and kits.");
            }
            default -> pl.msg(s, "&cUnknown subcommand.");
        }
        return true;
    }
}
