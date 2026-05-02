package com.astral.playercontrol;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.stream.Collectors;

public class PlayerControlManager implements CommandExecutor, Listener, TabCompleter {

    private final AstralEssentials plugin;
    private final Set<UUID> halfHeartPlayers = new HashSet<>();
    private final Map<UUID, Double> halfHeartMinHealth = new HashMap<>(); // Minimum health threshold
    private final Set<UUID> keepInvPlayers = new HashSet<>();
    private final Set<UUID> frozenPlayers = new HashSet<>();
    private final Set<UUID> invisiblePlayers = new HashSet<>();
    private final Map<UUID, Location> frozenLocations = new HashMap<>();

    public PlayerControlManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();

        switch (cmd) {
            case "halfheart":
                return handleHalfHeart(sender, args);
            case "keepinv":
                return handleKeepInv(sender);
            case "freeze":
                return handleFreeze(sender, args);
            case "invis":
                return handleInvis(sender, args);
            case "heal":
                return handleHeal(sender, args);
            case "feed":
                return handleFeed(sender, args);
            case "health":
                return handleHealth(sender, args);
            case "hunger":
                return handleHunger(sender, args);
            case "endersee":
                return handleEnderSee(sender, args);
            default:
                return false;
        }
    }
    
    private boolean handleHalfHeart(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.player")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        // Handle list command (admin only)
        if (args.length > 0 && args[0].equalsIgnoreCase("list")) {
            if (!sender.hasPermission("astral.admin")) {
                sender.sendMessage(ChatColor.RED + "No permission.");
                return true;
            }
            sender.sendMessage(ChatColor.AQUA + "=== Half-Heart Protected Players ===");
            if (halfHeartPlayers.isEmpty()) {
                sender.sendMessage(ChatColor.GRAY + "No protected players.");
            } else {
                for (UUID id : halfHeartPlayers) {
                    Player player = Bukkit.getPlayer(id);
                    double minHp = halfHeartMinHealth.getOrDefault(id, 1.0);
                    String name = player != null ? player.getName() : Bukkit.getOfflinePlayer(id).getName();
                    String status = player != null ? ChatColor.GREEN + "(Online)" : ChatColor.RED + "(Offline)";
                    sender.sendMessage(ChatColor.GRAY + "- " + name + ChatColor.GRAY + " Min HP: " + minHp + " " + status);
                }
                sender.sendMessage(ChatColor.GRAY + "Total: " + halfHeartPlayers.size() + " players");
            }
            return true;
        }

        // Handle min setting
        if (args.length > 1 && args[0].equalsIgnoreCase("min")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.RED + "Players only.");
                return true;
            }
            try {
                double minHp = Double.parseDouble(args[1]);
                if (minHp < 1 || minHp > 20) {
                    sender.sendMessage(ChatColor.RED + "Minimum HP must be between 1 and 20.");
                    return true;
                }
                Player player = (Player) sender;
                halfHeartMinHealth.put(player.getUniqueId(), minHp);
                if (!halfHeartPlayers.contains(player.getUniqueId())) {
                    halfHeartPlayers.add(player.getUniqueId());
                    player.sendMessage(ChatColor.GREEN + "✓ Half-heart protection enabled");
                }
                player.sendMessage(ChatColor.GREEN + "✓ Minimum health set to " + minHp / 2 + " hearts");
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Invalid number.");
            }
            return true;
        }

        // Toggle for another player (admin only)
        if (args.length > 0 && sender.hasPermission("astral.admin")) {
            Player target = Bukkit.getPlayer(args[0]);
            if (target != null) {
                UUID id = target.getUniqueId();
                if (halfHeartPlayers.contains(id)) {
                    halfHeartPlayers.remove(id);
                    halfHeartMinHealth.remove(id);
                    target.setHealth(target.getMaxHealth());
                    sender.sendMessage(ChatColor.GREEN + "✓ Half-heart protection disabled for " + target.getName());
                    target.sendMessage(ChatColor.YELLOW + "Half-heart protection disabled by admin");
                } else {
                    halfHeartPlayers.add(id);
                    halfHeartMinHealth.put(id, 1.0);
                    target.setHealth(1.0);
                    sender.sendMessage(ChatColor.GREEN + "✓ Half-heart protection enabled for " + target.getName());
                    target.sendMessage(ChatColor.GREEN + "✓ Half-heart protection enabled by admin");
                }
                return true;
            }
        }

        // Toggle for self
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }

        Player player = (Player) sender;
        UUID id = player.getUniqueId();

        if (halfHeartPlayers.contains(id)) {
            halfHeartPlayers.remove(id);
            halfHeartMinHealth.remove(id);
            player.setHealth(player.getMaxHealth());
            player.sendMessage(ChatColor.YELLOW + "Half-heart protection disabled");
        } else {
            halfHeartPlayers.add(id);
            halfHeartMinHealth.put(id, 1.0);
            player.setHealth(1.0);
            player.sendMessage(ChatColor.GREEN + "✓ Half-heart protection enabled");
            player.sendMessage(ChatColor.GRAY + "Minimum health: 0.5 hearts");
            player.sendMessage(ChatColor.GRAY + "Use /halfheart min <1-20> to set custom minimum");
        }

        return true;
    }
    
    private boolean handleKeepInv(CommandSender sender) {
        if (!sender.hasPermission("astral.player")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        UUID id = player.getUniqueId();
        
        if (keepInvPlayers.contains(id)) {
            keepInvPlayers.remove(id);
            player.sendMessage(ChatColor.YELLOW + "Keep inventory disabled");
        } else {
            keepInvPlayers.add(id);
            player.sendMessage(ChatColor.GREEN + "✓ Keep inventory enabled");
            player.sendMessage(ChatColor.GRAY + "You'll keep items & XP on death!");
        }
        
        return true;
    }
    
    private boolean handleFreeze(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.player")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /freeze <player>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }
        
        UUID id = target.getUniqueId();
        
        if (frozenPlayers.contains(id)) {
            frozenPlayers.remove(id);
            frozenLocations.remove(id);
            target.sendMessage(ChatColor.GREEN + "✓ You have been unfrozen");
            sender.sendMessage(ChatColor.GREEN + "✓ Unfrozen " + target.getName());
        } else {
            frozenPlayers.add(id);
            frozenLocations.put(id, target.getLocation().clone());
            target.sendMessage(ChatColor.RED + "⚠ You have been frozen!");
            target.sendMessage(ChatColor.GRAY + "You can not move");
            sender.sendMessage(ChatColor.GREEN + "✓ Frozen " + target.getName());
        }
        
        return true;
    }
    
    private boolean handleInvis(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.player")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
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
        
        UUID id = target.getUniqueId();
        
        if (invisiblePlayers.contains(id)) {
            invisiblePlayers.remove(id);
            target.setInvisible(false);
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.showPlayer(plugin, target);
            }
            target.sendMessage(ChatColor.GREEN + "✓ You are now visible");
        } else {
            invisiblePlayers.add(id);
            target.setInvisible(true);
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.hidePlayer(plugin, target);
            }
            target.sendMessage(ChatColor.GREEN + "✓ You are now invisible");
        }
        
        return true;
    }
    
    private boolean handleHeal(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.player")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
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
        
        target.setHealth(target.getMaxHealth());
        target.setFoodLevel(20);
        target.setSaturation(20);
        
        if (target != sender) {
            sender.sendMessage(ChatColor.GREEN + "✓ Healed " + target.getName());
        }
        target.sendMessage(ChatColor.GREEN + "✓ You have been healed");
        target.playSound(target.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        
        return true;
    }
    
    private boolean handleFeed(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.player")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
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
        
        target.setFoodLevel(20);
        target.setSaturation(20);
        
        if (target != sender) {
            sender.sendMessage(ChatColor.GREEN + "✓ Fed " + target.getName());
        }
        target.sendMessage(ChatColor.GREEN + "✓ You have been fed");
        target.playSound(target.getLocation(), Sound.ENTITY_GENERIC_EAT, 1.0f, 1.0f);
        
        return true;
    }
    
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (frozenPlayers.contains(player.getUniqueId())) {
            Location from = frozenLocations.get(player.getUniqueId());
            if (from != null && (event.getTo().getX() != from.getX() || event.getTo().getZ() != from.getZ())) {
                event.setCancelled(true);
                player.teleport(from);
                player.sendMessage(ChatColor.RED + "You are frozen!");
            }
        }
    }
    
    @EventHandler
    public void onEntityDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player) {
            Player player = (Player) event.getEntity();
            if (halfHeartPlayers.contains(player.getUniqueId())) {
                // Prevent death, keep at 1 heart
                double minHealth = halfHeartMinHealth.getOrDefault(player.getUniqueId(), 1.0);
                if (player.getHealth() - event.getFinalDamage() <= minHealth) {
                    event.setCancelled(true);
                    player.setHealth(minHealth);
                    player.sendMessage(ChatColor.RED + "Half-heart protection prevented death! (Min: " + (minHealth / 2) + " hearts)");
                }
            }
        }
    }
    
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        frozenPlayers.remove(id);
        frozenLocations.remove(id);
        halfHeartPlayers.remove(id);
        halfHeartMinHealth.remove(id);
    }
    
    public boolean hasKeepInv(Player player) {
        return keepInvPlayers.contains(player.getUniqueId());
    }
    
    public void clearKeepInv(Player player) {
        keepInvPlayers.remove(player.getUniqueId());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("freeze") ||
            command.getName().equalsIgnoreCase("invis") ||
            command.getName().equalsIgnoreCase("heal") ||
            command.getName().equalsIgnoreCase("feed") ||
            command.getName().equalsIgnoreCase("halfheart")) {
            if (args.length == 1) {
                List<String> options = new ArrayList<>();
                options.add("list");
                options.add("min");
                options.addAll(Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()));
                return options;
            }
            if (args.length == 2 && args[0].equalsIgnoreCase("min")) {
                return Arrays.asList("1", "5", "10", "20");
            }
        }
        if (command.getName().equalsIgnoreCase("health")) {
            if (args.length == 1) {
                return Arrays.asList("set", "add", "remove");
            }
            if (args.length == 2) {
                return Arrays.asList("1", "5", "10", "20");
            }
            if (args.length == 3) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        if (command.getName().equalsIgnoreCase("hunger")) {
            if (args.length == 1) {
                return Arrays.asList("0", "10", "20");
            }
            if (args.length == 2) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        return Arrays.asList();
    }

    // ==========================================
    // SCRIPTEDESSENTIALS FEATURES
    // ==========================================

    private boolean handleHealth(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /health <set|add|remove> <amount> [player]");
            return true;
        }

        String action = args[0].toLowerCase();
        double amount;
        try {
            amount = Double.parseDouble(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid amount.");
            return true;
        }

        Player target;
        if (args.length > 2) {
            target = Bukkit.getPlayer(args[2]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Player not found: " + args[2]);
                return true;
            }
        } else if (sender instanceof Player) {
            target = (Player) sender;
        } else {
            sender.sendMessage(ChatColor.RED + "Console must specify a player.");
            return true;
        }

        double newHealth;
        switch (action) {
            case "set":
                newHealth = Math.max(0, Math.min(amount, target.getMaxHealth()));
                target.setHealth(newHealth);
                sender.sendMessage(ChatColor.GREEN + "✓ Set " + target.getName() + "'s health to " + newHealth);
                break;
            case "add":
                newHealth = Math.min(target.getHealth() + amount, target.getMaxHealth());
                target.setHealth(newHealth);
                sender.sendMessage(ChatColor.GREEN + "✓ Added " + amount + " health to " + target.getName());
                break;
            case "remove":
                newHealth = Math.max(target.getHealth() - amount, 0);
                target.setHealth(newHealth);
                sender.sendMessage(ChatColor.GREEN + "✓ Removed " + amount + " health from " + target.getName());
                break;
            default:
                sender.sendMessage(ChatColor.RED + "Invalid action. Use: set, add, or remove");
                return true;
        }

        return true;
    }

    private boolean handleHunger(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /hunger <0-20> [player]");
            return true;
        }

        int hunger;
        try {
            hunger = Integer.parseInt(args[0]);
            if (hunger < 0 || hunger > 20) {
                sender.sendMessage(ChatColor.RED + "Hunger must be between 0 and 20.");
                return true;
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid hunger level.");
            return true;
        }

        Player target;
        if (args.length > 1) {
            target = Bukkit.getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Player not found: " + args[1]);
                return true;
            }
        } else if (sender instanceof Player) {
            target = (Player) sender;
        } else {
            sender.sendMessage(ChatColor.RED + "Console must specify a player.");
            return true;
        }

        target.setFoodLevel(hunger);
        sender.sendMessage(ChatColor.GREEN + "✓ Set " + target.getName() + "'s hunger to " + hunger);
        return true;
    }

    private boolean handleEnderSee(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }

        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /endersee <player>");
            return true;
        }

        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found: " + args[0]);
            return true;
        }

        Player player = (Player) sender;
        player.openInventory(target.getEnderChest());
        player.sendMessage(ChatColor.GREEN + "✓ Viewing " + target.getName() + "'s ender chest");
        return true;
    }
}
