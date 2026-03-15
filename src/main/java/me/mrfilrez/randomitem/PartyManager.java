package me.mrfilrez.randomitem;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PartyManager {
    private final RandomItemHunt plugin;
    // Target -> Inviter
    private final Map<UUID, UUID> invites = new HashMap<>();
    // Player -> Partner
    private final Map<UUID, UUID> parties = new HashMap<>();

    public PartyManager(RandomItemHunt plugin) {
        this.plugin = plugin;
    }

    public void invite(Player inviter, Player target) {
        MessageManager msgManager = plugin.getMessageManager();
        if (inviter.equals(target)) {
            inviter.sendMessage(msgManager.get("party_no_self"));
            return;
        }
        if (isInParty(inviter.getUniqueId())) {
            inviter.sendMessage(msgManager.get("party_already_in"));
            return;
        }
        if (isInParty(target.getUniqueId())) {
            inviter.sendMessage(msgManager.get("party_target_busy"));
            return;
        }

        invites.put(target.getUniqueId(), inviter.getUniqueId());

        inviter.sendMessage(msgManager.get("party_invite_sent", "player", target.getName()));
        target.sendMessage(msgManager.get("party_invite_received", "player", inviter.getName()));
    }

    public void accept(Player target, Player inviter) {
        MessageManager msgManager = plugin.getMessageManager();
        UUID inviterId = inviter.getUniqueId();
        if (!invites.containsKey(target.getUniqueId()) || !invites.get(target.getUniqueId()).equals(inviterId)) {
            target.sendMessage(msgManager.get("party_no_invite"));
            return;
        }
        if (isInParty(target.getUniqueId()) || isInParty(inviterId)) {
            target.sendMessage(msgManager.get("party_target_busy"));
            invites.remove(target.getUniqueId());
            return;
        }

        invites.remove(target.getUniqueId());
        parties.put(target.getUniqueId(), inviterId);
        parties.put(inviterId, target.getUniqueId());
        plugin.getLogger().info("Party formed: " + inviter.getName() + " and " + target.getName());

        target.sendMessage(msgManager.get("party_joined", "player", inviter.getName()));
        inviter.sendMessage(msgManager.get("party_member_joined", "player", target.getName()));
    }

    public void leave(Player player) {
        MessageManager msgManager = plugin.getMessageManager();
        UUID playerId = player.getUniqueId();
        if (!parties.containsKey(playerId)) {
            player.sendMessage(msgManager.get("party_not_in"));
            return;
        }

        UUID partnerId = parties.remove(playerId);
        parties.remove(partnerId);

        player.sendMessage(msgManager.get("party_left"));
        Player partner = org.bukkit.Bukkit.getPlayer(partnerId);
        if (partner != null && partner.isOnline()) {
            partner.sendMessage(msgManager.get("party_member_left", "player", player.getName()));
        }
    }

    public boolean isInParty(UUID uuid) {
        return parties.containsKey(uuid);
    }

    public UUID getPartner(UUID uuid) {
        return parties.get(uuid);
    }

    public Map<UUID, UUID> getParties() {
        return parties;
    }
}
