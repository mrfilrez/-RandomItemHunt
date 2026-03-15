package me.mrfilrez.randomitem;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class MessageManager {
    private final RandomItemHunt plugin;
    private final Map<String, String> messages = new HashMap<>();
    private final MiniMessage mm = MiniMessage.miniMessage();

    public MessageManager(RandomItemHunt plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        String lang = plugin.getConfig().getString("language", "RU").toLowerCase();
        messages.clear();

        // Load internal defaults
        loadFromResource("messages_" + lang + ".yml");

        // Overwrite with external if exists
        File external = new File(plugin.getDataFolder(), "messages_" + lang + ".yml");
        if (external.exists()) {
            YamlConfiguration externalConfig = YamlConfiguration.loadConfiguration(external);
            for (String key : externalConfig.getKeys(true)) {
                if (externalConfig.isString(key)) {
                    messages.put(key, externalConfig.getString(key));
                }
            }
        }
    }

    private void loadFromResource(String resourcePath) {
        try (InputStreamReader reader = new InputStreamReader(plugin.getResource(resourcePath))) {
            YamlConfiguration defConfig = YamlConfiguration.loadConfiguration(reader);
            for (String key : defConfig.getKeys(true)) {
                if (defConfig.isString(key)) {
                    messages.put(key, defConfig.getString(key));
                }
            }
        } catch (Exception ignored) {
        }
    }

    public String getRaw(String key) {
        return messages.getOrDefault(key, "Missing: " + key);
    }

    public Component get(String key) {
        return mm.deserialize(getRaw(key));
    }

    public Component get(String key, String... placeholders) {
        String msg = getRaw(key);
        for (int i = 0; i < placeholders.length; i += 2) {
            msg = msg.replace("<" + placeholders[i] + ">", placeholders[i + 1]);
        }
        return mm.deserialize(msg);
    }
}
