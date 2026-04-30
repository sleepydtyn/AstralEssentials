package com.astral.inspect;

import com.astral.AstralEssentials;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class BlockInspectManager implements CommandExecutor, Listener, TabCompleter {

    private final AstralEssentials plugin;
    private final Set<UUID> inspectingPlayers = new HashSet<>();
    private final File dataFolder;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    public BlockInspectManager(AstralEssentials plugin) {
        this.plugin = plugin;
        this.dataFolder = new File(plugin.getDataFolder(), "blocklogs");
        if (!dataFolder.exists()) {
            dataFolder.mkdirs();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("inspect")) return false;

        if (!sender.hasPermission("astral.inspect")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Player only command.");
            return true;
        }

        Player player = (Player) sender;

        if (args.length == 0) {
            toggleInspect(player);
            return true;
        }

        if (args[0].equalsIgnoreCase("clear") && player.hasPermission("scripted.admin")) {
            clearOldLogs(args.length > 1 ? parseDays(args[1]) : 7);
            player.sendMessage(ChatColor.GREEN + "✓ Cleared logs older than " + (args.length > 1 ? args[1] : "7") + " days");
            return true;
        }

        return true;
    }

    private int parseDays(String s) {
        try {
            return Math.max(1, Integer.parseInt(s));
        } catch (NumberFormatException e) {
            return 7;
        }
    }

    private void toggleInspect(Player player) {
        if (inspectingPlayers.contains(player.getUniqueId())) {
            inspectingPlayers.remove(player.getUniqueId());
            player.sendMessage(ChatColor.YELLOW + "Inspect mode " + ChatColor.RED + "DISABLED");
        } else {
            inspectingPlayers.add(player.getUniqueId());
            player.sendMessage(ChatColor.YELLOW + "Inspect mode " + ChatColor.GREEN + "ENABLED" + ChatColor.GRAY + " - Right-click blocks to inspect");
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!inspectingPlayers.contains(event.getPlayer().getUniqueId())) return;
        if (event.getClickedBlock() == null) return;

        event.setCancelled(true);
        Block block = event.getClickedBlock();
        Location loc = block.getLocation();
        Player player = event.getPlayer();

        // Check memory cache first, then file
        BlockLog log = getBlockLog(loc);

        if (log == null) {
            player.sendMessage(ChatColor.GRAY + "No history found for this block.");
        } else {
            player.sendMessage(ChatColor.BLUE + "=== Block History ===");
            player.sendMessage(ChatColor.YELLOW + "Location: " + ChatColor.WHITE + loc.getWorld().getName() + " " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
            player.sendMessage(ChatColor.YELLOW + "Current: " + ChatColor.WHITE + block.getType().name());
            player.sendMessage(ChatColor.YELLOW + "Placed by: " + ChatColor.GREEN + log.placer + ChatColor.GRAY + " at " + log.placeTime);
            if (log.breaker != null) {
                player.sendMessage(ChatColor.YELLOW + "Broken by: " + ChatColor.RED + log.breaker + ChatColor.GRAY + " at " + log.breakTime);
            }
            if (log.placer != null && !log.placer.equals("Unknown")) {
                Player target = Bukkit.getPlayerExact(log.placer);
                if (target != null && target.isOnline()) {
                    player.sendMessage(ChatColor.GRAY + "Player is currently " + ChatColor.GREEN + "online");
                } else {
                    player.sendMessage(ChatColor.GRAY + "Player is currently " + ChatColor.RED + "offline");
                }
            }
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlock();
        Player player = event.getPlayer();
        
        BlockLog log = new BlockLog();
        log.placer = player.getName();
        log.placeTime = dateFormat.format(new Date());
        log.material = block.getType().name();
        
        saveBlockLog(block.getLocation(), log);
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        Player player = event.getPlayer();
        
        BlockLog log = getBlockLog(block.getLocation());
        if (log != null) {
            log.breaker = player.getName();
            log.breakTime = dateFormat.format(new Date());
            saveBlockLog(block.getLocation(), log);
        }
    }

    private String getLocationKey(Location loc) {
        return loc.getWorld().getName() + "_" + loc.getBlockX() + "_" + loc.getBlockY() + "_" + loc.getBlockZ();
    }

    private void saveBlockLog(Location loc, BlockLog log) {
        String key = getLocationKey(loc);
        File file = new File(dataFolder, key + ".dat");
        
        try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
            writer.println(log.material);
            writer.println(log.placer != null ? log.placer : "Unknown");
            writer.println(log.placeTime != null ? log.placeTime : "Unknown");
            writer.println(log.breaker != null ? log.breaker : "");
            writer.println(log.breakTime != null ? log.breakTime : "");
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save block log: " + e.getMessage());
        }
    }

    private BlockLog getBlockLog(Location loc) {
        String key = getLocationKey(loc);
        File file = new File(dataFolder, key + ".dat");
        
        if (!file.exists()) return null;
        
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            BlockLog log = new BlockLog();
            log.material = reader.readLine();
            log.placer = reader.readLine();
            log.placeTime = reader.readLine();
            String breaker = reader.readLine();
            log.breaker = breaker != null && !breaker.isEmpty() ? breaker : null;
            String breakTime = reader.readLine();
            log.breakTime = breakTime != null && !breakTime.isEmpty() ? breakTime : null;
            return log;
        } catch (IOException e) {
            return null;
        }
    }

    private void clearOldLogs(int days) {
        long cutoff = System.currentTimeMillis() - (days * 24 * 60 * 60 * 1000L);
        File[] files = dataFolder.listFiles();
        if (files == null) return;
        
        for (File file : files) {
            if (file.lastModified() < cutoff) {
                file.delete();
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1 && sender.hasPermission("scripted.admin")) {
            return Arrays.asList("clear");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("clear")) {
            return Arrays.asList("7", "14", "30");
        }
        return Arrays.asList();
    }

    public void cleanup() {
        inspectingPlayers.clear();
    }

    private static class BlockLog {
        String material;
        String placer;
        String placeTime;
        String breaker;
        String breakTime;
    }
}
