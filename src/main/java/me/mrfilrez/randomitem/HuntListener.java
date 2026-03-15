package me.mrfilrez.randomitem;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Player;
import org.bukkit.Material;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import java.util.List;

public class HuntListener implements Listener {
    private final RandomItemHunt plugin;
    private final Set<UUID> dyingPlayers = new HashSet<>();
    private final java.util.Map<String, Long> lastTeamSlotClick = new java.util.HashMap<>();

    public HuntListener(RandomItemHunt plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        if (dyingPlayers.contains(victim.getUniqueId())) {
            e.getDrops().clear();
            dyingPlayers.remove(victim.getUniqueId());
        }

        e.getDrops()
                .removeIf(item -> {
                    if (item == null || item.getType() != Material.COMPASS || !item.hasItemMeta())
                        return false;
                    ItemMeta meta = item.getItemMeta();
                    if (!meta.hasDisplayName())
                        return false;
                    String localizedName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                            .plainText()
                            .serialize(plugin.getMessageManager().get("lobby_compass_name"));
                    String itemName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                            .serialize(meta.displayName());
                    return itemName.equals(localizedName);
                });

        if (!plugin.isActive() || !plugin.isSharedMode())
            return;

        List<Player> team = plugin.getTeam(victim);
        if (team != null && team.size() > 1) {
            Player teammate = team.get(0).equals(victim) ? team.get(1) : team.get(0);
            if (!teammate.isDead()) {
                dyingPlayers.add(teammate.getUniqueId());
                teammate.setHealth(0);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.updateTeamPlayer(event.getPlayer());
        plugin.showBossBarToPlayer(event.getPlayer());
        if (!plugin.isActive() && !plugin.isFrozen()) {
            plugin.getLobbyMenu().giveCompass(event.getPlayer());
        } else {
            if (plugin.getTeam(event.getPlayer()) == null) {
                plugin.joinGameWorld(event.getPlayer());
            }
        }
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        plugin.getPartyManager().leave(event.getPlayer());
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            ItemStack item = event.getItem();
            if (item != null && item.getType() == Material.COMPASS && item.hasItemMeta()) {
                ItemMeta meta = item.getItemMeta();
                if (meta.hasDisplayName()) {
                    String localizedName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                            .plainText()
                            .serialize(plugin.getMessageManager().get("lobby_compass_name"));
                    String itemName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                            .serialize(meta.displayName());
                    if (itemName.equals(localizedName)) {
                        plugin.getLobbyMenu().openMenu(event.getPlayer());
                        event.setCancelled(true);
                    }
                }
            }
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (item.getType() == Material.COMPASS && item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            String localizedName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(plugin.getMessageManager().get("lobby_compass_name"));
            String itemName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(item.getItemMeta().displayName());
            if (itemName.equals(localizedName)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (plugin.isFrozen()) {
            org.bukkit.Location from = event.getFrom();
            org.bukkit.Location to = event.getTo();
            if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
                event.setTo(from.setDirection(to.getDirection()));
            }
        }
    }

    @EventHandler
    public void onRespawn(org.bukkit.event.player.PlayerRespawnEvent event) {
        // Если игрок возрождается на кровати или якоре, не мешаем ему
        if (event.isBedSpawn() || event.isAnchorSpawn()) {
            return;
        }

        if (!plugin.isActive() && !plugin.isFrozen()
                && event.getPlayer().getWorld().equals(org.bukkit.Bukkit.getWorlds().get(0))) {
            org.bukkit.Bukkit.getScheduler().runTaskLater(plugin,
                    () -> plugin.getLobbyMenu().giveCompass(event.getPlayer()), 5L);
        }

        String worldName = event.getPlayer().getWorld().getName();
        if (worldName.startsWith(plugin.getGameWorldName())) {
            String baseWorldName = worldName;
            if (worldName.endsWith("_nether")) {
                baseWorldName = worldName.replace("_nether", "");
            } else if (worldName.endsWith("_the_end")) {
                baseWorldName = worldName.replace("_the_end", "");
            }
            org.bukkit.World huntWorld = org.bukkit.Bukkit.getWorld(baseWorldName);
            if (huntWorld != null) {
                event.setRespawnLocation(huntWorld.getSpawnLocation());
            }
        }
    }

    @EventHandler
    public void onPortal(org.bukkit.event.entity.EntityPortalEvent event) {
        String name = event.getFrom().getWorld().getName();
        // Если это не игровой мир, ничего не делаем
        if (!name.startsWith(plugin.getGameWorldName()))
            return;

        org.bukkit.World target = null;
        if (name.endsWith("_nether")) {
            target = org.bukkit.Bukkit.getWorld(name.replace("_nether", ""));
        } else if (name.endsWith("_the_end")) {
            target = org.bukkit.Bukkit.getWorld(name.replace("_the_end", ""));
        } else {
            // Определяем тип портала по блоку
            if (event.getFrom().getBlock().getType() == org.bukkit.Material.NETHER_PORTAL) {
                target = org.bukkit.Bukkit.getWorld(name + "_nether");
            } else {
                target = org.bukkit.Bukkit.getWorld(name + "_the_end");
            }
        }

        if (target != null && event.getTo() != null) {
            org.bukkit.Location to = event.getTo();
            to.setWorld(target);
            event.setTo(to);
        }
    }

    @EventHandler
    public void onPlayerPortal(org.bukkit.event.player.PlayerPortalEvent event) {
        String name = event.getFrom().getWorld().getName();

        // Обработка порталов только для игровых миров
        if (!name.startsWith(plugin.getGameWorldName()))
            return;

        org.bukkit.World target = null;
        if (event.getCause() == org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.NETHER_PORTAL) {
            if (name.endsWith("_nether")) {
                target = org.bukkit.Bukkit.getWorld(name.replace("_nether", ""));
            } else {
                target = org.bukkit.Bukkit.getWorld(name + "_nether");
            }
        } else if (event.getCause() == org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.END_PORTAL) {
            if (name.endsWith("_the_end")) {
                target = org.bukkit.Bukkit.getWorld(name.replace("_the_end", ""));
            } else {
                target = org.bukkit.Bukkit.getWorld(name + "_the_end");
            }
        }

        if (target != null && event.getTo() != null) {
            // Устанавливаем целевой мир. Координаты Bukkit рассчитает сам (1:8 для ада)
            org.bukkit.Location to = event.getTo();
            to.setWorld(target);
            event.setTo(to);
        }
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player) {
            plugin.checkWinner(player, event.getItem().getItemStack().getType());
        }
    }

    @EventHandler
    public void onCraft(CraftItemEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            plugin.checkWinner(player, event.getRecipe().getResult().getType());
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (plugin.getLobbyMenu() != null && plugin.getLobbyMenu().isMenu(event.getInventory())) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player player) {
                if (event.getClickedInventory() != null && event.getClickedInventory().equals(event.getInventory())) {
                    plugin.getLobbyMenu().handleClick(player, event.getCurrentItem(), event.getSlot(), event);
                }
            }
            return;
        }

        if (event.getWhoClicked() instanceof Player player) {
            if (plugin.getAdminMenu() != null && plugin.getAdminMenu().isMenu(event.getInventory())) {
                event.setCancelled(true);
                if (event.getClickedInventory() != null && event.getClickedInventory().equals(event.getInventory())) {
                    plugin.getAdminMenu().handleClick(player, event.getCurrentItem(), event.getSlot(), event);
                }
                return;
            }

            if (plugin.isActive() && plugin.isSharedMode() && event.getClickedInventory() != null
                    && event.getClickedInventory().getType() == org.bukkit.event.inventory.InventoryType.PLAYER) {
                List<Player> team = plugin.getTeam(player);
                if (team != null && team.size() > 1) {
                    String key = team.get(0).getUniqueId().toString() + "_" + event.getSlot();
                    long now = System.currentTimeMillis();
                    if (now - lastTeamSlotClick.getOrDefault(key, 0L) < 250) {
                        event.setCancelled(true);
                        player.updateInventory(); // Refresh client's cursor
                        return;
                    }
                    lastTeamSlotClick.put(key, now);
                }
            }

            if (plugin.isActive() && "HOTBAR_ONLY".equals(plugin.getActiveModifier())) {
                if (event.getClickedInventory() != null &&
                        event.getClickedInventory().getType() == org.bukkit.event.inventory.InventoryType.PLAYER) {
                    int slot = event.getSlot();
                    if (slot > 8 && slot < 40) {
                        event.setCancelled(true);
                        player.sendMessage(plugin.getMessageManager().get("hotbar_only_msg"));
                        return;
                    }
                }
            }

            ItemStack item = event.getCurrentItem();
            if (item != null && item.getType() == Material.COMPASS && item.hasItemMeta()) {
                ItemMeta meta = item.getItemMeta();
                if (meta.hasDisplayName()) {
                    String localizedName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                            .plainText()
                            .serialize(plugin.getMessageManager().get("lobby_compass_name"));
                    String itemName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                            .serialize(meta.displayName());
                    if (itemName.equals(localizedName)) {
                        event.setCancelled(true);
                        return;
                    }
                }
            }
            plugin.checkWinner(player, item.getType());
        }
    }

    @EventHandler
    public void onBlockBreak(org.bukkit.event.block.BlockBreakEvent event) {
        if (plugin.isFrozen()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityDamageByEntity(org.bukkit.event.entity.EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player) {
            boolean isPvP = false;
            org.bukkit.entity.Entity damager = event.getDamager();
            if (damager instanceof Player)
                isPvP = true;
            else if (damager instanceof org.bukkit.entity.Projectile proj && proj.getShooter() instanceof Player)
                isPvP = true;

            if (isPvP && plugin.isActive() && System.currentTimeMillis() - plugin.getStartTime() < 60000) {
                event.setCancelled(true);
                damager.sendMessage(plugin.getMessageManager().get("pvp_disabled_first_minute"));
            }
        }
    }

    @EventHandler
    public void onChat(io.papermc.paper.event.player.AsyncChatEvent event) {
        if (!plugin.isActive() || !plugin.isSharedMode())
            return;

        Player player = event.getPlayer();
        List<Player> team = plugin.getTeam(player);
        if (team == null || team.size() <= 1)
            return;

        String msgText = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(event.message());

        if (msgText.startsWith("!")) {
            event.message(net.kyori.adventure.text.Component.text(msgText.substring(1).trim()));
        } else {
            event.viewers().clear();
            event.viewers().add(org.bukkit.Bukkit.getConsoleSender());
            for (Player p : team) {
                event.viewers().add(p);
            }
            event.renderer((source, sourceDisplayName, message, viewer) -> net.kyori.adventure.text.Component
                    .text("[КОМАНДА] ").color(net.kyori.adventure.text.format.NamedTextColor.GREEN)
                    .append(sourceDisplayName.color(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                    .append(net.kyori.adventure.text.Component.text(": ")
                            .color(net.kyori.adventure.text.format.NamedTextColor.GRAY))
                    .append(message.color(net.kyori.adventure.text.format.NamedTextColor.GRAY)));
        }
    }
}
