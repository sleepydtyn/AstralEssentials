package com.astral.creator;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.stream.Collectors;

public class CreatorManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private boolean recordingMode = false;
    private final Map<UUID, Snapshot> deathSnapshots = new HashMap<>();
    private final Map<UUID, Snapshot> joinSnapshots = new HashMap<>();
    private final Map<UUID, ItemStack[]> inventorySnapshots = new HashMap<>();
    
    public CreatorManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();
        
        switch (cmd) {
            case "recsession":
                return handleRecSession(sender, args);
            case "sudo":
                return handleSudo(sender, args);
            case "inventory":
                return handleInventory(sender, args);
            case "gmc":
            case "gms":
            case "gma":
            case "gmsp":
                return handleGamemode(sender, cmd, args);
            default:
                return false;
        }
    }
    
    private boolean handleRecSession(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.creator")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /recsession <on|off>");
            return true;
        }
        
        String state = args[0].toLowerCase();
        
        if (state.equals("on")) {
            recordingMode = true;
            Bukkit.broadcastMessage(ChatColor.RED + "▶ RECORDING STARTED");
            Bukkit.broadcastMessage(ChatColor.GRAY + "Chat is now disabled");
            Bukkit.broadcastMessage(ChatColor.GRAY + "MOTD changed");
            
            // Save all inventories
            for (Player p : Bukkit.getOnlinePlayers()) {
                inventorySnapshots.put(p.getUniqueId(), p.getInventory().getContents().clone());
            }
            
        } else if (state.equals("off")) {
            recordingMode = false;
            Bukkit.broadcastMessage(ChatColor.GREEN + "▶ RECORDING STOPPED");
            Bukkit.broadcastMessage(ChatColor.GRAY + "Chat is now enabled");
            Bukkit.broadcastMessage(ChatColor.GRAY + "MOTD changed");
        }
        
        return true;
    }
    
    private boolean handleSudo(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /sudo <player> <command>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }
        
        String cmd = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
        
        if (cmd.startsWith("/")) {
            target.performCommand(cmd.substring(1));
        } else {
            target.chat(cmd);
        }
        
        sender.sendMessage(ChatColor.GREEN + "✓ Forced " + target.getName() + " to run: " + cmd);
        return true;
    }
    
    private boolean handleInventory(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.creator")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 2 || !args[0].equalsIgnoreCase("rollback")) {
            sender.sendMessage(ChatColor.RED + "Usage: /inventory rollback <player>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }
        
        ItemStack[] snapshot = inventorySnapshots.get(target.getUniqueId());
        if (snapshot == null) {
            sender.sendMessage(ChatColor.RED + "No inventory snapshot for " + target.getName());
            return true;
        }
        
        target.getInventory().setContents(snapshot);
        sender.sendMessage(ChatColor.GREEN + "✓ Inventory rollback for " + target.getName() + " complete!");
        target.sendMessage(ChatColor.GREEN + "✓ Your inventory has been restored");
        
        return true;
    }
    
    private boolean handleGamemode(CommandSender sender, String cmd, String[] args) {
        if (!sender.hasPermission("astral.gamemode")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        GameMode mode;
        switch (cmd) {
            case "gmc": mode = GameMode.CREATIVE; break;
            case "gms": mode = GameMode.SURVIVAL; break;
            case "gma": mode = GameMode.ADVENTURE; break;
            case "gmsp": mode = GameMode.SPECTATOR; break;
            default: return false;
        }
        
        Player target;
        if (args.length > 0) {
            target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Player not found.");
                return true;
            }
        } else if (sender instanceof Player) {
            target = (Player) sender;
        } else {
            sender.sendMessage(ChatColor.RED + "Console must specify a player");
            return true;
        }
        
        target.setGameMode(mode);
        
        if (target != sender) {
            sender.sendMessage(ChatColor.GREEN + "✓ Set " + target.getName() + " to " + mode.name().toLowerCase());
        }
        target.sendMessage(ChatColor.GREEN + "✓ Gamemode changed to " + mode.name().toLowerCase());
        
        return true;
    }
    
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (recordingMode) {
            Player player = event.getPlayer();
            // Save join snapshot
            joinSnapshots.put(player.getUniqueId(), new Snapshot(player));
            inventorySnapshots.put(player.getUniqueId(), player.getInventory().getContents().clone());
            
            // Mute chat for non-ops
            if (!player.hasPermission("scripted.admin")) {
                player.sendMessage(ChatColor.RED + "Recording in progress - Chat disabled");
            }
        }
    }
    
    @EventHandler
    public void onGamemodeChange(PlayerGameModeChangeEvent event) {
        if (recordingMode) {
            Player player = event.getPlayer();
            Bukkit.broadcastMessage(ChatColor.GRAY + player.getName() + " switched to " + event.getNewGameMode().name().toLowerCase());
        }
    }
    
    public boolean isRecordingMode() {
        return recordingMode;
    }
    
    private static class Snapshot {
        final long time;
        final int itemCount;
        final int expLevel;
        final Location location;
        
        Snapshot(Player player) {
            this.time = System.currentTimeMillis();
            this.itemCount = countItems(player);
            this.expLevel = player.getLevel();
            this.location = player.getLocation().clone();
        }
        
        private int countItems(Player player) {
            int count = 0;
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null) count += item.getAmount();
            }
            return count;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("recsession")) {
            if (args.length == 1) {
                return Arrays.asList("on", "off");
            }
        }
        if (command.getName().equalsIgnoreCase("sudo")) {
            if (args.length == 1) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        if (command.getName().equalsIgnoreCase("inventory")) {
            if (args.length == 1) {
                return Arrays.asList("rollback");
            }
            if (args.length == 2) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        if (command.getName().matches("gmc|gms|gma|gmsp")) {
            if (args.length == 1) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        return Arrays.asList();
    }
}
