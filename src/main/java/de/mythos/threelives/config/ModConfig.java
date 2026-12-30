package de.mythos.threelives.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("three_lives_config.json");

    public int startingLives = 3;
    public int combatTagSeconds = 60;
    public int downedBleedoutSeconds = 300;
    public int reviveDurationSeconds = 3;
    public float reviveHealthHalfHearts = 1.0f;
    public int maxDuelChallengesPerPlayer = 2;
    public int duelRequestTimeoutSeconds = 60;
    public int duelCooldownSeconds = 15;
    public int bountyExtraHeartDisplaySeconds = 15;
    public double voidThresholdY = -64.0;
    public boolean combatLogKillsPlayer = true;
    public String banReason = "Du hast alle deine Herzen verloren und bist damit aus dem Projekt ausgeschieden!";
    public String combatKillFormat = "{victim} wurde im Kampf von {attacker} besiegt";

    public static ModConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                ModConfig loaded = GSON.fromJson(Files.readString(CONFIG_PATH), ModConfig.class);
                if (loaded != null) {
                    return loaded;
                }
            } catch (IOException ignored) {
            }
        }
        ModConfig config = new ModConfig();
        config.save();
        return config;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
