package com.astral.combat;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

public class CombatManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Random random = new Random();
    private boolean globalPvP = true;
    
    public CombatManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();
        
        switch (cmd) {
            case "pot":
                return handlePot(sender, args);
            case "pvp":
                return handlePvP(sender, args);
            case "totem":
                return handleTotem(sender, args);
            case "randomhead":
                return handleRandomHead(sender, args);
            default:
                return false;
        }
    }
    
    private boolean handlePot(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.combat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            player.sendMessage(ChatColor.RED + "Usage: /pot <1|2>");
            return true;
        }
        
        String type = args[0];
        
        if (type.equals("1")) {
            // Fire Res + Strength + Speed
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 6000, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 6000, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 6000, 0));
            player.sendMessage(ChatColor.GREEN + "✓ Applied combat potions (Set 1)");
        } else if (type.equals("2")) {
            // Extended/regen version
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 12000, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 12000, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 12000, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 6000, 0));
            player.sendMessage(ChatColor.GREEN + "✓ Applied combat potions (Set 2 - Extended)");
        }
        
        player.playSound(player.getLocation(), Sound.ENTITY_SPLASH_POTION_BREAK, 1.0f, 1.0f);
        return true;
    }
    
    private boolean handlePvP(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.combat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /pvp <on|off>");
            return true;
        }
        
        String state = args[0].toLowerCase();
        
        if (state.equals("on")) {
            globalPvP = true;
            Bukkit.broadcastMessage(ChatColor.GREEN + "PvP ENABLED! Players can now damage each other!");
        } else if (state.equals("off")) {
            globalPvP = false;
            Bukkit.broadcastMessage(ChatColor.RED + "PvP DISABLED! Players can no longer damage each other!");
        }
        
        return true;
    }
    
    private boolean handleTotem(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.combat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        int amount = 1;
        
        if (args.length > 0) {
            try {
                amount = Math.min(64, Math.max(1, Integer.parseInt(args[0])));
            } catch (NumberFormatException e) {
                player.sendMessage(ChatColor.RED + "Invalid amount");
                return true;
            }
        }
        
        ItemStack totem = new ItemStack(Material.TOTEM_OF_UNDYING, amount);
        player.getInventory().addItem(totem);
        player.sendMessage(ChatColor.GREEN + "✓ Gave you " + amount + " Totem(s) of Undying");
        return true;
    }
    
    private boolean handleRandomHead(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.combat")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        int amount = 9;
        
        if (args.length > 0) {
            try {
                amount = Math.min(36, Math.max(1, Integer.parseInt(args[0])));
            } catch (NumberFormatException e) {
                player.sendMessage(ChatColor.RED + "Invalid amount");
                return true;
            }
        }
        
        // Generate random player heads
        String[] randomPlayers = {
            "Steve", "Alex", "Notch", "Herobrine", "Dream", "Technoblade", 
            "TommyInnit", "WilburSoot", "Philza", "Fruitberries", "Illumina",
            "TapL", "Wisp", "Fundy", "Ranboo", "Tubbo", "CaptainSparklez"
        };
        
        player.sendMessage(ChatColor.YELLOW + "Generating " + amount + " random heads...");
        
        for (int i = 0; i < amount; i++) {
            String playerName = randomPlayers[random.nextInt(randomPlayers.length)];
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            if (meta != null) {
                meta.setOwningPlayer(Bukkit.getOfflinePlayer(playerName));
                meta.setDisplayName(ChatColor.YELLOW + playerName + "'s Head");
                head.setItemMeta(meta);
            }
            player.getInventory().addItem(head);
        }
        
        player.sendMessage(ChatColor.GREEN + "✓ Gave you " + amount + " random heads");
        return true;
    }
    
    @EventHandler
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (!globalPvP) {
            if (event.getEntity() instanceof Player && event.getDamager() instanceof Player) {
                event.setCancelled(true);
            }
        }
    }
    
    public boolean isPvPEnabled() {
        return globalPvP;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("pot")) {
            if (args.length == 1) {
                return Arrays.asList("1", "2");
            }
        }
        if (command.getName().equalsIgnoreCase("pvp")) {
            if (args.length == 1) {
                return Arrays.asList("on", "off");
            }
        }
        return Arrays.asList();
    }
}
