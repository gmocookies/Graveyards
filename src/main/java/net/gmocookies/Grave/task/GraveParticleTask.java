package net.gmocookies.Grave.task;

import net.gmocookies.Grave.Grave;
import net.gmocookies.Grave.util.SerializationUtil;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.IOException;
import java.util.Iterator;
import java.util.Set;

public class GraveParticleTask extends BukkitRunnable {

    private final Grave plugin;
    private final NamespacedKey itemsKey;
    private final NamespacedKey timestampKey;
    private final NamespacedKey displayIdKey;
    private final NamespacedKey ownerNameKey;
    private final NamespacedKey deathTimeStrKey;

    public GraveParticleTask(Grave plugin) {
        this.plugin = plugin;
        this.itemsKey = new NamespacedKey(plugin, "grave_items");
        this.timestampKey = new NamespacedKey(plugin, "grave_timestamp");
        this.displayIdKey = new NamespacedKey(plugin, "grave_display_id");
        this.ownerNameKey = new NamespacedKey(plugin, "grave_owner_name");
        this.deathTimeStrKey = new NamespacedKey(plugin, "grave_death_time_str");
    }

    @Override
    public void run() {
        Set<Location> activeGraves = plugin.getGraveManager().getActiveGraves();
        long expirationSeconds = plugin.getConfig().getLong("grave-expiration-seconds", 300);

        Iterator<Location> iterator = activeGraves.iterator();
        while (iterator.hasNext()) {
            Location loc = iterator.next();

            if (!loc.isWorldLoaded() || !loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
                continue;
            }

            Block block = loc.getBlock();
            
            if (block.getType() != Material.SKELETON_SKULL) {
                iterator.remove();
                plugin.getGraveManager().saveGraves();
                continue;
            }

            if (block.getState() instanceof TileState tileState) {
                PersistentDataContainer pdc = tileState.getPersistentDataContainer();
                
                if (pdc.has(displayIdKey, PersistentDataType.STRING)) {
                    String uuidStr = pdc.get(displayIdKey, PersistentDataType.STRING);
                    org.bukkit.entity.Entity entity = org.bukkit.Bukkit.getEntity(java.util.UUID.fromString(uuidStr));
                    if (entity instanceof org.bukkit.entity.TextDisplay display) {
                        String ownerName = pdc.getOrDefault(ownerNameKey, PersistentDataType.STRING, "Unknown");
                        String deathTimeStr = pdc.getOrDefault(deathTimeStrKey, PersistentDataType.STRING, "Unknown");
                        
                        String text = "§e" + ownerName + "'s Grave\n§7Time of Death: " + deathTimeStr;
                        if (expirationSeconds > 0 && pdc.has(timestampKey, PersistentDataType.LONG)) {
                            long timestamp = pdc.get(timestampKey, PersistentDataType.LONG);
                            long currentSeconds = System.currentTimeMillis() / 1000;
                            long remaining = expirationSeconds - (currentSeconds - timestamp);
                            if (remaining > 0) {
                                long m = remaining / 60;
                                long s = remaining % 60;
                                text += "\n§cExpires in: " + m + "m " + s + "s";
                            } else {
                                text += "\n§cExpired";
                            }
                        }
                        display.setText(text);
                    }
                }

                if (expirationSeconds > 0 && pdc.has(timestampKey, PersistentDataType.LONG)) {
                    long timestamp = pdc.get(timestampKey, PersistentDataType.LONG);
                    long currentSeconds = System.currentTimeMillis() / 1000;
                    
                    if (currentSeconds - timestamp >= expirationSeconds) {
                        if (pdc.has(itemsKey, PersistentDataType.STRING)) {
                            try {
                                ItemStack[] items = SerializationUtil.itemStackArrayFromBase64(pdc.get(itemsKey, PersistentDataType.STRING));
                                for (ItemStack item : items) {
                                    if (item != null && item.getType() != Material.AIR) {
                                        loc.getWorld().dropItemNaturally(loc, item);
                                    }
                                }
                            } catch (IOException e) {
                                plugin.getLogger().severe("Failed to deserialize items for expired grave!");
                            }
                        }
                        
                        if (pdc.has(displayIdKey, PersistentDataType.STRING)) {
                            String uuidStr = pdc.get(displayIdKey, PersistentDataType.STRING);
                            org.bukkit.entity.Entity entity = org.bukkit.Bukkit.getEntity(java.util.UUID.fromString(uuidStr));
                            if (entity != null) entity.remove();
                        }
                        
                        block.setType(Material.AIR);
                        iterator.remove();
                        plugin.getGraveManager().saveGraves();
                        continue;
                    }
                }

                Location center = loc.clone().add(0.5, 0.5, 0.5);
                loc.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, center, 3, 0.2, 0.2, 0.2, 0.05);
                loc.getWorld().spawnParticle(Particle.ASH, center, 10, 0.3, 0.3, 0.3, 0);
            }
        }
    }
}
