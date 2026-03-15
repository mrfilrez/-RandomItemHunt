package me.mrfilrez.randomitem;

import org.bukkit.Material;
import java.util.*;
import java.util.stream.Collectors;

public class ItemManager {
    private static final Set<Material> BLACKLIST = EnumSet.of(
        Material.AIR, Material.CAVE_AIR, Material.VOID_AIR,
        Material.BEDROCK, Material.BARRIER, Material.COMMAND_BLOCK,
        Material.COMMAND_BLOCK_MINECART, Material.CHAIN_COMMAND_BLOCK,
        Material.REPEATING_COMMAND_BLOCK, Material.STRUCTURE_BLOCK,
        Material.STRUCTURE_VOID, Material.DEBUG_STICK, Material.JIGSAW,
        Material.LIGHT, Material.SPAWNER, Material.END_PORTAL_FRAME,
        Material.REINFORCED_DEEPSLATE, Material.KNOWLEDGE_BOOK,
        Material.BUNDLE, Material.TRIAL_KEY, Material.OMINOUS_TRIAL_KEY
    );

    private static List<Material> cachedItems;

    public static Material getRandomItem() {
        if (cachedItems == null) {
            cachedItems = Arrays.stream(Material.values())
                .filter(Material::isItem)
                .filter(m -> !BLACKLIST.contains(m))
                .filter(m -> !m.name().contains("SPAWN_EGG"))
                .filter(m -> !m.name().contains("INFESTED"))
                .collect(Collectors.toList());
        }
        return cachedItems.get(new Random().nextInt(cachedItems.size()));
    }

    public static String formatName(Material material) {
        String name = material.name().toLowerCase().replace("_", " ");
        return name.substring(0, 1).toUpperCase() + name.substring(1);
    }
}
