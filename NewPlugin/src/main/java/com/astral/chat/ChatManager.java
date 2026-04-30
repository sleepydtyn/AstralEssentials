package com.astral.chat;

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
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.*;
import java.util.stream.Collectors;

public class ChatManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private boolean chatMuted = false;
    private final Set<UUID> allowedChatters = new HashSet<>();
    private final Set<UUID> hideJoinQuit = new HashSet<>();
    
    public ChatManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();
        
        switch (cmd) {
            case "fakedeath":
                return handleFakeDeath(sender, args);
            case "fakejoin":
                return handleFakeJoin(sender, args);
            case "fakeleave":
                return handleFakeLeave(sender, args);
            case "clearchat":
                return handleClearChat(sender);
            case "chatmute":
                return handleChatMute(sender, args);
            default:
                return false;
        }
    }
    
    private boolean handleFakeDeath(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.chat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /fakedeath <victim> [killer]");
            return true;
        }
        
        String victim = args[0];
        String killer = args.length > 1 ? args[1] : null;
        
        if (killer != null) {
            Bukkit.broadcastMessage(ChatColor.YELLOW + victim + " was slain by " + killer);
        } else {
            Bukkit.broadcastMessage(ChatColor.YELLOW + victim + " died");
        }
        
        sender.sendMessage(ChatColor.GREEN + "✓ Fake death message sent!");
        if (sender instanceof Player) {
            ((Player) sender).sendMessage(ChatColor.DARK_GRAY + "[" + victim + " was slain by " + (killer != null ? killer : "something") + "]");
        }
        
        return true;
    }
    
    private boolean handleFakeJoin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.chat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /fakejoin <player>");
            return true;
        }
        
        String playerName = args[0];
        Bukkit.broadcastMessage(ChatColor.YELLOW + playerName + " joined the game");
        
        sender.sendMessage(ChatColor.GREEN + "✓ Sent fake join message for " + playerName);
        
        return true;
    }
    
    private boolean handleFakeLeave(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.chat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /fakeleave <player>");
            return true;
        }
        
        String playerName = args[0];
        Bukkit.broadcastMessage(ChatColor.YELLOW + playerName + " left the game");
        
        sender.sendMessage(ChatColor.GREEN + "✓ Sent fake leave message for " + playerName);
        
        return true;
    }
    
    private boolean handleClearChat(CommandSender sender) {
        if (!sender.hasPermission("astral.chat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        for (int i = 0; i < 100; i++) {
            Bukkit.broadcastMessage("");
        }
        
        Bukkit.broadcastMessage(ChatColor.BLUE + "Chat has been cleared by an administrator.");
        
        if (sender instanceof Player) {
            sender.sendMessage(ChatColor.GREEN + "✓ Chat cleared!");
        }
        
        return true;
    }
    
    private boolean handleChatMute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.chat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /chatmute <on|off>");
            return true;
        }
        
        String state = args[0].toLowerCase();
        
        if (state.equals("on")) {
            chatMuted = true;
            allowedChatters.clear();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.hasPermission("scripted.admin")) {
                    allowedChatters.add(p.getUniqueId());
                }
            }
            Bukkit.broadcastMessage(ChatColor.RED + "⚠ CHAT MUTED - Only staff can chat now");
        } else if (state.equals("off")) {
            chatMuted = false;
            Bukkit.broadcastMessage(ChatColor.GREEN + "✓ CHAT UNMUTED - Everyone can chat again");
        }
        
        return true;
    }
    
    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        
        if (chatMuted && !allowedChatters.contains(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "Chat is currently muted. Only staff can speak.");
        }
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (hideJoinQuit.contains(event.getPlayer().getUniqueId())) {
            event.setJoinMessage(null);
        }
        
        if (chatMuted) {
            event.getPlayer().sendMessage(ChatColor.RED + "⚠ Chat is currently muted");
        }
    }
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (hideJoinQuit.contains(event.getPlayer().getUniqueId())) {
            event.setQuitMessage(null);
        }
    }
    
    public void setHideJoinQuit(Player player, boolean hide) {
        if (hide) {
            hideJoinQuit.add(player.getUniqueId());
        } else {
            hideJoinQuit.remove(player.getUniqueId());
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("fakedeath")) {
            if (args.length == 1) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
            if (args.length == 2) {
                return Arrays.asList("<killer>");
            }
        }
        if (command.getName().equalsIgnoreCase("fakejoin") || command.getName().equalsIgnoreCase("fakeleave")) {
            if (args.length == 1) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        if (command.getName().equalsIgnoreCase("chatmute")) {
            if (args.length == 1) {
                return Arrays.asList("on", "off");
            }
        }
        return Arrays.asList();
    }
}
