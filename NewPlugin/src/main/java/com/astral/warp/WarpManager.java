package com.astral.warp;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public class WarpManager implements CommandExecutor, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Map<String, Location> warps = new HashMap<>();
    private final Map<String, Location> offlineLocations = new HashMap<>();
    
    public WarpManager(AstralEssentials plugin) {
        this.plugin = plugin;
        loadWarps();
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();
        
        switch (cmd) {
            case "warp":
                return handleWarp(sender, args);
            case "top":
                return handleTop(sender);
            case "worldtp":
                return handleWorldTP(sender, args);
            case "otp":
                return handleOfflineTP(sender, args);
            default:
                return false;
        }
    }
    
    private boolean handleWarp(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.warp")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            // Open warp GUI or list
            listWarps(player);
            return true;
        }
        
        String arg = args[0].toLowerCase();
        
        if (arg.equals("set") && args.length > 1) {
            if (!player.hasPermission("astral.admin")) {
                player.sendMessage(ChatColor.RED + "No permission.");
                return true;
            }
            setWarp(args[1], player.getLocation());
            player.sendMessage(ChatColor.GREEN + "✓ Created warp: " + ChatColor.YELLOW + args[1]);
            player.sendMessage(ChatColor.GRAY + "Location: " + formatLocation(player.getLocation()));
            return true;
        }
        
        if (arg.equals("delete") && args.length > 1) {
            if (!player.hasPermission("astral.admin")) {
                player.sendMessage(ChatColor.RED + "No permission.");
                return true;
            }
            warps.remove(args[1].toLowerCase());
            player.sendMessage(ChatColor.GREEN + "✓ Deleted warp: " + ChatColor.YELLOW + args[1]);
            return true;
        }
        
        // Teleport to warp
        String warpName = args[0];
        Location loc = warps.get(warpName.toLowerCase());
        if (loc == null) {
            player.sendMessage(ChatColor.RED + "Warp '" + warpName + "' not found.");
            return true;
        }
        
        player.teleport(loc);
        player.sendMessage(ChatColor.GREEN + "✓ Teleported to " + ChatColor.YELLOW + warpName);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        return true;
    }
    
    private boolean handleTop(CommandSender sender) {
        if (!sender.hasPermission("astral.warp")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        Location loc = player.getLocation();
        World world = loc.getWorld();
        
        // Find highest block
        int y = world.getMaxHeight();
        while (y > 0 && world.getBlockAt(loc.getBlockX(), y, loc.getBlockZ()).getType() == Material.AIR) {
            y--;
        }
        
        Location top = new Location(world, loc.getX(), y + 1, loc.getZ(), loc.getYaw(), loc.getPitch());
        player.teleport(top);
        player.sendMessage(ChatColor.GREEN + "✓ Teleported to surface");
        player.sendMessage(ChatColor.GRAY + "Y: " + y);
        return true;
    }
    
    private boolean handleWorldTP(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.warp")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /worldtp <world>");
            return true;
        }
        
        Player player = (Player) sender;
        World world = Bukkit.getWorld(args[0]);
        
        if (world == null) {
            player.sendMessage(ChatColor.RED + "World '" + args[0] + "' not found.");
            return true;
        }
        
        Location spawn = world.getSpawnLocation();
        player.teleport(spawn);
        player.sendMessage(ChatColor.GREEN + "✓ Teleported to world " + ChatColor.YELLOW + args[0]);
        player.sendMessage(ChatColor.GRAY + "at coordinates " + formatLocation(spawn));
        return true;
    }
    
    private boolean handleOfflineTP(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /otp <player>");
            return true;
        }
        
        Player player = (Player) sender;
        String targetName = args[0];
        
        // Check if player is online
        Player target = Bukkit.getPlayer(targetName);
        if (target != null) {
            player.teleport(target.getLocation());
            player.sendMessage(ChatColor.GREEN + "✓ Teleported to " + targetName + " (online)");
            return true;
        }
        
        // Get offline location
        Location offlineLoc = offlineLocations.get(targetName.toLowerCase());
        if (offlineLoc == null) {
            player.sendMessage(ChatColor.RED + "No location data for " + targetName);
            return true;
        }
        
        player.teleport(offlineLoc);
        player.sendMessage(ChatColor.GREEN + "✓ Teleported to " + targetName + "'s last location");
        player.sendMessage(ChatColor.GRAY + formatLocation(offlineLoc));
        return true;
    }
    
    private void setWarp(String name, Location loc) {
        warps.put(name.toLowerCase(), loc.clone());
        saveWarps();
    }
    
    private void listWarps(Player player) {
        player.sendMessage(ChatColor.AQUA + "=== Available Warps ===");
        if (warps.isEmpty()) {
            player.sendMessage(ChatColor.GRAY + "No warps set.");
            player.sendMessage(ChatColor.GRAY + "Create one with /warp set <name>");
            return;
        }
        
        for (Map.Entry<String, Location> entry : warps.entrySet()) {
            Location loc = entry.getValue();
            player.sendMessage(ChatColor.YELLOW + "• " + entry.getKey() + ChatColor.GRAY + 
                " (" + loc.getWorld().getName() + ")");
        }
        player.sendMessage(ChatColor.GRAY + "Click any warp to teleport!");
    }
    
    private String formatLocation(Location loc) {
        return String.format("X:%.0f Y:%.0f Z:%.0f", loc.getX(), loc.getY(), loc.getZ());
    }
    
    private void saveWarps() {
        // Save to config
        for (Map.Entry<String, Location> entry : warps.entrySet()) {
            String path = "warps." + entry.getKey();
            Location loc = entry.getValue();
            plugin.getConfig().set(path + ".world", loc.getWorld().getName());
            plugin.getConfig().set(path + ".x", loc.getX());
            plugin.getConfig().set(path + ".y", loc.getY());
            plugin.getConfig().set(path + ".z", loc.getZ());
            plugin.getConfig().set(path + ".yaw", loc.getYaw());
            plugin.getConfig().set(path + ".pitch", loc.getPitch());
        }
        plugin.saveConfig();
    }
    
    private void loadWarps() {
        if (!plugin.getConfig().contains("warps")) return;
        
        for (String key : plugin.getConfig().getConfigurationSection("warps").getKeys(false)) {
            String path = "warps." + key;
            String worldName = plugin.getConfig().getString(path + ".world");
            if (worldName == null) continue;
            
            World world = Bukkit.getWorld(worldName);
            if (world == null) continue;
            
            double x = plugin.getConfig().getDouble(path + ".x");
            double y = plugin.getConfig().getDouble(path + ".y");
            double z = plugin.getConfig().getDouble(path + ".z");
            float yaw = (float) plugin.getConfig().getDouble(path + ".yaw");
            float pitch = (float) plugin.getConfig().getDouble(path + ".pitch");
            
            warps.put(key, new Location(world, x, y, z, yaw, pitch));
        }
    }
    
    public void savePlayerLocation(Player player) {
        offlineLocations.put(player.getName().toLowerCase(), player.getLocation().clone());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("warp")) {
            if (args.length == 1) {
                List<String> suggestions = new ArrayList<>(warps.keySet());
                suggestions.addAll(Arrays.asList("set", "delete"));
                return suggestions;
            }
        }
        if (command.getName().equalsIgnoreCase("worldtp")) {
            if (args.length == 1) {
                return Bukkit.getWorlds().stream().map(World::getName).collect(Collectors.toList());
            }
        }
        if (command.getName().equalsIgnoreCase("otp")) {
            if (args.length == 1) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        return Arrays.asList();
    }
}
