package com.astral;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;

public class SECommand implements CommandExecutor, TabCompleter {
    
    private final AstralEssentials plugin;
    
    public SECommand(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        
        switch (args[0].toLowerCase()) {
            case "reload":
                plugin.reloadConfig();
                sender.sendMessage(ChatColor.GREEN + "AstralEssentials config reloaded!");
                break;
            case "version":
                sender.sendMessage(ChatColor.AQUA + "AstralEssentials v" + plugin.getDescription().getVersion());
                sender.sendMessage(ChatColor.GRAY + "Experience the way of making content on another level");
                break;
            case "npcdiag":
                if (sender instanceof Player) {
                    plugin.getNPCManager().runDiagnostic(sender);
                }
                break;
            default:
                sendHelp(sender);
        }
        
        return true;
    }
    
    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "=== ScriptedEssentials v" + plugin.getDescription().getVersion() + " ===");
        sender.sendMessage(ChatColor.GRAY + "/se reload - Reload configuration");
        sender.sendMessage(ChatColor.GRAY + "/se version - Show version info");
        sender.sendMessage(ChatColor.GRAY + "/se npcdiag - Run NPC diagnostic");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("reload", "version", "npcdiag");
        }
        return Arrays.asList();
    }
}
