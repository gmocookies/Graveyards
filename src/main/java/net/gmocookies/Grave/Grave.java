package net.gmocookies.Grave;

import net.gmocookies.Grave.listener.GraveListener;
import net.gmocookies.Grave.manager.GraveManager;
import net.gmocookies.Grave.task.GraveParticleTask;
import net.gmocookies.Grave.command.GraveyardsCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class Grave extends JavaPlugin {

    private GraveManager graveManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        
        graveManager = new GraveManager(this);

        getServer().getPluginManager().registerEvents(new GraveListener(this), this);

        GraveyardsCommand graveyardsCommand = new GraveyardsCommand(this);
        getCommand("graveyards").setExecutor(graveyardsCommand);
        getCommand("graveyards").setTabCompleter(graveyardsCommand);

        new GraveParticleTask(this).runTaskTimer(this, 20L, 10L);

        getLogger().info("Graveyards plugin enabled.");
    }

    @Override
    public void onDisable() {
        if (graveManager != null) {
            graveManager.saveGraves();
        }
        getLogger().info("Graveyards plugin disabled.");
    }

    public GraveManager getGraveManager() {
        return graveManager;
    }
}
