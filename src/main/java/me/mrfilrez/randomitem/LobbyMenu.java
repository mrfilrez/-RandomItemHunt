package me.mrfilrez.randomitem;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class LobbyMenu {
    private final RandomItemHunt plugin;

    public enum State {
        IDLE, READY_CHECK, MODE_VOTE, SHARED_VOTE, WORLD_VOTE, ROULETTE, ITEM_VOTE, MODIFIER_MODAL_VOTE,
        MODIFIER_ROULETTE, MODIFIER_VOTE, PVP_VOTE
    }

    private State state = State.IDLE;

    private Inventory menu;
    private final Map<UUID, Boolean> readyStatus = new HashMap<>();
    private final Map<UUID, String> votes = new HashMap<>();

    private String selectedMode = "SOLO";
    private String selectedWorldType = "SHARED";
    private String selectedSharedMode = "SEPARATE_INV";
    private String selectedPvp = "OFF";
    private boolean scheduling = false;

    public LobbyMenu(RandomItemHunt plugin) {
        this.plugin = plugin;
    }

    public void giveCompass(Player player) {
        ItemStack compass = new ItemStack(Material.COMPASS);
        ItemMeta meta = compass.getItemMeta();
        meta.displayName(plugin.getMessageManager().get("lobby_compass_name"));
        compass.setItemMeta(meta);
        player.getInventory().setItem(4, compass);
    }

    public void openMenu(Player player) {
        if (state == State.IDLE) {
            startReadyCheck();
        }
        player.openInventory(menu);
    }

    public void closeAll() {
        Bukkit.getOnlinePlayers().forEach(p -> {
            if (menu != null && p.getOpenInventory().getTopInventory().equals(menu)) {
                p.closeInventory();
            }
        });
        state = State.IDLE;
    }

    private void fillBackground(Inventory inv) {
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        meta.displayName(Component.empty());
        glass.setItemMeta(meta);
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, glass);
        }
    }

    private void startReadyCheck() {
        state = State.READY_CHECK;
        menu = Bukkit.createInventory(null, 27, plugin.getMessageManager().get("lobby_ready_check_title"));
        readyStatus.clear();
        for (Player p : Bukkit.getOnlinePlayers()) {
            readyStatus.put(p.getUniqueId(), false);
        }
        updateReadyMenu();
    }

    private void updateReadyMenu() {
        if (state != State.READY_CHECK)
            return;
        menu.clear();
        fillBackground(menu);

        MessageManager msg = plugin.getMessageManager();
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        boolean allReady = true;

        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(msg.get("lobby_ready_check_item").color(NamedTextColor.GOLD));

        List<Component> lore = new ArrayList<>();
        for (Player p : players) {
            boolean isReady = readyStatus.getOrDefault(p.getUniqueId(), false);
            if (!isReady)
                allReady = false;
            lore.add(Component.text("- " + p.getName()).color(isReady ? NamedTextColor.GREEN : NamedTextColor.RED));
        }

        meta.lore(lore);
        item.setItemMeta(meta);
        menu.setItem(13, item);

        if (allReady && !players.isEmpty() && !scheduling) {
            scheduling = true;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                scheduling = false;
                if (!plugin.isVotePlayersEnabled()) {
                    Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_vote_players_disabled")));
                    closeAll();
                    return;
                }
                startModeVote();
            }, 20L);
        }
    }

    private void startModeVote() {
        MessageManager msg = plugin.getMessageManager();
        if (!plugin.isVoteModeEnabled()) {
            selectedMode = plugin.getDefaultMode();
            Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_admin_selected_mode", "mode", selectedMode)));
            if (selectedMode.equals("DUO")) {
                startSharedVote();
            } else {
                startWorldVote();
            }
            return;
        }
        state = State.MODE_VOTE;
        menu = Bukkit.createInventory(null, 27, msg.get("lobby_mode_vote_title"));
        votes.clear();
        Bukkit.getOnlinePlayers().forEach(p -> p.openInventory(menu));
        updateVoteMenu(msg.getRaw("lobby_opt_solo"), Material.IRON_SWORD, msg.getRaw("lobby_opt_duo"),
                Material.DIAMOND_SWORD);
    }

    private void startSharedVote() {
        MessageManager msg = plugin.getMessageManager();
        if (!plugin.isVoteSharedEnabled()) {
            selectedSharedMode = plugin.isDefaultSharedInv() ? "SHARED_INV" : "SEPARATE_INV";
            String type = selectedSharedMode.equals("SHARED_INV") ? msg.getRaw("lobby_opt_shared")
                    : msg.getRaw("lobby_opt_separate");
            Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_admin_selected_shared", "type", type)));
            startWorldVote();
            return;
        }
        state = State.SHARED_VOTE;
        menu = Bukkit.createInventory(null, 27, msg.get("lobby_shared_vote_title"));
        votes.clear();
        Bukkit.getOnlinePlayers().forEach(p -> p.openInventory(menu));
        updateVoteMenu(msg.getRaw("lobby_opt_shared"), Material.CHEST, msg.getRaw("lobby_opt_separate"),
                Material.ENDER_CHEST);
    }

    private void startWorldVote() {
        MessageManager msg = plugin.getMessageManager();
        // Calculate teams
        int numPlayers = Bukkit.getOnlinePlayers().size();
        int teams = selectedMode.equals("SOLO") ? numPlayers : (int) Math.ceil(numPlayers / 2.0);

        if (!plugin.isVoteWorldEnabled()) {
            selectedWorldType = plugin.getDefaultWorldType();
            String type = selectedWorldType.equals("SHARED") ? msg.getRaw("lobby_opt_shared_world")
                    : msg.getRaw("lobby_opt_separate_worlds");
            Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_admin_selected_world", "type", type)));
            startRoulettePhase();
        } else if (teams > 2 || teams <= 1) {
            // Force shared
            selectedWorldType = "SHARED";
            startRoulettePhase();
        } else {
            state = State.WORLD_VOTE;
            menu = Bukkit.createInventory(null, 27, msg.get("lobby_world_vote_title"));
            votes.clear();
            Bukkit.getOnlinePlayers().forEach(p -> p.openInventory(menu));
            updateVoteMenu(msg.getRaw("lobby_opt_shared_world"), Material.GRASS_BLOCK,
                    msg.getRaw("lobby_opt_separate_worlds"), Material.END_PORTAL_FRAME);
        }
    }

    private void startPvpVote() {
        MessageManager msg = plugin.getMessageManager();
        state = State.PVP_VOTE;
        menu = Bukkit.createInventory(null, 27, msg.get("lobby_pvp_vote_title"));
        votes.clear();
        Bukkit.getOnlinePlayers().forEach(p -> p.openInventory(menu));
        updateVoteMenu(msg.getRaw("lobby_opt_enable"), Material.IRON_CHESTPLATE, msg.getRaw("lobby_opt_disable"),
                Material.BARRIER);
    }

    private void updateVoteMenu(String opt1Name, Material opt1Mat, String opt2Name, Material opt2Mat) {
        menu.clear();
        fillBackground(menu);

        MessageManager msg = plugin.getMessageManager();
        List<Player> opt1Voters = new ArrayList<>();
        List<Player> opt2Voters = new ArrayList<>();

        for (Player p : Bukkit.getOnlinePlayers()) {
            String v = votes.get(p.getUniqueId());
            if ("OPT1".equals(v))
                opt1Voters.add(p);
            else if ("OPT2".equals(v))
                opt2Voters.add(p);
        }

        ItemStack opt1 = new ItemStack(opt1Mat, Math.max(1, opt1Voters.size()));
        ItemMeta m1 = opt1.getItemMeta();
        m1.displayName(Component.text(opt1Name).color(NamedTextColor.GREEN));
        List<Component> lore1 = new ArrayList<>();
        lore1.add(msg.get("lobby_vote_count", "count", String.valueOf(opt1Voters.size())));
        for (Player p : opt1Voters) {
            lore1.add(Component.text("- " + p.getName()).color(NamedTextColor.GRAY));
        }
        m1.lore(lore1);
        opt1.setItemMeta(m1);

        ItemStack opt2 = new ItemStack(opt2Mat, Math.max(1, opt2Voters.size()));
        ItemMeta m2 = opt2.getItemMeta();
        m2.displayName(Component.text(opt2Name).color(NamedTextColor.AQUA));
        List<Component> lore2 = new ArrayList<>();
        lore2.add(msg.get("lobby_vote_count", "count", String.valueOf(opt2Voters.size())));
        for (Player p : opt2Voters) {
            lore2.add(Component.text("- " + p.getName()).color(NamedTextColor.GRAY));
        }
        m2.lore(lore2);
        opt2.setItemMeta(m2);

        menu.setItem(11, opt1);
        menu.setItem(15, opt2);

        int totalExpected = Bukkit.getOnlinePlayers().size();
        if (votes.size() == totalExpected && totalExpected > 0 && !scheduling) {
            scheduling = true;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                scheduling = false;
                resolveVote();
            }, 20L);
        }
    }

    private void resolveVote() {
        MessageManager msg = plugin.getMessageManager();
        long v1 = votes.values().stream().filter(v -> v.equals("OPT1")).count();
        long v2 = votes.values().stream().filter(v -> v.equals("OPT2")).count();

        if (state == State.MODE_VOTE) {
            if (v1 == v2) {
                Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_vote_tie_ready")));
                startReadyCheck();
                Bukkit.getOnlinePlayers().forEach(p -> p.openInventory(menu));
            } else {
                selectedMode = v1 > v2 ? "SOLO" : "DUO";
                Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_selected_mode", "mode", selectedMode)));
                if (selectedMode.equals("DUO")) {
                    startSharedVote();
                } else {
                    startWorldVote();
                }
            }
        } else if (state == State.SHARED_VOTE) {
            selectedSharedMode = v1 > v2 ? "SHARED_INV" : "SEPARATE_INV";
            String type = selectedSharedMode.equals("SHARED_INV") ? msg.getRaw("lobby_opt_shared")
                    : msg.getRaw("lobby_opt_separate");
            Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_selected_shared", "type", type)));
            startWorldVote();
        } else if (state == State.WORLD_VOTE) {
            // Tie = Shared (OPT1)
            selectedWorldType = v2 > v1 ? "SEPARATE" : "SHARED";
            String type = selectedWorldType.equals("SHARED") ? msg.getRaw("lobby_opt_shared_world")
                    : msg.getRaw("lobby_opt_separate_worlds");
            Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_selected_world", "type", type)));
            startRoulettePhase();
        } else if (state == State.ITEM_VOTE) {
            boolean reroll = false;
            if (v1 == v2) {
                reroll = plugin.isRerollTiebreakerFavorReroll();
            } else {
                reroll = v2 > v1;
            }

            if (reroll) {
                Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_item_reroll_decided")));
                startRoulettePhase();
            } else {
                Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_item_accepted")));
                startModifierModalVote();
            }
        } else if (state == State.MODIFIER_MODAL_VOTE) {
            if (v1 >= v2) {
                startModifierRoulettePhase();
            } else {
                Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_modifier_none")));
                plugin.setActiveModifier(null);
                proceedToPvpOrStart(null);
            }
        } else if (state == State.MODIFIER_VOTE) {
            boolean reroll = false;
            if (v1 == v2) {
                reroll = plugin.isRerollTiebreakerFavorReroll();
            } else {
                reroll = v2 > v1;
            }

            if (reroll && plugin.isRerollModifierEnabled()) {
                Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_modifier_reroll_decided")));
                startModifierRoulettePhase();
            } else {
                Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_modifier_accepted")));
                plugin.setActiveModifier(plugin.getActiveModifier());
                proceedToPvpOrStart(plugin.getActiveModifier());
            }
        } else if (state == State.PVP_VOTE) {
            selectedPvp = v1 > v2 ? "ON" : "OFF";
            String pvpStatus = selectedPvp.equals("ON") ? msg.getRaw("lobby_opt_enable")
                    : msg.getRaw("lobby_opt_disable");
            Bukkit.broadcast(msg.get("prefix")
                    .append(Component.text("PVP: ").color(NamedTextColor.YELLOW).append(Component.text(pvpStatus))));
            closeAll();
            plugin.setActiveModifier(plugin.getActiveModifier()); // Ensure it's set
            plugin.startGameFromLobby(selectedMode, selectedWorldType, selectedSharedMode.equals("SHARED_INV"),
                    selectedPvp.equals("ON"), plugin.getActiveModifier());
        }
    }

    private void proceedToPvpOrStart(String modifier) {
        if (!plugin.isVotePvpEnabled()) {
            selectedPvp = plugin.isDefaultPvpEnabled() ? "ON" : "OFF";
            closeAll();
            plugin.startGameFromLobby(selectedMode, selectedWorldType, selectedSharedMode.equals("SHARED_INV"),
                    selectedPvp.equals("ON"), modifier);
        } else if (selectedWorldType.equals("SEPARATE")) {
            selectedPvp = "OFF";
            closeAll();
            plugin.startGameFromLobby(selectedMode, selectedWorldType, selectedSharedMode.equals("SHARED_INV"),
                    false, modifier);
        } else if (selectedMode.equals("SOLO") && Bukkit.getOnlinePlayers().size() <= 1) {
            selectedPvp = "OFF";
            closeAll();
            plugin.startGameFromLobby(selectedMode, selectedWorldType, false, false, modifier);
        } else {
            startPvpVote();
        }
    }

    private void startModifierModalVote() {
        MessageManager msg = plugin.getMessageManager();
        if (!plugin.isVoteModifierEnabled()) {
            proceedToPvpOrStart(null);
            return;
        }
        state = State.MODIFIER_MODAL_VOTE;
        menu = Bukkit.createInventory(null, 27, msg.get("lobby_modifier_modal_title"));
        votes.clear();
        Bukkit.getOnlinePlayers().forEach(p -> p.openInventory(menu));
        updateVoteMenu(msg.getRaw("lobby_opt_yes"), Material.ENDER_EYE, msg.getRaw("lobby_opt_no"), Material.BARRIER);
    }

    private void startModifierRoulettePhase() {
        MessageManager msg = plugin.getMessageManager();
        state = State.MODIFIER_ROULETTE;
        menu = Bukkit.createInventory(null, 27, msg.get("lobby_modifier_roulette_title"));
        Bukkit.getOnlinePlayers().forEach(p -> p.openInventory(menu));

        new org.bukkit.scheduler.BukkitRunnable() {
            int ticks = 0;
            String lastMod = null;

            @Override
            public void run() {
                if (state != State.MODIFIER_ROULETTE) {
                    this.cancel();
                    return;
                }
                if (ticks < 40) {
                    if (ticks < 20 || ticks % 4 == 0) {
                        ModifierManager.Modifier m = ModifierManager.getRandom(plugin.isAllowServerModifiers(),
                                plugin.isAllowUserModifiers());
                        if (m != null) {
                            lastMod = m.getId();
                            ItemStack icon = new ItemStack(m.getIcon());
                            ItemMeta im = icon.getItemMeta();
                            im.displayName(m.getDisplayName(msg));
                            icon.setItemMeta(im);

                            fillBackground(menu);
                            menu.setItem(13, icon);
                            Bukkit.getOnlinePlayers()
                                    .forEach(p -> p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1, 1.2f));
                        }
                    }
                } else {
                    this.cancel();
                    plugin.setActiveModifier(lastMod);
                    if (plugin.isRerollModifierEnabled()) {
                        startModifierVote(lastMod);
                    } else {
                        Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_modifier_accepted_auto")));
                        proceedToPvpOrStart(lastMod);
                    }
                }
                ticks++;
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    private void startModifierVote(String modifier) {
        state = State.MODIFIER_VOTE;
        votes.clear();
        updateModifierVoteMenu(modifier);
    }

    private void updateModifierVoteMenu(String modifier) {
        if (state != State.MODIFIER_VOTE)
            return;
        menu.clear();
        fillBackground(menu);

        MessageManager msg = plugin.getMessageManager();
        ItemStack modIcon;
        ModifierManager.Modifier m = ModifierManager.getById(modifier);
        if (m != null) {
            modIcon = new ItemStack(m.getIcon());
            ItemMeta im = modIcon.getItemMeta();
            im.displayName(msg.get("lobby_modifier_display", "name", "").append(m.getDisplayName(msg)));
            modIcon.setItemMeta(im);
        } else {
            modIcon = new ItemStack(Material.BARRIER);
        }
        menu.setItem(13, modIcon);

        List<Player> opt1Voters = new ArrayList<>();
        List<Player> opt2Voters = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            String v = votes.get(p.getUniqueId());
            if ("OPT1".equals(v))
                opt1Voters.add(p);
            else if ("OPT2".equals(v))
                opt2Voters.add(p);
        }

        ItemStack accept = new ItemStack(Material.LIME_STAINED_GLASS_PANE, Math.max(1, opt1Voters.size()));
        ItemMeta am = accept.getItemMeta();
        am.displayName(msg.get("lobby_opt_keep").color(NamedTextColor.GREEN));
        List<Component> lore1 = new ArrayList<>();
        lore1.add(msg.get("lobby_vote_count", "count", String.valueOf(opt1Voters.size())));
        for (Player p : opt1Voters) {
            lore1.add(Component.text("- " + p.getName()).color(NamedTextColor.GRAY));
        }
        am.lore(lore1);
        accept.setItemMeta(am);

        ItemStack reroll = new ItemStack(Material.RED_STAINED_GLASS_PANE, Math.max(1, opt2Voters.size()));
        ItemMeta rm = reroll.getItemMeta();
        rm.displayName(msg.get("lobby_opt_reroll").color(NamedTextColor.RED));
        List<Component> lore2 = new ArrayList<>();
        lore2.add(msg.get("lobby_vote_count", "count", String.valueOf(opt2Voters.size())));
        for (Player p : opt2Voters) {
            lore2.add(Component.text("- " + p.getName()).color(NamedTextColor.GRAY));
        }
        if (!plugin.isRerollModifierEnabled()) {
            lore2.add(msg.get("lobby_opt_reroll_disabled"));
        }
        rm.lore(lore2);
        reroll.setItemMeta(rm);

        menu.setItem(11, accept);
        menu.setItem(15, reroll);

        if (votes.size() == Bukkit.getOnlinePlayers().size() && votes.size() > 0 && !scheduling) {
            scheduling = true;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                scheduling = false;
                resolveVote();
            }, 20L);
        }
    }

    private void startRoulettePhase() {
        MessageManager msg = plugin.getMessageManager();
        state = State.ROULETTE;
        menu = Bukkit.createInventory(null, 27, msg.get("lobby_item_roulette_title"));
        Bukkit.getOnlinePlayers().forEach(p -> p.openInventory(menu));

        final int markerSlot = 13;
        final long spinDuration = 60;

        new org.bukkit.scheduler.BukkitRunnable() {
            int ticks = 0;
            Material lastTarget = null;

            @Override
            public void run() {
                if (state != State.ROULETTE) {
                    this.cancel();
                    return;
                }
                if (ticks < spinDuration) {
                    if (ticks < 30 || ticks % 4 == 0) {
                        lastTarget = ItemManager.getRandomItem();

                        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
                        ItemMeta meta = glass.getItemMeta();
                        meta.displayName(Component.empty());
                        glass.setItemMeta(meta);

                        for (int i = 0; i < 27; i++) {
                            menu.setItem(i, glass);
                        }
                        menu.setItem(markerSlot, new ItemStack(lastTarget));
                        Bukkit.getOnlinePlayers()
                                .forEach(p -> p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1, 1.5f));
                    }
                } else {
                    this.cancel();
                    plugin.setTarget(lastTarget);
                    if (plugin.isRerollItemEnabled()) {
                        startItemVote();
                    } else {
                        Bukkit.broadcast(msg.get("prefix").append(msg.get("lobby_item_accepted_auto")));
                        startModifierModalVote();
                    }
                }
                ticks++;
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    private void startItemVote() {
        state = State.ITEM_VOTE;
        votes.clear();
        updateItemVoteMenu();
    }

    private void updateItemVoteMenu() {
        if (state != State.ITEM_VOTE)
            return;
        menu.clear();
        fillBackground(menu);
        menu.setItem(13, new ItemStack(plugin.getTargetItem()));

        MessageManager msg = plugin.getMessageManager();
        List<Player> opt1Voters = new ArrayList<>();
        List<Player> opt2Voters = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            String v = votes.get(p.getUniqueId());
            if ("OPT1".equals(v))
                opt1Voters.add(p);
            else if ("OPT2".equals(v))
                opt2Voters.add(p);
        }

        ItemStack accept = new ItemStack(Material.LIME_STAINED_GLASS_PANE, Math.max(1, opt1Voters.size()));
        ItemMeta am = accept.getItemMeta();
        am.displayName(msg.get("lobby_opt_keep").color(NamedTextColor.GREEN));
        List<Component> lore1 = new ArrayList<>();
        lore1.add(msg.get("lobby_vote_count", "count", String.valueOf(opt1Voters.size())));
        for (Player p : opt1Voters) {
            lore1.add(Component.text("- " + p.getName()).color(NamedTextColor.GRAY));
        }
        am.lore(lore1);
        accept.setItemMeta(am);

        ItemStack reroll = new ItemStack(Material.RED_STAINED_GLASS_PANE, Math.max(1, opt2Voters.size()));
        ItemMeta rm = reroll.getItemMeta();
        rm.displayName(msg.get("lobby_opt_reroll").color(NamedTextColor.RED));
        List<Component> lore2 = new ArrayList<>();
        lore2.add(msg.get("lobby_vote_count", "count", String.valueOf(opt2Voters.size())));
        for (Player p : opt2Voters) {
            lore2.add(Component.text("- " + p.getName()).color(NamedTextColor.GRAY));
        }
        rm.lore(lore2);
        reroll.setItemMeta(rm);

        menu.setItem(11, accept);
        menu.setItem(15, reroll);

        int totalExpected = Bukkit.getOnlinePlayers().size();
        if (votes.size() == totalExpected && totalExpected > 0 && !scheduling) {
            scheduling = true;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                scheduling = false;
                resolveVote();
            }, 20L);
        }
    }

    public void handleClick(Player player, ItemStack clickedItem, int slot,
            org.bukkit.event.inventory.InventoryClickEvent event) {
        MessageManager msg = plugin.getMessageManager();
        if (state == State.READY_CHECK) {
            if (slot == 13) {
                readyStatus.put(player.getUniqueId(), !readyStatus.getOrDefault(player.getUniqueId(), false));
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1, 1);
                updateReadyMenu();
            }
        } else if (state == State.MODE_VOTE || state == State.WORLD_VOTE || state == State.SHARED_VOTE
                || state == State.PVP_VOTE || state == State.MODIFIER_MODAL_VOTE) {
            if (slot == 11) {
                votes.put(player.getUniqueId(), "OPT1");
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1, 1);
            } else if (slot == 15) {
                votes.put(player.getUniqueId(), "OPT2");
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1, 1);
            }
            if (state == State.MODE_VOTE)
                updateVoteMenu(msg.getRaw("lobby_opt_solo"), Material.IRON_SWORD, msg.getRaw("lobby_opt_duo"),
                        Material.DIAMOND_SWORD);
            else if (state == State.SHARED_VOTE)
                updateVoteMenu(msg.getRaw("lobby_opt_shared"), Material.CHEST, msg.getRaw("lobby_opt_separate"),
                        Material.ENDER_CHEST);
            else if (state == State.PVP_VOTE)
                updateVoteMenu(msg.getRaw("lobby_opt_enable"), Material.IRON_CHESTPLATE,
                        msg.getRaw("lobby_opt_disable"), Material.BARRIER);
            else if (state == State.MODIFIER_MODAL_VOTE)
                updateVoteMenu(msg.getRaw("lobby_opt_yes"), Material.ENDER_EYE, msg.getRaw("lobby_opt_no"),
                        Material.BARRIER);
            else
                updateVoteMenu(msg.getRaw("lobby_opt_shared_world"), Material.GRASS_BLOCK,
                        msg.getRaw("lobby_opt_separate_worlds"), Material.END_PORTAL_FRAME);
        } else if (state == State.ITEM_VOTE || state == State.MODIFIER_VOTE) {
            if (slot == 11) {
                votes.put(player.getUniqueId(), "OPT1");
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1, 1);
            } else if (slot == 15) {
                if (state == State.ITEM_VOTE && !plugin.isRerollItemEnabled()) {
                    player.sendMessage(msg.get("prefix").append(msg.get("lobby_reroll_item_disabled")));
                    return;
                }
                if (state == State.MODIFIER_VOTE && !plugin.isRerollModifierEnabled()) {
                    player.sendMessage(msg.get("prefix").append(msg.get("lobby_reroll_modifier_disabled")));
                    return;
                }
                votes.put(player.getUniqueId(), "OPT2");
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1, 1);
            }
            if (state == State.ITEM_VOTE)
                updateItemVoteMenu();
            else
                updateModifierVoteMenu(plugin.getActiveModifier());
        }
    }

    public boolean isMenu(Inventory inv) {
        return menu != null && menu.equals(inv);
    }
}
