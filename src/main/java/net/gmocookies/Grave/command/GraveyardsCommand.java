package net.gmocookies.Grave.command;

import net.gmocookies.Grave.Grave;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GraveyardsCommand implements CommandExecutor, TabCompleter {

    private final Grave plugin;

    public GraveyardsCommand(Grave plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0) {
            String sub = args[0].toLowerCase();
            if (sub.equals("reload")) {
                if (!sender.isOp()) {
                    sender.sendMessage("§cYou must be OP to use this command.");
                    return true;
                }
                plugin.reloadConfig();
                sender.sendMessage("§a[Graveyards] Configuration reloaded successfully.");
                return true;
            } else if (sub.equals("locate")) {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cOnly players can use this command.");
                    return true;
                }
                Location loc = plugin.getGraveManager().getLastGrave(player.getUniqueId());
                if (loc != null) {
                    player.sendMessage("§aYour last active grave is located at: X: " + loc.getBlockX() + ", Y: " + loc.getBlockY() + ", Z: " + loc.getBlockZ() + " in " + loc.getWorld().getName() + ".");
                } else {
                    player.sendMessage("§cYou do not have any active graves.");
                }
                return true;
            }
        }
        sender.sendMessage("§cUsage: /graveyards [reload|locate]");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> completions = new ArrayList<>();
            completions.add("locate");
            if (sender.isOp()) {
                completions.add("reload");
            }
            return StringUtil.copyPartialMatches(args[0], completions, new ArrayList<>());
        }
        return Collections.emptyList();
    }
}
