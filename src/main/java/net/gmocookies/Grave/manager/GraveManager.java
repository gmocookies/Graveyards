package net.gmocookies.Grave.manager;

import net.gmocookies.Grave.Grave;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class GraveManager {

    private final Grave plugin;
    private final Set<Location> activeGraves;
    private final Map<Location, GraveData> graveDataMap;
    private final File dataFile;
    private FileConfiguration dataConfig;

    public static class GraveData {
        private final Location location;
        private final UUID owner;
        private final long timestamp;

        public GraveData(Location location, UUID owner, long timestamp) {
            this.location = location;
            this.owner = owner;
            this.timestamp = timestamp;
        }

        public Location getLocation() {
            return location;
        }

        public UUID getOwner() {
            return owner;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }

    public GraveManager(Grave plugin) {
        this.plugin = plugin;
        this.activeGraves = new HashSet<>();
        this.graveDataMap = new HashMap<>();
        this.dataFile = new File(plugin.getDataFolder(), "graves.yml");
        loadGraves();
    }

    public void loadGraves() {
        if (!dataFile.exists()) {
            plugin.saveResource("graves.yml", false);
        }
        
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        activeGraves.clear();
        graveDataMap.clear();
        
        List<?> gravesList = dataConfig.getList("graves");
        if (gravesList != null) {
            for (Object obj : gravesList) {
                if (obj instanceof Map<?, ?> map) {
                    Location loc = (Location) map.get("location");
                    String ownerStr = (String) map.get("owner");
                    Number timestampNum = (Number) map.get("timestamp");
                    if (loc != null && ownerStr != null && timestampNum != null) {
                        UUID owner = UUID.fromString(ownerStr);
                        long timestamp = timestampNum.longValue();
                        activeGraves.add(loc);
                        graveDataMap.put(loc, new GraveData(loc, owner, timestamp));
                    }
                }
            }
        } else {
            List<?> locations = dataConfig.getList("active-graves");
            if (locations != null) {
                for (Object obj : locations) {
                    if (obj instanceof Location) {
                        activeGraves.add((Location) obj);
                    }
                }
            }
        }
    }

    public void saveGraves() {
        graveDataMap.keySet().removeIf(loc -> !activeGraves.contains(loc));
        
        List<Map<String, Object>> serializedGraves = new ArrayList<>();
        for (GraveData data : graveDataMap.values()) {
            Map<String, Object> map = new HashMap<>();
            map.put("location", data.getLocation());
            map.put("owner", data.getOwner().toString());
            map.put("timestamp", data.getTimestamp());
            serializedGraves.add(map);
        }
        
        dataConfig.set("graves", serializedGraves);
        dataConfig.set("active-graves", null);
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Could not save graves.yml!");
        }
    }

    public void addGrave(Location location, UUID owner, long timestamp) {
        activeGraves.add(location);
        graveDataMap.put(location, new GraveData(location, owner, timestamp));
        saveGraves();
    }

    public void removeGrave(Location location) {
        activeGraves.remove(location);
        graveDataMap.remove(location);
        saveGraves();
    }

    public Set<Location> getActiveGraves() {
        return activeGraves;
    }

    public Location getLastGrave(UUID playerUuid) {
        GraveData latest = null;
        for (GraveData data : graveDataMap.values()) {
            if (data.getOwner().equals(playerUuid)) {
                if (latest == null || data.getTimestamp() > latest.getTimestamp()) {
                    latest = data;
                }
            }
        }
        return latest != null ? latest.getLocation() : null;
    }
}
