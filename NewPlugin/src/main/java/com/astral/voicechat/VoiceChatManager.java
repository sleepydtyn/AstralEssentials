package com.astral.voicechat;

import com.astral.AstralEssentials;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public class VoiceChatManager implements CommandExecutor, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Set<UUID> mutedPlayers = new HashSet<>();
    private final Set<UUID> allowedSpeakers = new HashSet<>();
    private final Set<UUID> disabledMessages = new HashSet<>();
    
    public VoiceChatManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("disablemsg")) {
            return handleDisableMsg(sender, args);
        }
        
        if (!sender.hasPermission("astral.voice")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /vcmute <mute|unmute|allowspeak> <player>");
            return true;
        }
        
        String action = args[0].toLowerCase();
        Player target = Bukkit.getPlayer(args[1]);
        
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }
        
        switch (action) {
            case "mute":
                mutedPlayers.add(target.getUniqueId());
                sender.sendMessage(ChatColor.GREEN + "✓ Muted " + target.getName() + "'s voice chat");
                target.sendMessage(ChatColor.RED + "⚠ You have been muted in voice chat");
                break;
            case "unmute":
                mutedPlayers.remove(target.getUniqueId());
                sender.sendMessage(ChatColor.GREEN + "✓ Unmuted " + target.getName());
                target.sendMessage(ChatColor.GREEN + "✓ You can now speak in voice chat");
                break;
            case "allowspeak":
                allowedSpeakers.add(target.getUniqueId());
                sender.sendMessage(ChatColor.GREEN + "✓ Granted speak permission to " + target.getName());
                target.sendMessage(ChatColor.GREEN + "✓ You have been granted speak permission");
                break;
            default:
                sender.sendMessage(ChatColor.RED + "Usage: /vcmute <mute|unmute|allowspeak> <player>");
        }
        
        return true;
    }
    
    private boolean handleDisableMsg(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.voice")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length > 0) {
            // Toggle for specific player
            Player target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Player not found.");
                return true;
            }
            
            if (disabledMessages.contains(target.getUniqueId())) {
                disabledMessages.remove(target.getUniqueId());
                target.sendMessage(ChatColor.GREEN + "✓ Private messages enabled");
                sender.sendMessage(ChatColor.GREEN + "✓ Enabled PMs for " + target.getName());
            } else {
                disabledMessages.add(target.getUniqueId());
                target.sendMessage(ChatColor.RED + "⚠ Private messages disabled");
                sender.sendMessage(ChatColor.GREEN + "✓ Disabled PMs for " + target.getName());
            }
        } else {
            // Toggle for self
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.RED + "Console must specify a player");
                return true;
            }
            
            Player player = (Player) sender;
            if (disabledMessages.contains(player.getUniqueId())) {
                disabledMessages.remove(player.getUniqueId());
                player.sendMessage(ChatColor.GREEN + "✓ Private messages enabled");
            } else {
                disabledMessages.add(player.getUniqueId());
                player.sendMessage(ChatColor.RED + "⚠ Private messages disabled");
            }
        }
        
        return true;
    }
    
    public boolean isMuted(Player player) {
        return mutedPlayers.contains(player.getUniqueId());
    }
    
    public boolean canSpeak(Player player) {
        return !mutedPlayers.contains(player.getUniqueId()) || allowedSpeakers.contains(player.getUniqueId());
    }
    
    public boolean hasMessagesDisabled(Player player) {
        return disabledMessages.contains(player.getUniqueId());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("vcmute")) {
            if (args.length == 1) {
                return Arrays.asList("mute", "unmute", "allowspeak");
            }
            if (args.length == 2) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        if (command.getName().equalsIgnoreCase("disablemsg")) {
            if (args.length == 1) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        return Arrays.asList();
    }
}
