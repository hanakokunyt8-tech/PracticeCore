package dev.practice.core;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public class Settings {
    private final PracticeCore pl;
    private final File file;
    private final YamlConfiguration yml;

    public Settings(PracticeCore pl) {
        this.pl = pl;
        pl.getDataFolder().mkdirs();
        file = new File(pl.getDataFolder(), "settings.yml");
        yml = YamlConfiguration.loadConfiguration(file);
    }

    public boolean get(UUID u, String key, boolean def) {
        return yml.getBoolean(u + "." + key, def);
    }

    public boolean toggle(UUID u, String key) {
        boolean v = !get(u, key, true);
        yml.set(u + "." + key, v);
        try {
            yml.save(file);
        } catch (IOException e) {
            pl.getLogger().warning("Could not save settings: " + e.getMessage());
        }
        return v;
    }
}
