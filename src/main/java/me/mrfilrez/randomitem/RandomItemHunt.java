package me.mrfilrez.randomitem;

import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public class RandomItemHunt extends JavaPlugin {
    private static final String GAME_WORLD_NAME = "hunt_world";
    private Material targetItem;
    private long startTime;
    private boolean active = false;
    private String activeModifier = null;
    private boolean modifierActive = false;

    // GameRules (Admin controllable)
    private boolean voteWorldEnabled = true;
    private boolean voteModeEnabled = true;
    private boolean voteSharedEnabled = true;
    private boolean voteModifierEnabled = true;
    private boolean allowServerModifiers = true;
    private boolean allowUserModifiers = true;
    private boolean rerollItemEnabled = true;
    private boolean rerollModifierEnabled = true;
    private boolean votePvpEnabled = true;
    private boolean votePlayersEnabled = true;

    // Defaults for disabled votes
    private String defaultWorldType = "SHARED";
    private String defaultMode = "SOLO";
    private boolean defaultSharedInv = false;
    private boolean defaultPvpEnabled = false;

    private BossBar bossBar;
    private BukkitTask updateTask;
    private org.bukkit.inventory.Inventory rouletteInv;
    private boolean frozen = false;
    private long currentSeed;
    private Component winnerMessage;

    private LobbyMenu lobbyMenu;
    private AdminMenu adminMenu;
    private PartyManager partyManager;
    private final Set<String> activeWorlds = new HashSet<>();
    private final List<List<Player>> teams = new ArrayList<>();

    private boolean sharedMode = false;
    private BukkitTask sharedSyncTask;
    private BukkitTask modifierTask;
    private MessageManager messageManager;

    private boolean rerollTiebreakerFavorReroll = true;
    private String language = "RU";

    private boolean surrenderActive = false;
    private final Map<UUID, Boolean> surrenderVotes = new HashMap<>();
    private BukkitTask surrenderTask;
    private boolean voteActive = false;
    private final Set<UUID> votedPlayers = new HashSet<>();
    private int stopVotes = 0;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadConfigValues();
        this.messageManager = new MessageManager(this);

        this.lobbyMenu = new LobbyMenu(this);
        this.adminMenu = new AdminMenu(this);
        this.partyManager = new PartyManager(this);
        HuntCommand cmd = new HuntCommand(this);
        getCommand("itemhunt").setExecutor(cmd);
        getCommand("itemhunt").setTabCompleter(cmd);
        getServer().getPluginManager().registerEvents(new HuntListener(this), this);
        getLogger().info("RandomItemHunt enabled!");
    }

    public void loadConfigValues() {
        this.voteModeEnabled = getConfig().getBoolean("voting.mode", true);
        this.voteSharedEnabled = getConfig().getBoolean("voting.shared_inventory", true);
        this.voteWorldEnabled = getConfig().getBoolean("voting.world_type", true);
        this.rerollItemEnabled = getConfig().getBoolean("voting.reroll_item", true);
        this.rerollModifierEnabled = getConfig().getBoolean("voting.reroll_modifier", true);
        this.votePvpEnabled = getConfig().getBoolean("voting.pvp", true);
        this.votePlayersEnabled = getConfig().getBoolean("voting.players_start", true);
        this.voteModifierEnabled = getConfig().getBoolean("voting.modifier_modal", true);
        this.allowServerModifiers = getConfig().getBoolean("voting.allow_server_modifiers", true);
        this.allowUserModifiers = getConfig().getBoolean("voting.allow_user_modifiers", true);
        this.rerollTiebreakerFavorReroll = getConfig().getBoolean("voting.tiebreaker_favor_reroll", true);

        this.defaultMode = getConfig().getString("defaults.mode", "SOLO");
        this.defaultSharedInv = getConfig().getBoolean("defaults.shared_inventory", false);
        this.defaultWorldType = getConfig().getString("defaults.world_type", "SHARED");
        this.defaultPvpEnabled = getConfig().getBoolean("defaults.pvp", false);
        this.language = getConfig().getString("language", "RU");
    }

    public void saveConfigValues() {
        getConfig().set("language", language);
        getConfig().set("voting.mode", voteModeEnabled);
        getConfig().set("voting.shared_inventory", voteSharedEnabled);
        getConfig().set("voting.world_type", voteWorldEnabled);
        getConfig().set("voting.reroll_item", rerollItemEnabled);
        getConfig().set("voting.reroll_modifier", rerollModifierEnabled);
        getConfig().set("voting.pvp", votePvpEnabled);
        getConfig().set("voting.players_start", votePlayersEnabled);
        getConfig().set("voting.modifier_modal", voteModifierEnabled);
        getConfig().set("voting.allow_server_modifiers", allowServerModifiers);
        getConfig().set("voting.allow_user_modifiers", allowUserModifiers);
        getConfig().set("voting.tiebreaker_favor_reroll", rerollTiebreakerFavorReroll);

        getConfig().set("defaults.mode", defaultMode);
        getConfig().set("defaults.shared_inventory", defaultSharedInv);
        getConfig().set("defaults.world_type", defaultWorldType);
        getConfig().set("defaults.pvp", defaultPvpEnabled);

        saveConfig();
    }

    @Override
    public void onDisable() {
        stopHunt();
    }

    public void pickRandomTarget() {
        setTarget(ItemManager.getRandomItem());
    }

    public void setTarget(Material material) {
        this.targetItem = material;
        Component prefix = messageManager.get("prefix");
        Component msg = messageManager.get("target_selected", "target", material.name()); // Translatable is hard here,
                                                                                          // using name
        Bukkit.broadcast(prefix.append(msg));

        updateBossBar();
    }

    public LobbyMenu getLobbyMenu() {
        return lobbyMenu;
    }

    public AdminMenu getAdminMenu() {
        return adminMenu;
    }

    public PartyManager getPartyManager() {
        return partyManager;
    }

    public boolean isSharedMode() {
        return sharedMode;
    }

    public long getStartTime() {
        return startTime;
    }

    public List<List<Player>> getTeams() {
        return teams;
    }

    public List<Player> getTeam(Player player) {
        UUID uuid = player.getUniqueId();
        for (List<Player> team : teams) {
            for (Player p : team) {
                if (p.getUniqueId().equals(uuid))
                    return team;
            }
        }
        return null;
    }

    public void updateTeamPlayer(Player newPlayer) {
        UUID uuid = newPlayer.getUniqueId();
        for (List<Player> team : teams) {
            for (int i = 0; i < team.size(); i++) {
                if (team.get(i).getUniqueId().equals(uuid)) {
                    team.set(i, newPlayer);
                }
            }
        }
    }

    public void startGameFromLobby(String mode, String worldType, boolean sharedMode, boolean pvpEnabled,
            String modifier) {
        this.sharedMode = sharedMode;
        this.activeModifier = modifier;
        this.modifierActive = (modifier != null);
        if (active)
            return;
        if (targetItem == null)
            return;

        Bukkit.broadcast(messageManager.get("prefix").append(messageManager.get("preparing_worlds")));

        // Group Teams
        teams.clear();
        List<Player> allPlayers = new ArrayList<>(Bukkit.getOnlinePlayers());
        java.util.Set<UUID> assigned = new java.util.HashSet<>();

        if (mode.equals("DUO")) {
            // Priority: Parties
            for (Map.Entry<UUID, UUID> entry : partyManager.getParties().entrySet()) {
                UUID p1Id = entry.getKey();
                UUID p2Id = entry.getValue();

                // Since symmetric, check only once
                if (assigned.contains(p1Id) || assigned.contains(p2Id))
                    continue;

                Player p1 = Bukkit.getPlayer(p1Id);
                Player p2 = Bukkit.getPlayer(p2Id);

                if (p1 != null && p2 != null && p1.isOnline() && p2.isOnline()) {
                    List<Player> team = new ArrayList<>();
                    team.add(p1);
                    team.add(p2);
                    teams.add(team);
                    assigned.add(p1Id);
                    assigned.add(p2Id);
                }
            }

            // Collect remaining
            List<Player> remaining = new ArrayList<>();
            for (Player p : allPlayers) {
                if (!assigned.contains(p.getUniqueId())) {
                    remaining.add(p);
                }
            }
            Collections.shuffle(remaining);

            for (int i = 0; i < remaining.size(); i += 2) {
                List<Player> team = new ArrayList<>();
                team.add(remaining.get(i));
                if (i + 1 < remaining.size()) {
                    team.add(remaining.get(i + 1));
                }
                teams.add(team);
            }
        } else {
            for (Player p : allPlayers) {
                List<Player> team = new ArrayList<>();
                team.add(p);
                teams.add(team);
            }
        }

        // Clean up old worlds just in case
        for (String w : activeWorlds) {
            unloadGameWorld(w);
            unloadGameWorld(w + "_nether");
            unloadGameWorld(w + "_the_end");
        }
        activeWorlds.clear();

        this.currentSeed = new java.util.Random().nextLong();

        if (worldType.equals("SHARED")) {
            createWorldSet(GAME_WORLD_NAME, currentSeed, pvpEnabled);
            activeWorlds.add(GAME_WORLD_NAME);

            World overworld = Bukkit.getWorld(GAME_WORLD_NAME);
            for (Player p : allPlayers) {
                preparePlayer(p, overworld);
            }
        } else {
            for (int i = 0; i < teams.size(); i++) {
                String wName = GAME_WORLD_NAME + "_" + i;
                createWorldSet(wName, currentSeed, pvpEnabled);
                activeWorlds.add(wName);

                World overworld = Bukkit.getWorld(wName);
                for (Player p : teams.get(i)) {
                    preparePlayer(p, overworld);
                }
            }
        }

        finishStartHunt();
    }

    private void preparePlayer(Player p, World w) {
        java.util.Random rand = new java.util.Random();
        double angle = rand.nextDouble() * 2 * Math.PI;
        double radius = 4.0 + rand.nextDouble() * 3.0; // 4 to 7 blocks

        int xOffset = (int) (Math.cos(angle) * radius);
        int zOffset = (int) (Math.sin(angle) * radius);

        org.bukkit.Location spawnLoc = w.getSpawnLocation();
        int targetX = spawnLoc.getBlockX() + xOffset;
        int targetZ = spawnLoc.getBlockZ() + zOffset;
        int targetY = w.getHighestBlockYAt(targetX, targetZ) + 1;

        p.teleport(new org.bukkit.Location(w, targetX + 0.5, targetY, targetZ + 0.5));
        p.setGameMode(GameMode.SURVIVAL);
        p.getInventory().clear();
        p.setExp(0);
        p.setLevel(0);
        p.setHealth(20);
        p.setFoodLevel(20);
    }

    private void createWorldSet(String name, long seed, boolean pvp) {
        World w1 = new WorldCreator(name)
                .seed(seed)
                .environment(World.Environment.NORMAL)
                .createWorld();
        if (w1 != null) {
            w1.setPVP(pvp);
            w1.setDifficulty(org.bukkit.Difficulty.HARD);
        }

        World w2 = new WorldCreator(name + "_nether")
                .seed(seed)
                .environment(World.Environment.NETHER)
                .createWorld();
        if (w2 != null) {
            w2.setPVP(pvp);
            w2.setDifficulty(org.bukkit.Difficulty.HARD);
        }

        World w3 = new WorldCreator(name + "_the_end")
                .seed(seed)
                .environment(World.Environment.THE_END)
                .createWorld();
        if (w3 != null) {
            w3.setPVP(pvp);
            w3.setDifficulty(org.bukkit.Difficulty.HARD);
        }
    }

    private void finishStartHunt() {

        // Prepare BossBar
        if (bossBar == null) {
            bossBar = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showBossBar(bossBar);
        }

        for (List<Player> team : teams) {
            if (team.size() > 1) {
                for (Player p : team) {
                    Component msg = messageManager.get("your_partner");
                    for (Player other : team) {
                        if (other != p) {
                            msg = msg.append(other.displayName().color(NamedTextColor.GREEN))
                                    .append(Component.text(" "));
                        }
                    }
                    p.sendMessage(msg);
                }
            }
        }

        frozen = true;
        ModifierManager.Modifier m = (activeModifier != null) ? ModifierManager.getById(activeModifier) : null;
        boolean isUserMod = m != null && m.getType() == ModifierManager.Type.USER;
        int freezeSeconds = isUserMod ? 25 : 15;

        Bukkit.broadcast(messageManager.get("prefix")
                .append(messageManager.get("world_created_freeze", "time", String.valueOf(freezeSeconds))));

        if (isUserMod && m.getGuide(messageManager) != null) {
            Bukkit.broadcast(messageManager.get("instruction_header"));
            Bukkit.broadcast(Component.text(m.getGuide(messageManager)).color(NamedTextColor.YELLOW));
            Bukkit.broadcast(messageManager.get("instruction_footer"));
        }

        new org.bukkit.scheduler.BukkitRunnable() {
            int ticksLeft = freezeSeconds * 20;

            @Override
            public void run() {
                if (!frozen) {
                    this.cancel();
                    return;
                }

                if (ticksLeft > 0 && ticksLeft <= 100 && ticksLeft % 20 == 0) {
                    int secondsLeft = ticksLeft / 20;
                    Bukkit.broadcast(messageManager.get("prefix")
                            .append(messageManager.get("unfreeze_countdown", "time", String.valueOf(secondsLeft))));
                    Bukkit.getOnlinePlayers()
                            .forEach(p -> p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1, 1));
                }

                if (ticksLeft <= 0) {
                    this.cancel();
                    frozen = false;
                    startTime = System.currentTimeMillis();
                    active = true;

                    if (updateTask != null)
                        updateTask.cancel();
                    updateTask = Bukkit.getScheduler().runTaskTimer(RandomItemHunt.this, () -> updateBossBar(), 20L,
                            20L);

                    if (sharedSyncTask != null)
                        sharedSyncTask.cancel();
                    sharedSyncTask = new SharedSyncTask(RandomItemHunt.this).runTaskTimer(RandomItemHunt.this, 1L, 1L);

                    if (modifierTask != null)
                        modifierTask.cancel();
                    int[] swapTicks = { 0 };
                    modifierTask = Bukkit.getScheduler().runTaskTimer(RandomItemHunt.this, () -> {
                        if (active && activeModifier != null) {
                            if (activeModifier.equals("DARKNESS")) {
                                for (Player p : Bukkit.getOnlinePlayers()) {
                                    if (p.getGameMode() == GameMode.SURVIVAL) {
                                        p.addPotionEffect(new org.bukkit.potion.PotionEffect(
                                                org.bukkit.potion.PotionEffectType.DARKNESS, 100, 0, false, false));
                                    }
                                }
                            } else if (activeModifier.equals("ALWAYS_NIGHT")) {
                                for (String worldName : activeWorlds) {
                                    org.bukkit.World w = Bukkit.getWorld(worldName);
                                    if (w != null)
                                        w.setTime(18000);
                                }
                            } else if (activeModifier.equals("HYDROPHOBIA")) {
                                for (Player p : Bukkit.getOnlinePlayers()) {
                                    if (p.getGameMode() == GameMode.SURVIVAL && p.isInWater()) {
                                        p.damage(2.0);
                                        p.addPotionEffect(new org.bukkit.potion.PotionEffect(
                                                org.bukkit.potion.PotionEffectType.DARKNESS, 100, 0, false, false));
                                    }
                                }
                            } else if (activeModifier.equals("SWAP_PLAYERS")) {
                                swapTicks[0]++;
                                if (swapTicks[0] >= 45) {
                                    swapTicks[0] = 0;
                                    boolean solo = teams.size() > 1 && teams.get(0).size() == 1;
                                    boolean duo = teams.size() > 0 && teams.get(0).size() > 1;
                                    if (solo) {
                                        List<org.bukkit.Location> locs = new ArrayList<>();
                                        for (List<Player> t : teams) {
                                            if (!t.isEmpty() && t.get(0).isOnline() && !t.get(0).isDead()
                                                    && t.get(0).getGameMode() == GameMode.SURVIVAL) {
                                                locs.add(t.get(0).getLocation().clone());
                                            } else {
                                                locs.add(null);
                                            }
                                        }
                                        org.bukkit.Location firstValidLoc = null;
                                        for (int i = 0; i < locs.size(); i++) {
                                            if (locs.get(i) != null) {
                                                firstValidLoc = locs.get(i).clone();
                                                break;
                                            }
                                        }
                                        if (firstValidLoc != null) {
                                            Bukkit.broadcast(messageManager.get("prefix")
                                                    .append(messageManager.get("players_swapping")));
                                            Bukkit.getOnlinePlayers().forEach(pl -> pl.playSound(pl.getLocation(),
                                                    Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1));

                                            for (int i = 0; i < teams.size(); i++) {
                                                if (locs.get(i) == null)
                                                    continue;
                                                Player p = teams.get(i).get(0);
                                                org.bukkit.Location dest = null;
                                                for (int j = i + 1; j < teams.size(); j++) {
                                                    if (locs.get(j) != null) {
                                                        dest = locs.get(j).clone();
                                                        break;
                                                    }
                                                }
                                                if (dest == null)
                                                    dest = firstValidLoc.clone();
                                                dest.setWorld(p.getWorld());
                                                p.teleport(dest);
                                            }
                                        }
                                    } else if (duo) {
                                        boolean broadcasted = false;
                                        for (List<Player> t : teams) {
                                            if (t.size() > 1) {
                                                Player p1 = t.get(0);
                                                Player p2 = t.get(1);
                                                if (p1.isOnline() && p2.isOnline() && !p1.isDead() && !p2.isDead()
                                                        && p1.getGameMode() == GameMode.SURVIVAL
                                                        && p2.getGameMode() == GameMode.SURVIVAL) {
                                                    if (!broadcasted) {
                                                        Bukkit.broadcast(messageManager.get("prefix")
                                                                .append(messageManager.get("partners_swapping")));
                                                        Bukkit.getOnlinePlayers()
                                                                .forEach(pl -> pl.playSound(pl.getLocation(),
                                                                        Sound.ENTITY_ENDERMAN_TELEPORT, 1, 1));
                                                        broadcasted = true;
                                                    }
                                                    org.bukkit.Location l1 = p1.getLocation().clone();
                                                    org.bukkit.Location l2 = p2.getLocation().clone();
                                                    l1.setWorld(p2.getWorld());
                                                    l2.setWorld(p1.getWorld());
                                                    p1.teleport(l2);
                                                    p2.teleport(l1);
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }, 20L, 20L);

                    if (active && activeModifier != null) {
                        if (activeModifier.equals("SPEED_TIME")) {
                            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "tick rate 60");
                        } else if (activeModifier.equals("NO_REGEN")) {
                            for (String worldName : activeWorlds) {
                                org.bukkit.World w = Bukkit.getWorld(worldName);
                                if (w != null)
                                    w.setGameRule(GameRule.NATURAL_REGENERATION, false);
                            }
                            org.bukkit.World wMain = Bukkit.getWorld(GAME_WORLD_NAME);
                            if (wMain != null)
                                wMain.setGameRule(GameRule.NATURAL_REGENERATION, false);
                        } else if (activeModifier.equals("FIVE_HEARTS")) {
                            for (Player p : Bukkit.getOnlinePlayers()) {
                                org.bukkit.attribute.AttributeInstance attr = p
                                        .getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
                                if (attr != null)
                                    attr.setBaseValue(10.0);
                                p.setHealth(10.0);
                            }
                        } else if (activeModifier.equals("GIANT")) {
                            for (Player p : Bukkit.getOnlinePlayers()) {
                                org.bukkit.attribute.AttributeInstance attr = p
                                        .getAttribute(org.bukkit.attribute.Attribute.GENERIC_SCALE);
                                if (attr != null)
                                    attr.setBaseValue(2.0);
                            }
                        } else if (activeModifier.equals("LILIPUT")) {
                            for (Player p : Bukkit.getOnlinePlayers()) {
                                org.bukkit.attribute.AttributeInstance attr = p
                                        .getAttribute(org.bukkit.attribute.Attribute.GENERIC_SCALE);
                                if (attr != null)
                                    attr.setBaseValue(0.5);
                            }
                        } else if (activeModifier.equals("NO_COORDS")) {
                            for (String worldName : activeWorlds) {
                                org.bukkit.World w = Bukkit.getWorld(worldName);
                                if (w != null)
                                    w.setGameRule(GameRule.REDUCED_DEBUG_INFO, true);
                            }
                            org.bukkit.World wMain = Bukkit.getWorld(GAME_WORLD_NAME);
                            if (wMain != null)
                                wMain.setGameRule(GameRule.REDUCED_DEBUG_INFO, true);
                        }
                    }

                    Bukkit.broadcast(messageManager.get("go_message"));
                    Bukkit.getOnlinePlayers()
                            .forEach(p -> p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1, 1));
                }
                ticksLeft--;
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void showHelp(CommandSender sender) {
        sender.sendMessage(messageManager.get("help_header"));
        sender.sendMessage(messageManager.get("help_admin"));
        sender.sendMessage(messageManager.get("help_stop"));
        sender.sendMessage(messageManager.get("help_info"));
        sender.sendMessage(messageManager.get("help_invite"));
        sender.sendMessage(messageManager.get("help_accept"));
        sender.sendMessage(messageManager.get("help_leave"));
        sender.sendMessage(messageManager.get("help_join"));
        sender.sendMessage(messageManager.get("help_surrender"));
        sender.sendMessage(messageManager.get("help_help"));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label,
            @NotNull String[] args) {
        if (args.length == 0) {
            showHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "admin":
                if (!sender.hasPermission("itemhunt.admin")) {
                    sender.sendMessage(messageManager.get("no_permission"));
                    return true;
                }
                if (!(sender instanceof Player)) {
                    sender.sendMessage(messageManager.get("only_players"));
                    return true;
                }
                new AdminMenu(this).openMenu((Player) sender);
                return true;

            case "stop":
                if (!sender.hasPermission("itemhunt.admin")) {
                    sender.sendMessage(messageManager.get("no_permission"));
                    return true;
                }
                stopHunt();
                return true;

            case "info":
                if (targetItem == null) {
                    sender.sendMessage(messageManager.get("prefix").append(messageManager.get("info_no_target")));
                } else {
                    sender.sendMessage(messageManager.get("prefix")
                            .append(messageManager.get("info_target"))
                            .append(Component.translatable(targetItem.translationKey()).color(NamedTextColor.AQUA)));
                }
                return true;

            case "invite":
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(messageManager.get("only_players"));
                    return true;
                }
                if (args.length < 2)
                    return false;
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) {
                    sender.sendMessage(messageManager.get("player_not_found"));
                    return true;
                }
                partyManager.invite(player, target);
                return true;

            case "accept":
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(messageManager.get("only_players"));
                    return true;
                }
                if (args.length < 2)
                    return false;
                Player inviter = Bukkit.getPlayer(args[1]);
                if (inviter == null) {
                    sender.sendMessage(messageManager.get("player_not_found"));
                    return true;
                }
                partyManager.accept(player, inviter);
                return true;

            case "leave":
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(messageManager.get("only_players"));
                    return true;
                }
                partyManager.leave(player);
                return true;

            case "join":
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(messageManager.get("only_players"));
                    return true;
                }
                if (active) {
                    player.setGameMode(GameMode.SPECTATOR);
                    // Just a guess at a safe location, or use first active world
                    if (!activeWorlds.isEmpty()) {
                        World w = Bukkit.getWorld(activeWorlds.iterator().next());
                        if (w != null)
                            player.teleport(w.getSpawnLocation());
                    }
                } else {
                    lobbyMenu.openMenu(player);
                }
                return true;

            case "surrender":
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(messageManager.get("only_players"));
                    return true;
                }
                if (!active) {
                    sender.sendMessage(messageManager.get("prefix").append(messageManager.get("game_not_active")));
                    return true;
                }
                startSurrenderVote(player);
                return true;

            case "vote_stop":
                if (!(sender instanceof Player player))
                    return true;
                if (!voteActive) {
                    player.sendMessage(messageManager.get("prefix").append(messageManager.get("vote_not_active")));
                    return true;
                }
                if (votedPlayers.contains(player.getUniqueId())) {
                    player.sendMessage(messageManager.get("prefix").append(messageManager.get("vote_already_voted")));
                    return true;
                }
                if (args.length < 2)
                    return true;
                if (args[1].equalsIgnoreCase("yes"))
                    stopVotes++;
                votedPlayers.add(player.getUniqueId());
                player.sendMessage(messageManager.get("prefix").append(messageManager.get("vote_accepted")));

                if (stopVotes >= Bukkit.getOnlinePlayers().size() / 2.0) {
                    Bukkit.broadcast(messageManager.get("prefix").append(messageManager.get("surrender_success")));
                    stopVotes = 0;
                    votedPlayers.clear();
                    voteActive = false;
                    stopHunt();
                }
                return true;

            case "help":
                showHelp(sender);
                return true;
        }

        return false;
    }

    private void updateBossBar() {
        if (bossBar == null) {
            bossBar = BossBar.bossBar(Component.empty(), 0f, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
        }

        if (winnerMessage != null) {
            bossBar.name(winnerMessage);
            bossBar.color(BossBar.Color.PURPLE);
            bossBar.progress(1f);
        } else {
            if (targetItem == null)
                return;

            Component name = messageManager.get("bossbar_target")
                    .append(Component.translatable(targetItem.translationKey()).color(NamedTextColor.AQUA));

            if (activeModifier != null && activeModifier.equals("DOUBLE_ITEM")) {
                name = name.append(Component.text(" x2").color(NamedTextColor.RED));
            }

            if (active) {
                long durationMs = System.currentTimeMillis() - startTime;
                String timeStr = formatDuration(durationMs);
                name = name.append(Component.text(" | ")
                        .color(NamedTextColor.GRAY))
                        .append(messageManager.get("bossbar_time"))
                        .append(Component.text(timeStr)
                                .color(NamedTextColor.WHITE));

                bossBar.progress((float) ((durationMs % 3600000.0) / 3600000.0));
                bossBar.color(BossBar.Color.GREEN);

                if (activeModifier != null) {
                    ModifierManager.Modifier m = ModifierManager.getById(activeModifier);
                    if (m != null && m.getType() == ModifierManager.Type.USER) {
                        name = name.append(Component.text(" | ").color(NamedTextColor.GRAY))
                                .append(Component.text("!", NamedTextColor.RED)
                                        .decorate(net.kyori.adventure.text.format.TextDecoration.BOLD))
                                .append(Component.text(" ").append(m.getDisplayName(messageManager)));
                    }
                }
            } else {
                bossBar.progress(0f);
                bossBar.color(BossBar.Color.WHITE);
            }
            bossBar.name(name);
        }
        Bukkit.getOnlinePlayers().forEach(p -> p.showBossBar(bossBar));
    }

    private String formatDuration(long durationMs) {
        long seconds = (durationMs / 1000) % 60;
        long minutes = (durationMs / (1000 * 60)) % 60;
        long hours = (durationMs / (1000 * 60 * 60));
        if (hours > 0)
            return String.format("%d:%02d:%02d", hours, minutes, seconds);
        return String.format("%02d:%02d", minutes, seconds);
    }

    public void stopHunt() {
        this.active = false;
        this.frozen = false;
        if (surrenderTask != null) {
            surrenderTask.cancel();
            surrenderTask = null;
        }
        surrenderActive = false;
        surrenderVotes.clear();

        if (bossBar != null) {
            Bukkit.getOnlinePlayers().forEach(p -> p.hideBossBar(bossBar));
        }
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }
        if (sharedSyncTask != null) {
            sharedSyncTask.cancel();
            sharedSyncTask = null;
        }
        if (modifierTask != null) {
            modifierTask.cancel();
            modifierTask = null;
        }

        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "tick rate 20");
        this.targetItem = null;
        this.winnerMessage = null;

        Bukkit.broadcast(messageManager.get("prefix").append(messageManager.get("returning_to_lobby")));

        // Teleport everyone back to lobby first
        World lobby = Bukkit.getWorlds().get(0);
        org.bukkit.Location exactSpawn = lobby.getSpawnLocation();
        exactSpawn.add(0.5, 0, 0.5); // Center block
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.teleport(exactSpawn);
            p.getInventory().clear();
            org.bukkit.attribute.AttributeInstance hpAttr = p
                    .getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);
            if (hpAttr != null)
                hpAttr.setBaseValue(20.0);
            org.bukkit.attribute.AttributeInstance scaleAttr = p
                    .getAttribute(org.bukkit.attribute.Attribute.GENERIC_SCALE);
            if (scaleAttr != null)
                scaleAttr.setBaseValue(1.0);
            p.setExp(0);
            p.setLevel(0);
            p.setHealth(20);
            p.setFoodLevel(20);
            p.setRespawnLocation(null, true);
            p.setGameMode(GameMode.SURVIVAL);
        }

        // Unload and delete game worlds
        for (String w : activeWorlds) {
            org.bukkit.World bw = Bukkit.getWorld(w);
            if (bw != null) {
                bw.setGameRule(GameRule.NATURAL_REGENERATION, true);
                bw.setGameRule(GameRule.REDUCED_DEBUG_INFO, false);
            }
            unloadGameWorld(w);
            unloadGameWorld(w + "_nether");
            unloadGameWorld(w + "_the_end");
        }
        activeWorlds.clear();
        teams.clear();

        Iterator<org.bukkit.advancement.Advancement> it = Bukkit.advancementIterator();
        while (it.hasNext()) {
            org.bukkit.advancement.Advancement adv = it.next();
            for (Player p : Bukkit.getOnlinePlayers()) {
                org.bukkit.advancement.AdvancementProgress prog = p.getAdvancementProgress(adv);
                for (String criteria : prog.getAwardedCriteria()) {
                    prog.revokeCriteria(criteria);
                }
            }
        }

        // Give players the compass back
        Bukkit.getOnlinePlayers().forEach(p -> lobbyMenu.giveCompass(p));
    }

    public void checkWinner(Player player, Material material) {
        if (player == null && material == null) {
            // Premature stop via surrender vote
            this.active = false;
            this.frozen = false;
            if (updateTask != null)
                updateTask.cancel();
            Bukkit.getOnlinePlayers().forEach(p -> {
                p.setGameMode(GameMode.SPECTATOR);
                p.getInventory().clear();
            });
            Bukkit.getScheduler().runTaskLater(this, this::stopHunt, 300L); // 15s to view
            return;
        }

        if (!active || targetItem == null || material != targetItem)
            return;
        if (player.getGameMode() == GameMode.CREATIVE)
            return;

        if (activeModifier != null && activeModifier.equals("DOUBLE_ITEM")) {
            int count = 0;
            if (isSharedMode()) {
                // Inventories are synced, just check the player who triggered it
                for (ItemStack item : player.getInventory().getContents()) {
                    if (item != null && item.getType() == targetItem)
                        count += item.getAmount();
                }
            } else {
                List<Player> teamCheck = getTeam(player);
                if (teamCheck != null && teamCheck.size() > 1) {
                    for (Player tp : teamCheck) {
                        for (ItemStack item : tp.getInventory().getContents()) {
                            if (item != null && item.getType() == targetItem)
                                count += item.getAmount();
                        }
                    }
                } else {
                    for (ItemStack item : player.getInventory().getContents()) {
                        if (item != null && item.getType() == targetItem)
                            count += item.getAmount();
                    }
                }
            }
            if (count < 2)
                return;
        }

        this.active = false; // Stop timer immediately
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }

        long durationMs = System.currentTimeMillis() - startTime;
        String timeStr = formatDuration(durationMs);

        List<Player> team = getTeam(player);
        Component winnersNames = player.displayName().color(NamedTextColor.WHITE);
        Component winMsg;
        if (team != null && team.size() > 1) {
            winMsg = messageManager.get("prefix").append(messageManager.get("winner_duo",
                    "player1", team.get(0).getName(),
                    "player2", team.get(1).getName(),
                    "item", material.name(),
                    "time", timeStr));
        } else {
            winMsg = messageManager.get("prefix").append(messageManager.get("winner_solo",
                    "player", player.getName(),
                    "item", material.name(),
                    "time", timeStr));
        }
        Bukkit.broadcast(winMsg);
        // Show winner in BossBar
        this.winnerMessage = messageManager.get("bossbar_winner")
                .append(winnersNames)
                .append(Component.text(" | ").color(NamedTextColor.GRAY))
                .append(Component.text(timeStr).color(NamedTextColor.LIGHT_PURPLE));
        updateBossBar();

        // Broadcast Seed
        Bukkit.broadcast(messageManager.get("prefix").append(messageManager.get("world_seed",
                "seed", String.valueOf(currentSeed))));

        // Set everyone to spectator and clear inv
        Bukkit.getOnlinePlayers().forEach(p -> {
            p.setGameMode(GameMode.SPECTATOR);
            p.getInventory().clear();

            if (p.getWorld().equals(player.getWorld())) {
                org.bukkit.entity.Firework fw = (org.bukkit.entity.Firework) p.getWorld().spawnEntity(p.getLocation(),
                        org.bukkit.entity.EntityType.FIREWORK_ROCKET);
                org.bukkit.inventory.meta.FireworkMeta fwm = fw.getFireworkMeta();
                fwm.addEffect(org.bukkit.FireworkEffect.builder()
                        .with(org.bukkit.FireworkEffect.Type.BALL_LARGE)
                        .withColor(org.bukkit.Color.AQUA, org.bukkit.Color.YELLOW)
                        .withFade(org.bukkit.Color.WHITE)
                        .trail(true)
                        .flicker(true)
                        .build());
                fwm.setPower(1);
                fw.setFireworkMeta(fwm);
            }
        });

        Bukkit.broadcast(messageManager.get("prefix").append(messageManager.get("world_removing_delay")));

        // Delay cleanup
        Bukkit.getScheduler().runTaskLater(this, this::stopHunt, 300L); // 15 seconds
    }

    private void unloadGameWorld(String name) {
        World world = Bukkit.getWorld(name);
        if (world != null) {
            // Kick any remaining entities/players just in case
            world.getPlayers().forEach(p -> p.teleport(Bukkit.getWorlds().get(0).getSpawnLocation()));
            Bukkit.unloadWorld(world, false);
        }
        deleteWorldFolder(new File(name));
    }

    private void deleteWorldFolder(File path) {
        if (path.exists()) {
            try (var walker = Files.walk(path.toPath())) {
                walker.sorted(Comparator.reverseOrder())
                        .map(Path::toFile)
                        .forEach(File::delete);
            } catch (IOException e) {
                getLogger().severe("Could not delete world folder: " + path.getName());
            }
        }
    }

    public void stopHuntPrematurely() {
        Bukkit.broadcast(messageManager.get("prefix").append(messageManager.get("surrender_success")));
        if (bossBar != null)
            bossBar.name(messageManager.get("bossbar_vote_surrender"));
        checkWinner(null, null); // Stop the game cleanly and run delayed cleanup
    }

    public void startSurrenderVote(Player initiator) {
        if (!active && !frozen) {
            initiator.sendMessage(messageManager.get("game_not_active"));
            return;
        }
        if (surrenderActive) {
            initiator.sendMessage(messageManager.get("vote_already_active"));
            return;
        }
        surrenderActive = true;
        surrenderVotes.clear();
        surrenderVotes.put(initiator.getUniqueId(), true);

        Bukkit.broadcast(Component.text("-------------------------------").color(NamedTextColor.YELLOW));
        Bukkit.broadcast(initiator.displayName().color(NamedTextColor.WHITE)
                .append(messageManager.get("vote_started")));
        Bukkit.broadcast(messageManager.get("vote_duration"));

        Component yesBtn = messageManager.get("vote_btn_yes")
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/itemhunt vote_stop yes"))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(messageManager.get("vote_hover_yes")));

        Component noBtn = messageManager.get("vote_btn_no")
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/itemhunt vote_stop no"))
                .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(messageManager.get("vote_hover_no")));

        Bukkit.broadcast(yesBtn.append(Component.text("  ")).append(noBtn));
        Bukkit.broadcast(Component.text("-------------------------------").color(NamedTextColor.YELLOW));

        surrenderTask = Bukkit.getScheduler().runTaskLater(this, this::resolveSurrenderVote, 600L); // 30s
        checkSurrenderVote();
    }

    public void submitSurrenderVote(Player player, boolean accept) {
        if (!surrenderActive) {
            player.sendMessage(messageManager.get("vote_not_active"));
            return;
        }
        if (surrenderVotes.containsKey(player.getUniqueId())) {
            player.sendMessage(messageManager.get("vote_already_voted"));
            return;
        }
        surrenderVotes.put(player.getUniqueId(), accept);
        player.sendMessage(messageManager.get("vote_accepted"));
        checkSurrenderVote();
    }

    private void checkSurrenderVote() {
        if (!surrenderActive)
            return;
        int totalPlayers = Bukkit.getOnlinePlayers().size();
        if (surrenderVotes.size() >= totalPlayers && totalPlayers > 0) {
            if (surrenderTask != null)
                surrenderTask.cancel();
            resolveSurrenderVote();
        }
    }

    private void resolveSurrenderVote() {
        if (!surrenderActive)
            return;
        surrenderActive = false;
        long yesCount = surrenderVotes.values().stream().filter(v -> v).count();
        long noCount = surrenderVotes.values().stream().filter(v -> !v).count();

        if (yesCount > noCount) {
            stopHuntPrematurely();
        } else {
            Bukkit.broadcast(messageManager.get("prefix").append(messageManager.get("surrender_failed")));
        }
    }

    public boolean isRoulette(org.bukkit.inventory.Inventory inv) {
        return rouletteInv != null && rouletteInv.equals(inv);
    }

    public void joinGameWorld(Player player) {
        if (!active && !frozen) {
            player.sendMessage(messageManager.get("hunt_not_active"));
            return;
        }

        if (!activeWorlds.isEmpty()) {
            player.sendMessage(messageManager.get("game_active_spectator"));
            String firstWorld = activeWorlds.iterator().next();
            player.teleport(Bukkit.getWorld(firstWorld).getSpawnLocation());
            player.setGameMode(GameMode.SPECTATOR);
            showBossBarToPlayer(player);
        }
    }

    public void showBossBarToPlayer(Player player) {
        if (targetItem != null) {
            if (bossBar == null)
                updateBossBar();
            player.showBossBar(bossBar);
        }
    }

    public String getGameWorldName() {
        return GAME_WORLD_NAME;
    }

    public Material getTargetItem() {
        return targetItem;
    }

    public boolean isFrozen() {
        return frozen;
    }

    public boolean isActive() {
        return active;
    }

    public String getActiveModifier() {
        return activeModifier;
    }

    public void setActiveModifier(String modifier) {
        this.activeModifier = modifier;
    }

    public boolean isModifierActive() {
        return modifierActive;
    }

    public boolean isVoteWorldEnabled() {
        return voteWorldEnabled;
    }

    public void setVoteWorldEnabled(boolean v) {
        this.voteWorldEnabled = v;
        saveConfigValues();
    }

    public boolean isRerollItemEnabled() {
        return rerollItemEnabled;
    }

    public void setRerollItemEnabled(boolean v) {
        this.rerollItemEnabled = v;
        saveConfigValues();
    }

    public boolean isRerollModifierEnabled() {
        return rerollModifierEnabled;
    }

    public void setRerollModifierEnabled(boolean v) {
        this.rerollModifierEnabled = v;
        saveConfigValues();
    }

    public boolean isVotePvpEnabled() {
        return votePvpEnabled;
    }

    public void setVotePvpEnabled(boolean v) {
        this.votePvpEnabled = v;
        saveConfigValues();
    }

    public boolean isVotePlayersEnabled() {
        return votePlayersEnabled;
    }

    public void setVotePlayersEnabled(boolean v) {
        this.votePlayersEnabled = v;
        saveConfigValues();
    }

    public boolean isVoteModeEnabled() {
        return voteModeEnabled;
    }

    public void setVoteModeEnabled(boolean v) {
        this.voteModeEnabled = v;
        saveConfigValues();
    }

    public boolean isVoteSharedEnabled() {
        return voteSharedEnabled;
    }

    public void setVoteSharedEnabled(boolean v) {
        this.voteSharedEnabled = v;
        saveConfigValues();
    }

    public boolean isVoteModifierEnabled() {
        return voteModifierEnabled;
    }

    public void setVoteModifierEnabled(boolean v) {
        this.voteModifierEnabled = v;
        saveConfigValues();
    }

    public boolean isAllowServerModifiers() {
        return allowServerModifiers;
    }

    public void setAllowServerModifiers(boolean v) {
        this.allowServerModifiers = v;
        saveConfigValues();
    }

    public boolean isAllowUserModifiers() {
        return allowUserModifiers;
    }

    public void setAllowUserModifiers(boolean v) {
        this.allowUserModifiers = v;
        saveConfigValues();
    }

    public String getDefaultMode() {
        return defaultMode;
    }

    public void setDefaultMode(String mode) {
        this.defaultMode = mode;
        saveConfigValues();
    }

    public boolean isDefaultSharedInv() {
        return defaultSharedInv;
    }

    public void setDefaultSharedInv(boolean shared) {
        this.defaultSharedInv = shared;
        saveConfigValues();
    }

    public String getDefaultWorldType() {
        return defaultWorldType;
    }

    public void setDefaultWorldType(String type) {
        this.defaultWorldType = type;
        saveConfigValues();
    }

    public boolean isDefaultPvpEnabled() {
        return defaultPvpEnabled;
    }

    public void setDefaultPvpEnabled(boolean enabled) {
        this.defaultPvpEnabled = enabled;
        saveConfigValues();
    }

    public boolean isRerollTiebreakerFavorReroll() {
        return rerollTiebreakerFavorReroll;
    }

    public void setRerollTiebreakerFavorReroll(boolean v) {
        this.rerollTiebreakerFavorReroll = v;
        saveConfigValues();
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String lang) {
        this.language = lang;
        saveConfigValues();
        messageManager.load();
    }
}
