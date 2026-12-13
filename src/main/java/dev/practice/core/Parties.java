package dev.practice.core;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Parties {
    public static class Party {
        public UUID leader;
        public final Set<UUID> members = new LinkedHashSet<>();
    }

    private final PracticeCore pl;
    private final Map<UUID, Party> byMember = new HashMap<>();
    private final Map<UUID, UUID> invites = new HashMap<>(); // invitee -> leader

    public Parties(PracticeCore pl) {
        this.pl = pl;
    }

    public boolean inParty(Player p) {
        return byMember.containsKey(p.getUniqueId());
    }

    public Party get(Player p) {
        return byMember.get(p.getUniqueId());
    }

    private void broadcast(Party party, String text) {
        for (UUID u : party.members) {
            Player m = Bukkit.getPlayer(u);
            if (m != null) pl.msg(m, text);
        }
    }

    public void create(Player p) {
        if (inParty(p)) {
            pl.msg(p, "&cYou are already in a party.");
            return;
        }
        Party party = new Party();
        party.leader = p.getUniqueId();
        party.members.add(p.getUniqueId());
        byMember.put(p.getUniqueId(), party);
        pl.msg(p, "&aParty created. Invite players with &f/party invite <player>");
        pl.refresh(p);
    }

    public void invite(Player leader, Player target) {
        Party party = get(leader);
        if (party == null) {
            pl.msg(leader, "&cCreate a party first with /party create.");
            return;
        }
        if (!party.leader.equals(leader.getUniqueId())) {
            pl.msg(leader, "&cOnly the party leader can invite.");
            return;
        }
        if (target.equals(leader) || inParty(target)) {
            pl.msg(leader, "&cThat player can't be invited.");
            return;
        }
        if (!pl.settings.get(target.getUniqueId(), "party_invites", true)) {
            pl.msg(leader, "&cThat player isn't accepting party invites.");
            return;
        }
        invites.put(target.getUniqueId(), leader.getUniqueId());
        pl.msg(leader, "&aInvited &f" + target.getName());
        Component m = PracticeCore.comp("&d" + leader.getName() + " &7invited you to a party. ")
                .append(PracticeCore.comp("&a[ACCEPT]").clickEvent(ClickEvent.runCommand("/party accept")));
        target.sendMessage(m);
    }

    public void accept(Player p) {
        UUID lu = invites.remove(p.getUniqueId());
        Party party = lu == null ? null : byMember.get(lu);
        if (party == null) {
            pl.msg(p, "&cYou have no pending party invite.");
            return;
        }
        if (inParty(p)) {
            pl.msg(p, "&cLeave your current party first.");
            return;
        }
        party.members.add(p.getUniqueId());
        byMember.put(p.getUniqueId(), party);
        broadcast(party, "&a" + p.getName() + " joined the party.");
        pl.refresh(p);
    }

    public void leave(Player p) {
        Party party = byMember.remove(p.getUniqueId());
        if (party == null) {
            pl.msg(p, "&cYou are not in a party.");
            return;
        }
        party.members.remove(p.getUniqueId());
        if (party.leader.equals(p.getUniqueId())) {
            for (UUID u : new ArrayList<>(party.members)) {
                byMember.remove(u);
                Player m = Bukkit.getPlayer(u);
                if (m != null) {
                    pl.msg(m, "&cThe party was disbanded.");
                    pl.refresh(m);
                }
            }
            party.members.clear();
        } else {
            broadcast(party, "&c" + p.getName() + " left the party.");
        }
        pl.msg(p, "&7You left the party.");
        pl.refresh(p);
    }

    public void kick(Player leader, Player target) {
        Party party = get(leader);
        if (party == null || !party.leader.equals(leader.getUniqueId())) {
            pl.msg(leader, "&cOnly the party leader can kick.");
            return;
        }
        if (target.equals(leader) || get(target) != party) {
            pl.msg(leader, "&cThat player isn't in your party.");
            return;
        }
        party.members.remove(target.getUniqueId());
        byMember.remove(target.getUniqueId());
        pl.msg(target, "&cYou were kicked from the party.");
        pl.refresh(target);
        broadcast(party, "&c" + target.getName() + " was kicked.");
    }

    public void list(Player p) {
        Party party = get(p);
        if (party == null) {
            pl.msg(p, "&cYou are not in a party.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (UUID u : party.members) {
            Player m = Bukkit.getPlayer(u);
            if (sb.length() > 0) sb.append("&7, ");
            sb.append(u.equals(party.leader) ? "&6" : "&f").append(m != null ? m.getName() : "offline");
        }
        pl.msg(p, "Party: " + sb);
    }
}
