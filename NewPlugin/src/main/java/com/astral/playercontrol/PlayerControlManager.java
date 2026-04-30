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
                return handleHalfHeart(sender);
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
            default:
                return false;
        }
    }
    
    private boolean handleHalfHeart(CommandSender sender) {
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
        
        if (halfHeartPlayers.contains(id)) {
            halfHeartPlayers.remove(id);
            player.setHealth(player.getMaxHealth());
            player.sendMessage(ChatColor.YELLOW + "Half-heart protection disabled");
        } else {
            halfHeartPlayers.add(id);
            player.setHealth(1.0);
            player.sendMessage(ChatColor.GREEN + "✓ Half-heart protection enabled");
            player.sendMessage(ChatColor.GRAY + "Minimum health: 0.5 hearts");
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
                if (player.getHealth() - event.getFinalDamage() <= 0) {
                    event.setCancelled(true);
                    player.setHealth(1.0);
                    player.sendMessage(ChatColor.RED + "Half-heart protection prevented death!");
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
            command.getName().equalsIgnoreCase("feed")) {
            if (args.length == 1) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        return Arrays.asList();
    }
}
