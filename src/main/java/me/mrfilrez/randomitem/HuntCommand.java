package me.mrfilrez.randomitem;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class HuntCommand implements org.bukkit.command.TabExecutor {
    private final RandomItemHunt plugin;

    public HuntCommand(RandomItemHunt plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
            @NotNull String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelpMessage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "admin":
                if (!sender.hasPermission("itemhunt.admin")) {
                    sender.sendMessage(plugin.getMessageManager().get("no_permission"));
                    return true;
                }
                if (sender instanceof Player player) {
                    plugin.getAdminMenu().openMenu(player);
                } else {
                    sender.sendMessage(plugin.getMessageManager().get("only_players"));
                }
                break;
            case "stop":
                if (!sender.hasPermission("itemhunt.admin")) {
                    sender.sendMessage(plugin.getMessageManager().get("no_permission"));
                    return true;
                }
                plugin.stopHunt();
                break;
            case "info":
                if (plugin.getTargetItem() == null) {
                    sender.sendMessage(plugin.getMessageManager().get("info_no_target"));
                } else {
                    sender.sendMessage(plugin.getMessageManager().get("info_target")
                            .append(Component.translatable(plugin.getTargetItem().translationKey())
                                    .color(NamedTextColor.AQUA)));
                }
                break;
            case "join":
                if (sender instanceof Player player) {
                    plugin.joinGameWorld(player);
                } else {
                    sender.sendMessage(plugin.getMessageManager().get("only_players"));
                }
                break;
            case "surrender":
                if (sender instanceof Player player) {
                    plugin.startSurrenderVote(player);
                }
                break;
            case "invite":
                if (sender instanceof Player player && args.length > 1) {
                    Player target = org.bukkit.Bukkit.getPlayer(args[1]);
                    if (target != null)
                        plugin.getPartyManager().invite(player, target);
                    else
                        sender.sendMessage(plugin.getMessageManager().get("player_not_found"));
                }
                break;
            case "accept":
                if (sender instanceof Player player && args.length > 1) {
                    Player inviter = org.bukkit.Bukkit.getPlayer(args[1]);
                    if (inviter != null)
                        plugin.getPartyManager().accept(player, inviter);
                    else
                        sender.sendMessage(plugin.getMessageManager().get("player_not_found"));
                }
                break;
            case "leave":
                if (sender instanceof Player player) {
                    plugin.getPartyManager().leave(player);
                }
                break;
            case "vote_stop":
                if (sender instanceof Player player) {
                    if (args.length > 1) {
                        plugin.submitSurrenderVote(player, args[1].equalsIgnoreCase("yes"));
                    }
                }
                break;
            default:
                sendHelpMessage(sender);
                return true;
        }
        return true;
    }

    private void sendHelpMessage(CommandSender sender) {
        MessageManager msg = plugin.getMessageManager();
        sender.sendMessage(msg.get("help_header"));
        if (sender.hasPermission("itemhunt.admin")) {
            sender.sendMessage(msg.get("help_admin"));
            sender.sendMessage(msg.get("help_stop"));
        }
        sender.sendMessage(msg.get("help_info"));
        sender.sendMessage(msg.get("help_invite"));
        sender.sendMessage(msg.get("help_accept"));
        sender.sendMessage(msg.get("help_leave"));
        sender.sendMessage(msg.get("help_join"));
        sender.sendMessage(msg.get("help_surrender"));
        sender.sendMessage(msg.get("help_help"));
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias,
            @NotNull String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            List<String> commands = new ArrayList<>(
                    Arrays.asList("info", "join", "surrender", "help", "invite", "accept", "leave"));
            if (sender.hasPermission("itemhunt.admin")) {
                commands.add("admin");
                commands.add("stop");
            }
            for (String cmd : commands) {
                if (cmd.startsWith(args[0].toLowerCase())) {
                    completions.add(cmd);
                }
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("invite") || args[0].equalsIgnoreCase("accept"))) {
            for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    completions.add(p.getName());
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("vote_stop")) { // Hidden from help
            List<String> votes = Arrays.asList("yes", "no");
            for (String v : votes) {
                if (v.startsWith(args[1].toLowerCase())) {
                    completions.add(v);
                }
            }
        }
        return completions;
    }
}
