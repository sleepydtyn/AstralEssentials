package com.astral.admin;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.*;

public class AdminManager implements CommandExecutor, Listener, TabCompleter {

    private final AstralEssentials plugin;
    private final Set<UUID> vanishedPlayers = new HashSet<>();
    private final Set<UUID> serverLocked = new HashSet<>(); // Players allowed during lock
    private boolean serverLockEnabled = false;
    private boolean globalBuild = true;
    private boolean globalBreak = true;

    // Autoclear feature
    private boolean autoClearEnabled = false;
    private int autoClearTaskId = -1;

    public AdminManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();

        switch (cmd) {
            case "vanish":
                return handleVanish(sender);
            case "serverlock":
                return handleServerLock(sender, args);
            case "build":
                return handleBuild(sender, args);
            case "break":
                return handleBreak(sender, args);
            case "broadcast":
                return handleBroadcast(sender, args);
            case "autoclear":
                return handleAutoClear(sender, args);
            default:
                return false;
        }
    }
    
    private boolean handleVanish(CommandSender sender) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        UUID id = player.getUniqueId();
        
        if (vanishedPlayers.contains(id)) {
            vanishedPlayers.remove(id);
            player.setInvisible(false);
            player.setSilent(false);
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.showPlayer(plugin, player);
            }
            Bukkit.broadcastMessage(ChatColor.YELLOW + player.getName() + " joined the game");
            player.sendMessage(ChatColor.GREEN + "✓ You are no longer vanished");
        } else {
            vanishedPlayers.add(id);
            player.setInvisible(true);
            player.setSilent(true);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!p.hasPermission("scripted.admin")) {
                    p.hidePlayer(plugin, player);
                }
            }
            Bukkit.broadcastMessage(ChatColor.YELLOW + player.getName() + " left the game");
            player.sendMessage(ChatColor.GREEN + "✓ You are now vanished");
        }
        
        return true;
    }
    
    private boolean handleServerLock(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /serverlock <on|off>");
            return true;
        }
        
        String state = args[0].toLowerCase();
        
        if (state.equals("on")) {
            serverLockEnabled = true;
            serverLocked.clear();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isOp()) {
                    serverLocked.add(p.getUniqueId());
                }
            }
            Bukkit.broadcastMessage(ChatColor.RED + "⚠ Server locked! Only operators can join.");
        } else if (state.equals("off")) {
            serverLockEnabled = false;
            Bukkit.broadcastMessage(ChatColor.GREEN + "✓ Server unlocked! All players can join.");
        }
        
        return true;
    }
    
    private boolean handleBuild(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /build <on|off>");
            return true;
        }
        
        String state = args[0].toLowerCase();
        globalBuild = state.equals("on");
        
        Bukkit.broadcastMessage(globalBuild ? 
            ChatColor.GREEN + "✓ Building enabled for all players" : 
            ChatColor.RED + "⚠ Building disabled for non-operators");
        
        return true;
    }
    
    private boolean handleBreak(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /break <on|off>");
            return true;
        }
        
        String state = args[0].toLowerCase();
        globalBreak = state.equals("on");
        
        Bukkit.broadcastMessage(globalBreak ? 
            ChatColor.GREEN + "✓ Breaking enabled for all players" : 
            ChatColor.RED + "⚠ Breaking disabled for non-operators");
        
        return true;
    }
    
    private boolean handleBroadcast(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /broadcast <message>");
            return true;
        }
        
        String message = String.join(" ", args);
        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.GOLD + "[" + ChatColor.YELLOW + "BROADCAST" + ChatColor.GOLD + "] " + ChatColor.WHITE + message);
        Bukkit.broadcastMessage("");
        
        return true;
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        // Hide vanished players from new player
        for (UUID vanishedId : vanishedPlayers) {
            Player vanished = Bukkit.getPlayer(vanishedId);
            if (vanished != null && !player.hasPermission("scripted.admin")) {
                player.hidePlayer(plugin, vanished);
            }
        }
        
        // Server lock check
        if (serverLockEnabled && !player.isOp()) {
            player.kickPlayer(ChatColor.RED + "Server is currently locked. Try again later.");
        }
    }
    
    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!globalBuild && !event.getPlayer().hasPermission("scripted.admin")) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(ChatColor.RED + "Building is currently disabled.");
        }
    }
    
    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (!globalBreak && !event.getPlayer().hasPermission("scripted.admin")) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(ChatColor.RED + "Breaking is currently disabled.");
        }
    }
    
    public boolean isVanished(Player player) {
        return vanishedPlayers.contains(player.getUniqueId());
    }

    private boolean handleAutoClear(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /autoclear <on|off>");
            sender.sendMessage(ChatColor.GRAY + "Current: " + (autoClearEnabled ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
            return true;
        }

        String state = args[0].toLowerCase();
        if (state.equals("on")) {
            if (autoClearEnabled) {
                sender.sendMessage(ChatColor.YELLOW + "Autoclear is already enabled.");
                return true;
            }
            autoClearEnabled = true;
            autoClearTaskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (!player.isOp()) {
                        player.getInventory().clear();
                        player.getEnderChest().clear();
                        player.sendMessage(ChatColor.RED + "Your inventory and ender chest have been cleared.");
                    }
                }
            }, 1200L, 1200L); // Every 60 seconds (20 ticks * 60)
            sender.sendMessage(ChatColor.GREEN + "✓ Autoclear enabled! Non-op inventories will be cleared every 60 seconds.");
        } else if (state.equals("off")) {
            if (!autoClearEnabled) {
                sender.sendMessage(ChatColor.YELLOW + "Autoclear is already disabled.");
                return true;
            }
            autoClearEnabled = false;
            if (autoClearTaskId != -1) {
                Bukkit.getScheduler().cancelTask(autoClearTaskId);
                autoClearTaskId = -1;
            }
            sender.sendMessage(ChatColor.GREEN + "✓ Autoclear disabled.");
        } else {
            sender.sendMessage(ChatColor.RED + "Usage: /autoclear <on|off>");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("serverlock") ||
            command.getName().equalsIgnoreCase("build") ||
            command.getName().equalsIgnoreCase("break") ||
            command.getName().equalsIgnoreCase("autoclear")) {
            if (args.length == 1) {
                return Arrays.asList("on", "off");
            }
        }
        return Arrays.asList();
    }
}
