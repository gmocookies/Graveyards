package net.gmocookies.Grave.listener;

import net.gmocookies.Grave.Grave;
import net.gmocookies.Grave.util.SerializationUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.Display.Billboard;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GraveListener implements Listener {

    private final Grave plugin;
    private final NamespacedKey itemsKey;
    private final NamespacedKey ownerKey;
    private final NamespacedKey timestampKey;

    private final NamespacedKey ownerNameKey;
    private final NamespacedKey deathTimeStrKey;
    private final NamespacedKey displayIdKey;

    private final Map<UUID, Location> openGraves = new HashMap<>();

    public GraveListener(Grave plugin) {
        this.plugin = plugin;
        this.itemsKey = new NamespacedKey(plugin, "grave_items");
        this.ownerKey = new NamespacedKey(plugin, "grave_owner");
        this.timestampKey = new NamespacedKey(plugin, "grave_timestamp");
        this.ownerNameKey = new NamespacedKey(plugin, "grave_owner_name");
        this.deathTimeStrKey = new NamespacedKey(plugin, "grave_death_time_str");
        this.displayIdKey = new NamespacedKey(plugin, "grave_display_id");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (event.getKeepInventory()) return;
        
        List<ItemStack> drops = event.getDrops();
        if (drops.isEmpty()) return;

        Player player = event.getEntity();
        Location deathLoc = player.getLocation();
        
        Block graveBlock = deathLoc.getBlock();
        if (graveBlock.getType() != Material.AIR && graveBlock.getType() != Material.WATER && graveBlock.getType() != Material.LAVA) {
            graveBlock = deathLoc.getWorld().getHighestBlockAt(deathLoc).getLocation().add(0, 1, 0).getBlock();
        }

        graveBlock.setType(Material.SKELETON_SKULL);
        
        if (graveBlock.getState() instanceof TileState tileState) {
            PersistentDataContainer pdc = tileState.getPersistentDataContainer();
            
            ItemStack[] itemsArray = drops.toArray(new ItemStack[0]);
            String base64Items = SerializationUtil.itemStackArrayToBase64(itemsArray);
            
            String deathTimeStr = new SimpleDateFormat("HH:mm:ss").format(new Date());

            pdc.set(itemsKey, PersistentDataType.STRING, base64Items);
            pdc.set(ownerKey, PersistentDataType.STRING, player.getUniqueId().toString());
            pdc.set(timestampKey, PersistentDataType.LONG, System.currentTimeMillis() / 1000);
            pdc.set(ownerNameKey, PersistentDataType.STRING, player.getName());
            pdc.set(deathTimeStrKey, PersistentDataType.STRING, deathTimeStr);
            
            Location displayLoc = graveBlock.getLocation().clone().add(0.5, 1.2, 0.5);
            TextDisplay display = graveBlock.getWorld().spawn(displayLoc, TextDisplay.class, entity -> {
                entity.setBillboard(Billboard.CENTER);
                entity.setText("§e" + player.getName() + "'s Grave\n§7Time of Death: " + deathTimeStr);
            });
            pdc.set(displayIdKey, PersistentDataType.STRING, display.getUniqueId().toString());
            
            tileState.update();
            
            event.getDrops().clear();
            
            plugin.getGraveManager().addGrave(graveBlock.getLocation(), player.getUniqueId(), System.currentTimeMillis() / 1000);
            
            player.sendMessage("§cYou died! A grave was placed at: " + 
                graveBlock.getX() + ", " + graveBlock.getY() + ", " + graveBlock.getZ());
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.SKELETON_SKULL) return;
        
        if (block.getState() instanceof TileState tileState) {
            PersistentDataContainer pdc = tileState.getPersistentDataContainer();
            if (pdc.has(itemsKey, PersistentDataType.STRING)) {
                event.setCancelled(true);
                
                if (plugin.getConfig().getBoolean("only-owner-can-open", true)) {
                    String ownerUUIDStr = pdc.get(ownerKey, PersistentDataType.STRING);
                    Player player = event.getPlayer();
                    if (ownerUUIDStr != null && !ownerUUIDStr.equals(player.getUniqueId().toString())) {
                        player.sendMessage("§cYou cannot open someone else's grave!");
                        return;
                    }
                }
                
                try {
                    String base64 = pdc.get(itemsKey, PersistentDataType.STRING);
                    ItemStack[] items = SerializationUtil.itemStackArrayFromBase64(base64);
                    
                    Inventory gui = Bukkit.createInventory(null, 54, "§8Grave");
                    for (int i = 0; i < items.length && i < 54; i++) {
                        if (items[i] != null) {
                            gui.setItem(i, items[i]);
                        }
                    }
                    
                    Player player = event.getPlayer();
                    player.openInventory(gui);
                    player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 1.0f, 1.0f);
                    
                    openGraves.put(player.getUniqueId(), block.getLocation());
                    
                } catch (IOException e) {
                    event.getPlayer().sendMessage("§cFailed to open grave! Data is corrupted.");
                    plugin.getLogger().severe("Failed to open grave at " + block.getLocation());
                }
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        Player player = (Player) event.getPlayer();
        UUID uuid = player.getUniqueId();
        
        if (openGraves.containsKey(uuid)) {
            Location loc = openGraves.remove(uuid);
            Block block = loc.getBlock();
            
            if (block.getType() == Material.SKELETON_SKULL && block.getState() instanceof TileState tileState) {
                Inventory inv = event.getInventory();
                List<ItemStack> remainingItems = new ArrayList<>();
                
                for (ItemStack item : inv.getContents()) {
                    if (item != null && item.getType() != Material.AIR) {
                        remainingItems.add(item);
                    }
                }
                
                if (remainingItems.isEmpty()) {
                    if (tileState.getPersistentDataContainer().has(displayIdKey, PersistentDataType.STRING)) {
                        String uuidStr = tileState.getPersistentDataContainer().get(displayIdKey, PersistentDataType.STRING);
                        org.bukkit.entity.Entity entity = Bukkit.getEntity(UUID.fromString(uuidStr));
                        if (entity != null) entity.remove();
                    }
                    
                    block.setType(Material.AIR);
                    plugin.getGraveManager().removeGrave(loc);
                    player.playSound(loc, Sound.BLOCK_STONE_BREAK, 1.0f, 1.0f);
                } else {
                    String newBase64 = SerializationUtil.itemStackArrayToBase64(remainingItems.toArray(new ItemStack[0]));
                    PersistentDataContainer pdc = tileState.getPersistentDataContainer();
                    pdc.set(itemsKey, PersistentDataType.STRING, newBase64);
                    tileState.update();
                    player.playSound(loc, Sound.BLOCK_CHEST_CLOSE, 1.0f, 1.0f);
                }
            }
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() == Material.SKELETON_SKULL) {
            if (block.getState() instanceof TileState tileState) {
                PersistentDataContainer pdc = tileState.getPersistentDataContainer();
                if (pdc.has(itemsKey, PersistentDataType.STRING)) {
                    if (plugin.getConfig().getBoolean("only-owner-can-open", true)) {
                        String ownerUUIDStr = pdc.get(ownerKey, PersistentDataType.STRING);
                        Player player = event.getPlayer();
                        if (ownerUUIDStr != null && !ownerUUIDStr.equals(player.getUniqueId().toString())) {
                            player.sendMessage("§cYou cannot break someone else's grave!");
                            event.setCancelled(true);
                            return;
                        }
                    }
                    try {
                        String base64 = pdc.get(itemsKey, PersistentDataType.STRING);
                        ItemStack[] items = SerializationUtil.itemStackArrayFromBase64(base64);
                        for (ItemStack item : items) {
                            if (item != null && item.getType() != Material.AIR) {
                                block.getWorld().dropItemNaturally(block.getLocation(), item);
                            }
                        }
                    } catch (IOException e) {
                        plugin.getLogger().severe("Failed to drop items from broken grave!");
                    }
                    
                    if (pdc.has(displayIdKey, PersistentDataType.STRING)) {
                        String uuidStr = pdc.get(displayIdKey, PersistentDataType.STRING);
                        org.bukkit.entity.Entity entity = Bukkit.getEntity(UUID.fromString(uuidStr));
                        if (entity != null) entity.remove();
                    }
                    
                    plugin.getGraveManager().removeGrave(block.getLocation());
                    event.setDropItems(false);
                }
            }
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getView().getTitle().equals("§8Grave")) {
            Inventory clickedInventory = event.getClickedInventory();
            
            if (event.getClick().isShiftClick() && clickedInventory != null && clickedInventory.equals(event.getView().getBottomInventory())) {
                event.setCancelled(true);
                return;
            }
            
            if (clickedInventory != null && clickedInventory.equals(event.getView().getTopInventory())) {
                ItemStack cursor = event.getCursor();
                if (cursor != null && cursor.getType() != Material.AIR) {
                    switch (event.getAction()) {
                        case PLACE_ALL:
                        case PLACE_SOME:
                        case PLACE_ONE:
                        case SWAP_WITH_CURSOR:
                            event.setCancelled(true);
                            break;
                        default:
                            break;
                    }
                }
            }
        }
    }
}
