package com.astral.watch;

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
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

public class WatchManager implements CommandExecutor, Listener, TabCompleter {

    private final AstralEssentials plugin;
    private final Set<UUID> watchedPlayers = new HashSet<>();
    private final Map<UUID, PrintWriter> logWriters = new HashMap<>();
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    private final File logFolder;

    public WatchManager(AstralEssentials plugin) {
        this.plugin = plugin;
        this.logFolder = new File(plugin.getDataFolder(), "watchlogs");
        if (!logFolder.exists()) {
            logFolder.mkdirs();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("watch")) {
            return handleWatch(sender, args);
        }
        if (command.getName().equalsIgnoreCase("unwatch")) {
            return handleUnwatch(sender, args);
        }
        return false;
    }

    private boolean handleWatch(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /watch <player>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }

        if (watchedPlayers.contains(target.getUniqueId())) {
            sender.sendMessage(ChatColor.YELLOW + target.getName() + " is already being watched.");
            return true;
        }

        watchedPlayers.add(target.getUniqueId());
        startLogging(target);

        sender.sendMessage(ChatColor.GREEN + "✓ Now watching " + target.getName() + ". Logging to: watchlogs/" + target.getName() + ".txt");
        Bukkit.broadcast(ChatColor.GRAY + "[Watch] " + sender.getName() + " started watching " + target.getName(), "astral.admin");

        return true;
    }

    private boolean handleUnwatch(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /unwatch <player>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            // Try to find by name in watched players
            Optional<UUID> found = watchedPlayers.stream()
                .map(Bukkit::getPlayer)
                .filter(p -> p != null && p.getName().equalsIgnoreCase(args[0]))
                .map(Player::getUniqueId)
                .findFirst();

            if (!found.isPresent()) {
                sender.sendMessage(ChatColor.RED + "Player not found or not being watched.");
                return true;
            }
            stopLogging(found.get());
            watchedPlayers.remove(found.get());
        } else {
            if (!watchedPlayers.contains(target.getUniqueId())) {
                sender.sendMessage(ChatColor.RED + target.getName() + " is not being watched.");
                return true;
            }
            stopLogging(target.getUniqueId());
            watchedPlayers.remove(target.getUniqueId());
        }

        sender.sendMessage(ChatColor.GREEN + "✓ Stopped watching " + args[0]);
        return true;
    }

    private void startLogging(Player player) {
        try {
            File logFile = new File(logFolder, player.getName() + ".txt");
            PrintWriter writer = new PrintWriter(new FileWriter(logFile, true));
            writer.println("\n=== Watch started at " + dateFormat.format(new Date()) + " ===");
            writer.flush();
            logWriters.put(player.getUniqueId(), writer);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to create watch log for " + player.getName());
        }
    }

    private void stopLogging(UUID playerId) {
        PrintWriter writer = logWriters.remove(playerId);
        if (writer != null) {
            writer.println("=== Watch ended at " + dateFormat.format(new Date()) + " ===\n");
            writer.close();
        }
    }

    private void log(Player player, String action) {
        PrintWriter writer = logWriters.get(player.getUniqueId());
        if (writer != null) {
            String timestamp = dateFormat.format(new Date());
            String location = String.format("[%.0f, %.0f, %.0f]", 
                player.getLocation().getX(), 
                player.getLocation().getY(), 
                player.getLocation().getZ());
            writer.println("[" + timestamp + "] " + location + " " + action);
            writer.flush();
        }
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        if (event.getFrom().getBlockX() != event.getTo().getBlockX() ||
            event.getFrom().getBlockY() != event.getTo().getBlockY() ||
            event.getFrom().getBlockZ() != event.getTo().getBlockZ()) {
            log(event.getPlayer(), "MOVED to " + event.getTo().getBlockX() + ", " + event.getTo().getBlockY() + ", " + event.getTo().getBlockZ());
        }
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        log(event.getPlayer(), "CHAT: " + event.getMessage());
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        log(event.getPlayer(), "COMMAND: " + event.getMessage());
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        log(event.getPlayer(), "BREAK: " + event.getBlock().getType() + " at " + event.getBlock().getLocation().getBlockX() + ", " + event.getBlock().getLocation().getBlockY() + ", " + event.getBlock().getLocation().getBlockZ());
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        log(event.getPlayer(), "PLACE: " + event.getBlock().getType() + " at " + event.getBlock().getLocation().getBlockX() + ", " + event.getBlock().getLocation().getBlockY() + ", " + event.getBlock().getLocation().getBlockZ());
    }

    @EventHandler
    public void onItemDrop(PlayerDropItemEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        log(event.getPlayer(), "DROP: " + event.getItemDrop().getItemStack().getType() + " x" + event.getItemDrop().getItemStack().getAmount());
    }

    @EventHandler
    public void onItemPickup(PlayerPickupItemEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        log(event.getPlayer(), "PICKUP: " + event.getItem().getItemStack().getType() + " x" + event.getItem().getItemStack().getAmount());
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        Player player = (Player) event.getPlayer();
        if (!watchedPlayers.contains(player.getUniqueId())) return;
        log(player, "OPEN INVENTORY: " + event.getView().getTitle());
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!watchedPlayers.contains(player.getUniqueId())) return;
        if (event.getCurrentItem() != null) {
            log(player, "CLICK: " + event.getCurrentItem().getType() + " in " + event.getView().getTitle());
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        if (event.getClickedBlock() != null) {
            log(event.getPlayer(), "INTERACT: " + event.getAction() + " with " + event.getMaterial() + " at " + event.getClickedBlock().getType());
        }
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        if (!watchedPlayers.contains(event.getPlayer().getUniqueId())) return;
        log(event.getPlayer(), "TELEPORT: " + event.getCause() + " to " + event.getTo().getWorld().getName() + " " + event.getTo().getBlockX() + ", " + event.getTo().getBlockY() + ", " + event.getTo().getBlockZ());
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player)) return;
        Player player = (Player) event.getDamager();
        if (!watchedPlayers.contains(player.getUniqueId())) return;
        log(player, "ATTACK: " + event.getEntity().getType() + " for " + String.format("%.1f", event.getFinalDamage()) + " damage");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
        }
        return Arrays.asList();
    }

    public void cleanup() {
        for (PrintWriter writer : logWriters.values()) {
            writer.println("=== Plugin reload - watch ended ===\n");
            writer.close();
        }
        logWriters.clear();
        watchedPlayers.clear();
    }
}
