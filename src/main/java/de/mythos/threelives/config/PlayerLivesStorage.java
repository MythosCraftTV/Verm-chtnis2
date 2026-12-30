package de.mythos.threelives.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class PlayerLivesStorage {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path STORAGE_PATH = FabricLoader.getInstance().getConfigDir().resolve("three_lives.json");
    private static final Type MAP_TYPE = new TypeToken>() {}.getType();

    private final Map<UUID, Integer> livesByUuid = new HashMap<>();

    public void load() {
        livesByUuid.clear();
        if (!Files.exists(STORAGE_PATH)) {
            save();
            return;
        }
        try {
            Map<String, Integer> raw = GSON.fromJson(Files.readString(STORAGE_PATH), MAP_TYPE);
            if (raw != null) {
                for (Map.Entry<String, Integer> entry : raw.entrySet()) {
                    livesByUuid.put(UUID.fromString(entry.getKey()), entry.getValue());
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void save() {
        Map<String, Integer> raw = new HashMap<>();
        for (Map.Entry<UUID, Integer> entry : livesByUuid.entrySet()) {
            raw.put(entry.getKey().toString(), entry.getValue());
        }
        try {
            Files.createDirectories(STORAGE_PATH.getParent());
            Files.writeString(STORAGE_PATH, GSON.toJson(raw));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public boolean hasPlayer(UUID uuid) {
        return livesByUuid.containsKey(uuid);
    }

    public int getLives(UUID uuid, int defaultLives) {
        return livesByUuid.getOrDefault(uuid, defaultLives);
    }

    public void setLives(UUID uuid, int lives) {
        livesByUuid.put(uuid, Math.max(0, lives));
        save();
    }
}
