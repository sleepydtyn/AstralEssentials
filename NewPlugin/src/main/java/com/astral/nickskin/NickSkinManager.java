package com.astral.nickskin;

import com.astral.AstralEssentials;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.profile.PlayerProfile;

import java.net.URL;
import java.util.*;
import java.util.stream.Collectors;

public class NickSkinManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Map<UUID, String> originalNames = new HashMap<>();
    private final Map<UUID, String> nickedNames = new HashMap<>();
    private final Map<UUID, String> skinOwners = new HashMap<>();
    private final Random random = new Random();
    private final String[] randomNames = {
        "Steve", "Alex", "Notch", "Herobrine", "Dream", "Technoblade", "TommyInnit",
        "WilburSoot", "Philza", "Fruitberries", "Illumina", "TapL", "Wisp", "Fundy",
        "Ranboo", "Tubbo", "CaptainSparklez", "Syndicate", "Purpled", "Skeppy"
    };
    
    public NickSkinManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("nick")) {
            return handleNickCommand(sender, args);
        } else if (command.getName().equalsIgnoreCase("skin")) {
            return handleSkinCommand(sender, args);
        }
        return false;
    }
    
    private boolean handleNickCommand(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.nick")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player) && args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Console usage: /nick <player> <action>");
            return true;
        }
        
        Player target = (Player) sender;
        
        if (args.length == 0) {
            sender.sendMessage(ChatColor.AQUA + "=== Nick Commands ===");
            sender.sendMessage(ChatColor.GRAY + "/nick random - Random username + matching skin");
            sender.sendMessage(ChatColor.GRAY + "/nick skin - Copy any player's skin");
            sender.sendMessage(ChatColor.GRAY + "/nick off - Restore original identity");
            return true;
        }
        
        switch (args[0].toLowerCase()) {
            case "random":
                String randomName = randomNames[random.nextInt(randomNames.length)] + random.nextInt(9999);
                setNickname(target, randomName);
                setSkinFromName(target, randomName);
                target.sendMessage(ChatColor.GREEN + "✓ Random identity assigned: " + ChatColor.WHITE + randomName);
                break;
            case "skin":
                if (args.length > 1) {
                    setSkinFromName(target, args[1]);
                    target.sendMessage(ChatColor.GREEN + "✓ Skin copied from: " + ChatColor.WHITE + args[1]);
                } else {
                    target.sendMessage(ChatColor.RED + "Usage: /nick skin <player>");
                }
                break;
            case "off":
                restoreIdentity(target);
                target.sendMessage(ChatColor.GREEN + "✓ Identity restored.");
                break;
            default:
                // Set custom nick
                String customNick = String.join(" ", args);
                setNickname(target, customNick);
                target.sendMessage(ChatColor.GREEN + "✓ Nickname set to: " + ChatColor.WHITE + customNick);
        }
        
        return true;
    }
    
    private boolean handleSkinCommand(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.skin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /skin <player> [skinname]");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }
        
        String skinName = args.length > 1 ? args[1] : args[0];
        setSkinFromName(target, skinName);
        sender.sendMessage(ChatColor.GREEN + "✓ Applied skin to " + target.getName());
        return true;
    }
    
    private void setNickname(Player player, String nickname) {
        if (!originalNames.containsKey(player.getUniqueId())) {
            originalNames.put(player.getUniqueId(), player.getName());
        }
        nickedNames.put(player.getUniqueId(), nickname);
        
        // Update display name
        player.setDisplayName(nickname);
        player.setPlayerListName(nickname);
        
        // Broadcast name change
        Bukkit.broadcastMessage(ChatColor.YELLOW + nickname + " joined the game");
    }
    
    private void setSkinFromName(Player player, String skinName) {
        skinOwners.put(player.getUniqueId(), skinName);
        
        // Apply skin using PlayerProfile
        try {
            PlayerProfile profile = player.getPlayerProfile();
            profile.setName(skinName);
            player.setPlayerProfile(profile);
        } catch (Exception e) {
            // Fallback - skins may require external API
            player.sendMessage(ChatColor.YELLOW + "⚠ Skin application attempted (may require restart)");
        }
    }
    
    private void restoreIdentity(Player player) {
        String original = originalNames.get(player.getUniqueId());
        if (original != null) {
            player.setDisplayName(original);
            player.setPlayerListName(original);
        }
        
        nickedNames.remove(player.getUniqueId());
        skinOwners.remove(player.getUniqueId());
        
        // Restore original skin
        try {
            PlayerProfile profile = player.getPlayerProfile();
            profile.setName(player.getName());
            player.setPlayerProfile(profile);
        } catch (Exception e) {
            // Ignore
        }
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        // Restore nicked name if they were nicked before
        String nick = nickedNames.get(player.getUniqueId());
        if (nick != null) {
            player.setDisplayName(nick);
            player.setPlayerListName(nick);
        }
    }
    
    public String getNickname(Player player) {
        return nickedNames.getOrDefault(player.getUniqueId(), player.getName());
    }
    
    public boolean isNicked(Player player) {
        return nickedNames.containsKey(player.getUniqueId());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("nick")) {
            if (args.length == 1) {
                return Arrays.asList("random", "skin", "off");
            }
        }
        if (command.getName().equalsIgnoreCase("skin")) {
            if (args.length == 1) {
                return Arrays.asList("<player>");
            }
            if (args.length == 2) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        return Arrays.asList();
    }
}
