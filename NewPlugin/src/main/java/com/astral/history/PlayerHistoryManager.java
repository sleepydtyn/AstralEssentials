package com.astral.history;

import com.astral.AstralEssentials;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

public class PlayerHistoryManager implements CommandExecutor, Listener, TabCompleter {

    private final AstralEssentials plugin;
    private final File historyFolder;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    private final Map<UUID, SessionData> currentSessions = new HashMap<>();

    public PlayerHistoryManager(AstralEssentials plugin) {
        this.plugin = plugin;
        this.historyFolder = new File(plugin.getDataFolder(), "playerhistory");
        if (!historyFolder.exists()) {
            historyFolder.mkdirs();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("history")) return false;

        if (!sender.hasPermission("astral.history")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /history <player> [info|warnings|kicks|bans|notes]");
            return true;
        }

        String targetName = args[0];
        Player target = Bukkit.getPlayer(targetName);
        UUID targetId = null;
        
        if (target != null) {
            targetId = target.getUniqueId();
        } else {
            // Try to find offline player
            OfflinePlayer offline = Bukkit.getOfflinePlayer(targetName);
            if (offline.hasPlayedBefore()) {
                targetId = offline.getUniqueId();
            } else {
                sender.sendMessage(ChatColor.RED + "Player not found or never joined.");
                return true;
            }
        }

        String action = args.length > 1 ? args[1].toLowerCase() : "info";
        PlayerHistory history = loadHistory(targetId);

        switch (action) {
            case "info":
                showInfo(sender, targetName, history);
                break;
            case "warnings":
            case "warns":
                showWarnings(sender, history);
                break;
            case "notes":
                showNotes(sender, history);
                break;
            case "playtime":
                showPlaytime(sender, history);
                break;
            case "ips":
                showIPs(sender, history);
                break;
            case "addnote":
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /history <player> addnote <message>");
                    return true;
                }
                String note = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                addNote(history, sender.getName(), note);
                sender.sendMessage(ChatColor.GREEN + "✓ Note added for " + targetName);
                break;
            case "warn":
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /history <player> warn <reason>");
                    return true;
                }
                String reason = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                addWarning(history, sender.getName(), reason);
                sender.sendMessage(ChatColor.GREEN + "✓ Warning issued to " + targetName);
                
                // Notify player if online
                if (target != null) {
                    target.sendMessage(ChatColor.RED + "⚠ You have been warned by " + sender.getName() + ": " + reason);
                }
                break;
            default:
                sender.sendMessage(ChatColor.RED + "Unknown action. Use: info, warnings, notes, playtime, ips, addnote, warn");
        }

        return true;
    }

    private void showInfo(CommandSender sender, String name, PlayerHistory history) {
        sender.sendMessage(ChatColor.BLUE + "=== Player History: " + name + " ===");
        sender.sendMessage(ChatColor.YELLOW + "First Join: " + ChatColor.WHITE + history.firstJoin);
        sender.sendMessage(ChatColor.YELLOW + "Last Seen: " + ChatColor.WHITE + history.lastSeen);
        sender.sendMessage(ChatColor.YELLOW + "Total Playtime: " + ChatColor.WHITE + formatPlaytime(history.totalPlaytime));
        sender.sendMessage(ChatColor.YELLOW + "Joins: " + ChatColor.WHITE + history.joinCount);
        sender.sendMessage(ChatColor.YELLOW + "Warnings: " + ChatColor.RED + history.warnings.size());
        sender.sendMessage(ChatColor.YELLOW + "Notes: " + ChatColor.WHITE + history.notes.size());
        
        if (history.deaths > 0) {
            sender.sendMessage(ChatColor.YELLOW + "Deaths: " + ChatColor.WHITE + history.deaths);
        }
    }

    private void showWarnings(CommandSender sender, PlayerHistory history) {
        sender.sendMessage(ChatColor.BLUE + "=== Warnings ===");
        if (history.warnings.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No warnings recorded.");
            return;
        }
        
        for (int i = 0; i < history.warnings.size(); i++) {
            Warning warn = history.warnings.get(i);
            sender.sendMessage(ChatColor.RED + "#" + (i+1) + " " + ChatColor.GRAY + warn.date);
            sender.sendMessage(ChatColor.WHITE + "  By: " + ChatColor.YELLOW + warn.issuer);
            sender.sendMessage(ChatColor.WHITE + "  Reason: " + warn.reason);
        }
    }

    private void showNotes(CommandSender sender, PlayerHistory history) {
        sender.sendMessage(ChatColor.BLUE + "=== Notes ===");
        if (history.notes.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No notes recorded.");
            return;
        }
        
        for (int i = 0; i < history.notes.size(); i++) {
            Note note = history.notes.get(i);
            sender.sendMessage(ChatColor.YELLOW + "#" + (i+1) + " " + ChatColor.GRAY + note.date);
            sender.sendMessage(ChatColor.WHITE + "  By: " + ChatColor.YELLOW + note.issuer);
            sender.sendMessage(ChatColor.WHITE + "  " + note.message);
        }
    }

    private void showPlaytime(CommandSender sender, PlayerHistory history) {
        sender.sendMessage(ChatColor.BLUE + "=== Playtime Stats ===");
        sender.sendMessage(ChatColor.YELLOW + "Total: " + ChatColor.WHITE + formatPlaytime(history.totalPlaytime));
        sender.sendMessage(ChatColor.YELLOW + "Average per session: " + ChatColor.WHITE + formatPlaytime(history.joinCount > 0 ? history.totalPlaytime / history.joinCount : 0));
        sender.sendMessage(ChatColor.YELLOW + "Sessions: " + ChatColor.WHITE + history.joinCount);
    }

    private void showIPs(CommandSender sender, PlayerHistory history) {
        sender.sendMessage(ChatColor.BLUE + "=== IP History ===");
        if (history.knownIPs.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No IP data recorded (player not online during tracking).");
            return;
        }
        
        for (String ip : history.knownIPs) {
            sender.sendMessage(ChatColor.WHITE + "- " + ChatColor.GRAY + ip);
        }
    }

    private String formatPlaytime(long minutes) {
        long hours = minutes / 60;
        long days = hours / 24;
        
        if (days > 0) {
            return days + "d " + (hours % 24) + "h " + (minutes % 60) + "m";
        } else if (hours > 0) {
            return hours + "h " + (minutes % 60) + "m";
        } else {
            return minutes + "m";
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        
        PlayerHistory history = loadHistory(id);
        
        if (history.firstJoin == null || history.firstJoin.equals("Unknown")) {
            history.firstJoin = dateFormat.format(new Date());
        }
        
        history.joinCount++;
        history.lastSeen = "Currently Online";
        history.knownIPs.add(player.getAddress().getAddress().getHostAddress());
        
        SessionData session = new SessionData();
        session.joinTime = System.currentTimeMillis();
        currentSessions.put(id, session);
        
        saveHistory(id, history);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        
        SessionData session = currentSessions.remove(id);
        if (session != null) {
            long sessionTime = System.currentTimeMillis() - session.joinTime;
            int minutesPlayed = (int) (sessionTime / (1000 * 60));
            
            PlayerHistory history = loadHistory(id);
            history.totalPlaytime += minutesPlayed;
            history.lastSeen = dateFormat.format(new Date());
            
            saveHistory(id, history);
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        UUID id = player.getUniqueId();
        
        PlayerHistory history = loadHistory(id);
        history.deaths++;
        history.deathMessages.add(dateFormat.format(new Date()) + ": " + event.getDeathMessage());
        
        // Keep only last 10 deaths
        if (history.deathMessages.size() > 10) {
            history.deathMessages.remove(0);
        }
        
        saveHistory(id, history);
    }

    private void addNote(PlayerHistory history, String issuer, String message) {
        Note note = new Note();
        note.issuer = issuer;
        note.date = dateFormat.format(new Date());
        note.message = message;
        history.notes.add(note);
        
        saveHistory(history.playerId, history);
    }

    private void addWarning(PlayerHistory history, String issuer, String reason) {
        Warning warn = new Warning();
        warn.issuer = issuer;
        warn.date = dateFormat.format(new Date());
        warn.reason = reason;
        history.warnings.add(warn);
        
        saveHistory(history.playerId, history);
    }

    private PlayerHistory loadHistory(UUID playerId) {
        File file = new File(historyFolder, playerId.toString() + ".dat");
        PlayerHistory history = new PlayerHistory();
        history.playerId = playerId;
        
        if (!file.exists()) {
            history.firstJoin = "Unknown";
            history.lastSeen = "Never";
            return history;
        }
        
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            history = (PlayerHistory) ois.readObject();
            history.playerId = playerId; // Ensure ID is set
        } catch (Exception e) {
            // Return empty history if load fails
            history.firstJoin = "Unknown";
            history.lastSeen = "Unknown";
        }
        
        return history;
    }

    private void saveHistory(UUID playerId, PlayerHistory history) {
        File file = new File(historyFolder, playerId.toString() + ".dat");
        
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(file))) {
            oos.writeObject(history);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save history for " + playerId + ": " + e.getMessage());
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
        }
        if (args.length == 2) {
            return Arrays.asList("info", "warnings", "notes", "playtime", "ips", "addnote", "warn");
        }
        return Arrays.asList();
    }

    public void cleanup() {
        // Save any remaining online players
        for (Map.Entry<UUID, SessionData> entry : currentSessions.entrySet()) {
            UUID id = entry.getKey();
            SessionData session = entry.getValue();
            long sessionTime = System.currentTimeMillis() - session.joinTime;
            int minutesPlayed = (int) (sessionTime / (1000 * 60));
            
            PlayerHistory history = loadHistory(id);
            history.totalPlaytime += minutesPlayed;
            history.lastSeen = dateFormat.format(new Date());
            
            saveHistory(id, history);
        }
        currentSessions.clear();
    }

    private static class SessionData {
        long joinTime;
    }

    private static class PlayerHistory implements Serializable {
        private static final long serialVersionUID = 1L;
        
        transient UUID playerId; // Not serialized, set on load
        String firstJoin;
        String lastSeen;
        int totalPlaytime = 0; // minutes
        int joinCount = 0;
        int deaths = 0;
        List<String> deathMessages = new ArrayList<>();
        Set<String> knownIPs = new HashSet<>();
        List<Note> notes = new ArrayList<>();
        List<Warning> warnings = new ArrayList<>();
    }

    private static class Note implements Serializable {
        private static final long serialVersionUID = 1L;
        String issuer;
        String date;
        String message;
    }

    private static class Warning implements Serializable {
        private static final long serialVersionUID = 1L;
        String issuer;
        String date;
        String reason;
    }
}
