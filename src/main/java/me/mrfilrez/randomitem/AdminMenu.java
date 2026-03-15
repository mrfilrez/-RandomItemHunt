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

import java.util.ArrayList;
import java.util.List;

public class AdminMenu {
    private final RandomItemHunt plugin;
    private Inventory menu;
    private int page = 1; // 1: Settings, 2: Start Game

    // Local setup state (page 2)
    private String selectedMode = "SOLO";
    private String selectedWorldType = "SHARED";
    private String selectedSharedMode = "SEPARATE_INV";
    private String selectedPvp = "OFF";
    private String selectedModifier = "NONE";

    public AdminMenu(RandomItemHunt plugin) {
        this.plugin = plugin;
        loadQuickStartParams();
    }

    private void loadQuickStartParams() {
        this.selectedMode = plugin.getConfig().getString("quick_start.mode", "SOLO");
        this.selectedWorldType = plugin.getConfig().getString("quick_start.world_type", "SHARED");
        this.selectedSharedMode = plugin.getConfig().getString("quick_start.shared_inventory", "SEPARATE_INV");
        this.selectedPvp = plugin.getConfig().getString("quick_start.pvp", "OFF");
        this.selectedModifier = plugin.getConfig().getString("quick_start.modifier", "NONE");
    }

    private void saveQuickStartParams() {
        plugin.getConfig().set("quick_start.mode", selectedMode);
        plugin.getConfig().set("quick_start.world_type", selectedWorldType);
        plugin.getConfig().set("quick_start.shared_inventory", selectedSharedMode);
        plugin.getConfig().set("quick_start.pvp", selectedPvp);
        plugin.getConfig().set("quick_start.modifier", selectedModifier);
        plugin.saveConfig();
    }

    public void openMenu(Player player) {
        MessageManager msg = plugin.getMessageManager();
        menu = Bukkit.createInventory(null, 27,
                msg.get("admin_menu_title", "page", String.valueOf(page)));
        updateMenu();
        player.openInventory(menu);
    }

    private void updateMenu() {
        menu.clear();
        fillBackground(menu);

        if (page == 1) {
            drawSettingsPage();
        } else {
            drawStartPage();
        }
    }

    private void fillBackground(Inventory inv) {
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        meta.displayName(Component.empty());
        glass.setItemMeta(meta);
        for (int i = 0; i < 27; i++)
            inv.setItem(i, glass);
    }

    private void drawSettingsPage() {
        MessageManager msg = plugin.getMessageManager();
        String on = msg.getRaw("status_on");
        String off = msg.getRaw("status_off");

        // Toggles for voting phases (Row 1)
        menu.setItem(0, createBtn(plugin.isVoteModeEnabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_vote_mode").replace("<status>", plugin.isVoteModeEnabled() ? on : off),
                msg.getRaw("admin_lore_vote_mode")));

        menu.setItem(1, createBtn(plugin.isVoteSharedEnabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_vote_shared").replace("<status>", plugin.isVoteSharedEnabled() ? on : off),
                msg.getRaw("admin_lore_vote_shared")));

        menu.setItem(2, createBtn(plugin.isVoteWorldEnabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_vote_world").replace("<status>", plugin.isVoteWorldEnabled() ? on : off),
                msg.getRaw("admin_lore_vote_world")));

        menu.setItem(3, createBtn(plugin.isRerollItemEnabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_reroll_item").replace("<status>", plugin.isRerollItemEnabled() ? on : off),
                msg.getRaw("admin_lore_reroll_item")));

        menu.setItem(4, createBtn(plugin.isRerollModifierEnabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_reroll_modifier").replace("<status>", plugin.isRerollModifierEnabled() ? on : off),
                msg.getRaw("admin_lore_reroll_modifier")));

        menu.setItem(5, createBtn(plugin.isVotePvpEnabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_vote_pvp").replace("<status>", plugin.isVotePvpEnabled() ? on : off),
                msg.getRaw("admin_lore_vote_pvp")));

        menu.setItem(6, createBtn(plugin.isVotePlayersEnabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_vote_players").replace("<status>", plugin.isVotePlayersEnabled() ? on : off),
                msg.getRaw("admin_lore_vote_players")));

        menu.setItem(7, createBtn(plugin.isVoteModifierEnabled() ? Material.LIME_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_vote_modifier").replace("<status>", plugin.isVoteModifierEnabled() ? on : off),
                msg.getRaw("admin_lore_vote_modifier")));

        menu.setItem(8, createBtn(plugin.isAllowServerModifiers() ? Material.PURPLE_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_allow_server").replace("<status>", plugin.isAllowServerModifiers() ? on : off),
                msg.getRaw("admin_lore_allow_server")));

        menu.setItem(17, createBtn(plugin.isAllowUserModifiers() ? Material.ORANGE_DYE : Material.GRAY_DYE,
                msg.getRaw("settings_allow_user").replace("<status>", plugin.isAllowUserModifiers() ? on : off),
                msg.getRaw("admin_lore_allow_user")));

        // Defaults if voting is disabled (Row 2) - same columns
        String modeSolo = msg.getRaw("mode_solo");
        String modeDuo = msg.getRaw("mode_duo");
        menu.setItem(9, createBtn(plugin.getDefaultMode().equals("SOLO") ? Material.IRON_SWORD : Material.DIAMOND_SWORD,
                msg.getRaw("settings_default_mode").replace("<mode>",
                        plugin.getDefaultMode().equals("SOLO") ? modeSolo : modeDuo),
                msg.getRaw("admin_lore_default_mode")));

        String typeShared = msg.getRaw("type_shared");
        String typeSeparate = msg.getRaw("type_separate");
        menu.setItem(10, createBtn(plugin.isDefaultSharedInv() ? Material.CHEST : Material.ENDER_CHEST,
                msg.getRaw("settings_default_shared").replace("<type>",
                        plugin.isDefaultSharedInv() ? typeShared : typeSeparate),
                msg.getRaw("admin_lore_default_shared")));

        menu.setItem(11, createBtn(Material.COMPASS,
                msg.getRaw("settings_default_world").replace("<type>",
                        plugin.getDefaultWorldType().equals("SHARED") ? typeShared : typeSeparate),
                msg.getRaw("admin_lore_default_world")));

        menu.setItem(14, createBtn(Material.NETHERITE_SWORD,
                msg.getRaw("settings_default_pvp").replace("<status>", plugin.isDefaultPvpEnabled() ? on : off),
                msg.getRaw("admin_lore_default_pvp")));

        String actionReroll = msg.getRaw("action_reroll");
        String actionAccept = msg.getRaw("action_accept");
        menu.setItem(16, createBtn(plugin.isRerollTiebreakerFavorReroll() ? Material.REPEATER : Material.COMPARATOR,
                msg.getRaw("settings_tiebreaker").replace("<action>",
                        plugin.isRerollTiebreakerFavorReroll() ? actionReroll : actionAccept),
                msg.getRaw("admin_lore_tiebreaker")));

        menu.setItem(15, createBtn(Material.PAPER,
                msg.getRaw("settings_language_label") + plugin.getLanguage(),
                msg.getRaw("admin_lore_language")));

        // Navigation
        menu.setItem(26, createBtn(Material.ARROW, msg.getRaw("menu_next_page"), msg.getRaw("admin_lore_next_page")));
    }

    private void drawStartPage() {
        MessageManager msg = plugin.getMessageManager();
        // Quick setup for immediate launch
        String modeSolo = msg.getRaw("mode_solo");
        String modeDuo = msg.getRaw("mode_duo");
        menu.setItem(10, createBtn(selectedMode.equals("SOLO") ? Material.IRON_SWORD : Material.DIAMOND_SWORD,
                msg.getRaw("setup_mode").replace("<mode>", selectedMode.equals("SOLO") ? modeSolo : modeDuo),
                msg.getRaw("admin_lore_setup_change")));

        String typeShared = msg.getRaw("type_shared");
        String typeSeparate = msg.getRaw("type_separate");
        menu.setItem(11,
                createBtn(selectedWorldType.equals("SHARED") ? Material.GRASS_BLOCK : Material.END_PORTAL_FRAME,
                        msg.getRaw("setup_world").replace("<type>",
                                selectedWorldType.equals("SHARED") ? typeShared : typeSeparate),
                        msg.getRaw("admin_lore_setup_change")));

        // Target Item (Rerolling here is manual)
        if (plugin.getTargetItem() != null) {
            ItemStack target = new ItemStack(plugin.getTargetItem());
            ItemMeta tm = target.getItemMeta();
            tm.displayName(msg.get("setup_item", "item", "")
                    .append(Component.translatable(target.getType().translationKey())));
            List<Component> lore = new ArrayList<>();
            lore.add(msg.get("admin_lore_reroll"));
            tm.lore(lore);
            target.setItemMeta(tm);
            menu.setItem(13, target);
        } else {
            menu.setItem(13,
                    createBtn(Material.ENDER_CHEST,
                            msg.getRaw("setup_item").replace("<item>", msg.getRaw("setup_item_random")),
                            msg.getRaw("admin_lore_setup_change")));
        }

        menu.setItem(15, createBtn(selectedSharedMode.equals("SHARED_INV") ? Material.CHEST : Material.ENDER_CHEST,
                msg.getRaw("setup_shared").replace("<type>",
                        selectedSharedMode.equals("SHARED_INV") ? typeShared : typeSeparate),
                msg.getRaw("admin_lore_only_duo")));

        ModifierManager.Modifier mod = ModifierManager.getById(selectedModifier);
        if (mod != null) {
            ItemStack modItem = new ItemStack(mod.getIcon());
            ItemMeta mm = modItem.getItemMeta();
            mm.displayName(msg.get("setup_modifier", "mod", "").append(mod.getDisplayName(msg)));
            List<Component> lore = new ArrayList<>();
            lore.add(msg.get("admin_lore_reroll"));
            lore.add(msg.get("admin_lore_remove"));
            mm.lore(lore);
            modItem.setItemMeta(mm);
            menu.setItem(16, modItem);
        } else {
            menu.setItem(16,
                    createBtn(Material.GLASS_BOTTLE,
                            msg.getRaw("setup_modifier").replace("<mod>", msg.getRaw("setup_mod_none")),
                            msg.getRaw("admin_lore_reroll")));
        }

        String on = msg.getRaw("status_on");
        String off = msg.getRaw("status_off");
        menu.setItem(17, createBtn(selectedPvp.equals("ON") ? Material.DIAMOND_CHESTPLATE : Material.BARRIER,
                msg.getRaw("setup_pvp").replace("<status>", selectedPvp.equals("ON") ? on : off),
                msg.getRaw("admin_lore_setup_change")));

        // Navigation & Start
        menu.setItem(18, createBtn(Material.ARROW, msg.getRaw("menu_back_page"), msg.getRaw("admin_lore_back_page")));
        menu.setItem(26, createBtn(Material.EMERALD_BLOCK, msg.getRaw("menu_start_game"),
                msg.getRaw("admin_lore_quick_start")));
    }

    private ItemStack createBtn(Material mat, String name, String loreText) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name).color(NamedTextColor.GREEN)
                .decorate(net.kyori.adventure.text.format.TextDecoration.BOLD));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text(loreText).color(NamedTextColor.GRAY));
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isMenu(Inventory inv) {
        return menu != null && menu.equals(inv);
    }

    public void handleClick(Player player, ItemStack clickedItem, int slot,
            org.bukkit.event.inventory.InventoryClickEvent event) {
        if (clickedItem == null || clickedItem.getType() == Material.GRAY_STAINED_GLASS_PANE)
            return;
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1, 1);

        if (page == 1) {
            switch (slot) {
                case 0:
                    plugin.setVoteModeEnabled(!plugin.isVoteModeEnabled());
                    break;
                case 1:
                    plugin.setVoteSharedEnabled(!plugin.isVoteSharedEnabled());
                    break;
                case 2:
                    plugin.setVoteWorldEnabled(!plugin.isVoteWorldEnabled());
                    break;
                case 3:
                    plugin.setRerollItemEnabled(!plugin.isRerollItemEnabled());
                    break;
                case 4:
                    plugin.setRerollModifierEnabled(!plugin.isRerollModifierEnabled());
                    break;
                case 5:
                    plugin.setVotePvpEnabled(!plugin.isVotePvpEnabled());
                    break;
                case 6:
                    plugin.setVotePlayersEnabled(!plugin.isVotePlayersEnabled());
                    break;
                case 7:
                    plugin.setVoteModifierEnabled(!plugin.isVoteModifierEnabled());
                    break;
                case 8:
                    plugin.setAllowServerModifiers(!plugin.isAllowServerModifiers());
                    break;
                case 17:
                    plugin.setAllowUserModifiers(!plugin.isAllowUserModifiers());
                    break;

                case 9:
                    plugin.setDefaultMode(plugin.getDefaultMode().equals("SOLO") ? "DUO" : "SOLO");
                    break;
                case 10:
                    plugin.setDefaultSharedInv(!plugin.isDefaultSharedInv());
                    break;
                case 11:
                    plugin.setDefaultWorldType(plugin.getDefaultWorldType().equals("SHARED") ? "SEPARATE" : "SHARED");
                    break;
                case 14:
                    plugin.setDefaultPvpEnabled(!plugin.isDefaultPvpEnabled());
                    break;
                case 16:
                    plugin.setRerollTiebreakerFavorReroll(!plugin.isRerollTiebreakerFavorReroll());
                    break;
                case 15:
                    plugin.setLanguage(plugin.getLanguage().equals("RU") ? "EN" : "RU");
                    break;

                case 26:
                    page = 2;
                    break;
            }
        } else {
            switch (slot) {
                case 10:
                    selectedMode = selectedMode.equals("SOLO") ? "DUO" : "SOLO";
                    saveQuickStartParams();
                    break;
                case 11:
                    selectedWorldType = selectedWorldType.equals("SHARED") ? "SEPARATE" : "SHARED";
                    saveQuickStartParams();
                    break;
                case 13:
                    plugin.setTarget(ItemManager.getRandomItem());
                    break;
                case 15:
                    selectedSharedMode = selectedSharedMode.equals("SHARED_INV") ? "SEPARATE_INV" : "SHARED_INV";
                    saveQuickStartParams();
                    break;
                case 16:
                    if (event.isRightClick()) {
                        selectedModifier = "NONE";
                    } else {
                        ModifierManager.Modifier randomMod = ModifierManager.getRandom(plugin.isAllowServerModifiers(),
                                plugin.isAllowUserModifiers());
                        if (randomMod != null) {
                            selectedModifier = randomMod.getId();
                        } else {
                            selectedModifier = "NONE";
                            player.sendMessage(plugin.getMessageManager().get("admin_msg_modifiers_disabled"));
                        }
                    }
                    saveQuickStartParams();
                    break;
                case 17:
                    selectedPvp = selectedPvp.equals("ON") ? "OFF" : "ON";
                    saveQuickStartParams();
                    break;
                case 18:
                    page = 1;
                    break;
                case 26:
                    player.closeInventory();
                    Bukkit.broadcast(plugin.getMessageManager().get("admin_msg_forced_start"));
                    boolean sharedM = selectedMode.equals("DUO") && selectedSharedMode.equals("SHARED_INV");
                    String modS = selectedModifier.equals("NONE") ? null : selectedModifier;
                    if (plugin.getTargetItem() == null) {
                        plugin.setTarget(ItemManager.getRandomItem());
                    }
                    plugin.startGameFromLobby(selectedMode, selectedWorldType, sharedM, selectedPvp.equals("ON"), modS);
                    return;
            }
        }
        updateMenu();
    }
}
