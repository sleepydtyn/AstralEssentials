package com.astral.world;

import com.astral.AstralEssentials;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

public class WorldManager implements CommandExecutor, TabCompleter {

    private final AstralEssentials plugin;
    private boolean weatherLockEnabled = false;
    private boolean timeLockEnabled = false;
    private final Map<String, WorldBorderData> worldBorders = new HashMap<>();
    private BukkitRunnable lockTask;

    public WorldManager(AstralEssentials plugin) {
        this.plugin = plugin;
        loadSettings();
        startLockTask();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase()) {
            case "weatherlock":
                return handleWeatherLock(sender, args);
            case "timelock":
                return handleTimeLock(sender, args);
            case "day":
                return setTime(sender, 1000);
            case "night":
                return setTime(sender, 13000);
            case "noon":
                return setTime(sender, 6000);
            case "midnight":
                return setTime(sender, 18000);
            case "worldborder":
                return handleWorldBorder(sender, args);
            default:
                return false;
        }
    }

    private boolean handleWeatherLock(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.world")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /weatherlock <on|off> [clear|rain|storm]");
            return true;
        }

        String mode = args[0].toLowerCase();
        
        if (mode.equals("on")) {
            weatherLockEnabled = true;
            String weatherType = args.length > 1 ? args[1].toLowerCase() : "clear";
            
            for (World world : Bukkit.getWorlds()) {
                switch (weatherType) {
                    case "rain":
                    case "downfall":
                        world.setStorm(true);
                        world.setThundering(false);
                        break;
                    case "storm":
                    case "thunder":
                        world.setStorm(true);
                        world.setThundering(true);
                        break;
                    case "clear":
                    default:
                        world.setStorm(false);
                        world.setThundering(false);
                        break;
                }
            }
            
            Bukkit.broadcastMessage(ChatColor.BLUE + "[Server] " + ChatColor.WHITE + "Weather locked to " + weatherType);
            saveSettings();
        } else if (mode.equals("off")) {
            weatherLockEnabled = false;
            sender.sendMessage(ChatColor.GREEN + "✓ Weather lock disabled");
            saveSettings();
        } else {
            sender.sendMessage(ChatColor.RED + "Usage: /weatherlock <on|off> [clear|rain|storm]");
        }
        
        return true;
    }

    private boolean handleTimeLock(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.world")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /timelock <on|off> [day|night|noon|midnight|tick]");
            return true;
        }

        String mode = args[0].toLowerCase();
        
        if (mode.equals("on")) {
            timeLockEnabled = true;
            long time = 6000; // default noon
            
            if (args.length > 1) {
                switch (args[1].toLowerCase()) {
                    case "day":
                        time = 1000;
                        break;
                    case "night":
                        time = 13000;
                        break;
                    case "noon":
                        time = 6000;
                        break;
                    case "midnight":
                        time = 18000;
                        break;
                    default:
                        try {
                            time = Long.parseLong(args[1]);
                        } catch (NumberFormatException e) {
                            time = 6000;
                        }
                }
            }
            
            final long lockTime = time;
            for (World world : Bukkit.getWorlds()) {
                world.setTime(lockTime);
            }
            
            Bukkit.broadcastMessage(ChatColor.BLUE + "[Server] " + ChatColor.WHITE + "Time locked to " + lockTime);
            saveSettings();
        } else if (mode.equals("off")) {
            timeLockEnabled = false;
            sender.sendMessage(ChatColor.GREEN + "✓ Time lock disabled");
            saveSettings();
        } else {
            sender.sendMessage(ChatColor.RED + "Usage: /timelock <on|off> [day|night|noon|midnight|tick]");
        }
        
        return true;
    }

    private boolean setTime(CommandSender sender, long time) {
        if (!sender.hasPermission("astral.world")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        World world = sender instanceof Player ? ((Player) sender).getWorld() : null;
        if (world == null) {
            List<World> worlds = Bukkit.getWorlds();
            if (worlds.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "No worlds available.");
                return true;
            }
            world = worlds.get(0);
        }
        world.setTime(time);
        
        String timeName;
        switch ((int) time) {
            case 1000: timeName = "Day"; break;
            case 6000: timeName = "Noon"; break;
            case 13000: timeName = "Night"; break;
            case 18000: timeName = "Midnight"; break;
            default: timeName = "Time " + time;
        }
        
        sender.sendMessage(ChatColor.GREEN + "✓ Set time to " + timeName + " in " + world.getName());
        return true;
    }

    private boolean handleWorldBorder(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.world")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 1) {
            sendWorldBorderHelp(sender);
            return true;
        }

        String action = args[0].toLowerCase();
        World world = sender instanceof Player ? ((Player) sender).getWorld() : Bukkit.getWorlds().get(0);

        switch (action) {
            case "set":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /worldborder set <radius> [x] [z]");
                    return true;
                }
                int radius;
                try {
                    radius = Integer.parseInt(args[1]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(ChatColor.RED + "Invalid radius");
                    return true;
                }
                
                double x = args.length > 2 ? Double.parseDouble(args[2]) : world.getSpawnLocation().getX();
                double z = args.length > 3 ? Double.parseDouble(args[3]) : world.getSpawnLocation().getZ();
                
                WorldBorderData border = new WorldBorderData(x, z, radius);
                worldBorders.put(world.getName(), border);
                
                sender.sendMessage(ChatColor.GREEN + "✓ Set border for " + world.getName() + ": radius " + radius + " at " + (int)x + ", " + (int)z);
                saveSettings();
                break;
                
            case "remove":
            case "off":
                worldBorders.remove(world.getName());
                sender.sendMessage(ChatColor.GREEN + "✓ Removed border from " + world.getName());
                saveSettings();
                break;
                
            case "info":
                WorldBorderData data = worldBorders.get(world.getName());
                if (data == null) {
                    sender.sendMessage(ChatColor.YELLOW + "No border set for " + world.getName());
                } else {
                    sender.sendMessage(ChatColor.BLUE + "=== Border Info: " + world.getName() + " ===");
                    sender.sendMessage(ChatColor.YELLOW + "Center: " + ChatColor.WHITE + (int)data.centerX + ", " + (int)data.centerZ);
                    sender.sendMessage(ChatColor.YELLOW + "Radius: " + ChatColor.WHITE + data.radius);
                    sender.sendMessage(ChatColor.YELLOW + "Status: " + ChatColor.GREEN + "Active");
                }
                break;
                
            default:
                sendWorldBorderHelp(sender);
        }
        
        return true;
    }

    private void sendWorldBorderHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.BLUE + "=== World Border Commands ===");
        sender.sendMessage(ChatColor.YELLOW + "/worldborder set <radius> [x] [z]" + ChatColor.GRAY + " - Set border");
        sender.sendMessage(ChatColor.YELLOW + "/worldborder remove" + ChatColor.GRAY + " - Remove border");
        sender.sendMessage(ChatColor.YELLOW + "/worldborder info" + ChatColor.GRAY + " - Show border info");
        sender.sendMessage(ChatColor.GRAY + "Note: These are soft borders (movement restriction, not visible)");
    }

    private void startLockTask() {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (weatherLockEnabled) {
                    for (World world : Bukkit.getWorlds()) {
                        // Keep weather as is (don't let it change naturally)
                        world.setWeatherDuration(Integer.MAX_VALUE);
                    }
                }
                
                if (timeLockEnabled) {
                    for (World world : Bukkit.getWorlds()) {
                        long current = world.getTime();
                        long target = 6000; // default lock at noon
                        // Keep time roughly constant
                        if (Math.abs(current - target) > 100) {
                            world.setTime(target);
                        }
                    }
                }
                
                // Check soft world borders
                for (Player player : Bukkit.getOnlinePlayers()) {
                    WorldBorderData border = worldBorders.get(player.getWorld().getName());
                    if (border != null && !border.isInside(player.getLocation())) {
                        // Push player back
                        double dx = player.getLocation().getX() - border.centerX;
                        double dz = player.getLocation().getZ() - border.centerZ;
                        double dist = Math.sqrt(dx*dx + dz*dz);
                        
                        double pushX = border.centerX + (dx / dist) * (border.radius - 2);
                        double pushZ = border.centerZ + (dz / dist) * (border.radius - 2);
                        
                        player.teleport(player.getLocation().clone().set(pushX, player.getLocation().getY(), pushZ));
                        player.sendMessage(ChatColor.RED + "⚠ You've reached the world border!");
                        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 1.0f, 0.5f);
                    }
                }
            }
        }.runTaskTimer(plugin, 20, 20);
    }

    public void cleanup() {
        if (lockTask != null) {
            lockTask.cancel();
            lockTask = null;
        }
        saveSettings();
    }

    private void saveSettings() {
        plugin.getConfig().set("world.weatherLock", weatherLockEnabled);
        plugin.getConfig().set("world.timeLock", timeLockEnabled);
        
        for (Map.Entry<String, WorldBorderData> entry : worldBorders.entrySet()) {
            String path = "world.borders." + entry.getKey();
            plugin.getConfig().set(path + ".x", entry.getValue().centerX);
            plugin.getConfig().set(path + ".z", entry.getValue().centerZ);
            plugin.getConfig().set(path + ".radius", entry.getValue().radius);
        }
        
        plugin.saveConfig();
    }

    private void loadSettings() {
        weatherLockEnabled = plugin.getConfig().getBoolean("world.weatherLock", false);
        timeLockEnabled = plugin.getConfig().getBoolean("world.timeLock", false);
        
        if (plugin.getConfig().contains("world.borders")) {
            for (String worldName : plugin.getConfig().getConfigurationSection("world.borders").getKeys(false)) {
                String path = "world.borders." + worldName;
                double x = plugin.getConfig().getDouble(path + ".x", 0);
                double z = plugin.getConfig().getDouble(path + ".z", 0);
                int radius = plugin.getConfig().getInt(path + ".radius", 1000);
                worldBorders.put(worldName, new WorldBorderData(x, z, radius));
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        String cmd = command.getName().toLowerCase();
        
        if (cmd.equals("weatherlock")) {
            if (args.length == 1) return Arrays.asList("on", "off");
            if (args.length == 2 && args[0].equalsIgnoreCase("on")) return Arrays.asList("clear", "rain", "storm");
        }
        
        if (cmd.equals("timelock")) {
            if (args.length == 1) return Arrays.asList("on", "off");
            if (args.length == 2 && args[0].equalsIgnoreCase("on")) return Arrays.asList("day", "night", "noon", "midnight", "1000", "6000", "13000", "18000");
        }
        
        if (cmd.equals("worldborder")) {
            if (args.length == 1) return Arrays.asList("set", "remove", "info");
            if (args.length == 2 && args[0].equalsIgnoreCase("set")) return Arrays.asList("100", "500", "1000", "2000", "5000");
        }
        
        return Arrays.asList();
    }

    private static class WorldBorderData {
        double centerX, centerZ;
        int radius;
        
        WorldBorderData(double x, double z, int r) {
            this.centerX = x;
            this.centerZ = z;
            this.radius = r;
        }
        
        boolean isInside(org.bukkit.Location loc) {
            double dx = loc.getX() - centerX;
            double dz = loc.getZ() - centerZ;
            return Math.sqrt(dx*dx + dz*dz) < radius;
        }
    }
}
