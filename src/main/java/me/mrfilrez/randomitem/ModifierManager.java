package me.mrfilrez.randomitem;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ModifierManager {
    public enum Type {
        SERVER, // Effects enforced by the plugin
        USER // Challenges for the user to perform (FOV, FPS, etc.)
    }

    public static class Modifier {
        private final String id;
        private final Type type;
        private final Material icon;

        public Modifier(String id, Type type, Material icon) {
            this.id = id;
            this.type = type;
            this.icon = icon;
        }

        public String getId() {
            return id;
        }

        public Type getType() {
            return type;
        }

        public Material getIcon() {
            return icon;
        }

        public Component getDisplayName(MessageManager msg) {
            NamedTextColor color = (type == Type.SERVER) ? NamedTextColor.DARK_PURPLE : NamedTextColor.GOLD;
            return msg.get("modifier_" + id.toLowerCase()).color(color);
        }

        public String getGuide(MessageManager msg) {
            if (type == Type.SERVER)
                return null;
            String key = "modifier_" + id.toLowerCase() + "_guide";
            String guide = msg.getRaw(key);
            if (guide.startsWith("Missing:")) {
                return msg.getRaw("modifier_generic_guide");
            }
            return guide;
        }
    }

    private static final List<Modifier> MODIFIERS = new ArrayList<>();

    static {
        // SERVER modifiers
        MODIFIERS.add(new Modifier("DARKNESS", Type.SERVER, Material.POTION));
        MODIFIERS.add(new Modifier("SPEED_TIME", Type.SERVER, Material.CLOCK));
        MODIFIERS.add(new Modifier("DOUBLE_ITEM", Type.SERVER, Material.CHEST));
        MODIFIERS.add(new Modifier("ALWAYS_NIGHT", Type.SERVER, Material.COAL_BLOCK));
        MODIFIERS.add(new Modifier("NO_REGEN", Type.SERVER, Material.GOLDEN_APPLE));
        MODIFIERS.add(new Modifier("FIVE_HEARTS", Type.SERVER, Material.RED_DYE));
        MODIFIERS.add(new Modifier("HOTBAR_ONLY", Type.SERVER, Material.STRUCTURE_VOID));
        MODIFIERS.add(new Modifier("GIANT", Type.SERVER, Material.GOLD_BLOCK));
        MODIFIERS.add(new Modifier("LILIPUT", Type.SERVER, Material.DIRT_PATH));
        MODIFIERS.add(new Modifier("NO_COORDS", Type.SERVER, Material.MAP));
        MODIFIERS.add(new Modifier("HYDROPHOBIA", Type.SERVER, Material.WATER_BUCKET));
        MODIFIERS.add(new Modifier("SWAP_PLAYERS", Type.SERVER, Material.ENDER_PEARL));

        // USER modifiers
        MODIFIERS.add(new Modifier("LOW_FOV", Type.USER, Material.SPYGLASS));
        MODIFIERS.add(new Modifier("THIRD_PERSON", Type.USER, Material.PLAYER_HEAD));
        MODIFIERS.add(new Modifier("SNAIL", Type.USER, Material.SLIME_BALL));
    }

    public static Modifier getRandom(boolean allowServer, boolean allowUser) {
        List<Modifier> pool = new ArrayList<>();
        for (Modifier m : MODIFIERS) {
            if (m.getType() == Type.SERVER && allowServer)
                pool.add(m);
            if (m.getType() == Type.USER && allowUser)
                pool.add(m);
        }
        if (pool.isEmpty())
            return null;
        return pool.get(new Random().nextInt(pool.size()));
    }

    public static Modifier getById(String id) {
        for (Modifier m : MODIFIERS) {
            if (m.getId().equals(id))
                return m;
        }
        return null;
    }
}
