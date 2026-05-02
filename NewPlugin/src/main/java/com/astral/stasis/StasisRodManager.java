package com.astral.stasis;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.stream.Collectors;

public class StasisRodManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final NamespacedKey stasisKey;
    private final NamespacedKey targetX;
    private final NamespacedKey targetY;
    private final NamespacedKey targetZ;
    private final NamespacedKey targetWorld;
    
    public StasisRodManager(AstralEssentials plugin) {
        this.plugin = plugin;
        this.stasisKey = new NamespacedKey(plugin, "stasis_rod");
        this.targetX = new NamespacedKey(plugin, "stasis_x");
        this.targetY = new NamespacedKey(plugin, "stasis_y");
        this.targetZ = new NamespacedKey(plugin, "stasis_z");
        this.targetWorld = new NamespacedKey(plugin, "stasis_world");
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.stasis")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "Usage: /stasisrod <x> <y> <z> [world]");
            sender.sendMessage(ChatColor.GRAY + "Give yourself a rod that teleports to these coords when used");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        
        try {
            double x = Double.parseDouble(args[0]);
            double y = Double.parseDouble(args[1]);
            double z = Double.parseDouble(args[2]);
            String worldName = args.length > 3 ? args[3] : player.getWorld().getName();
            
            ItemStack rod = createStasisRod(x, y, z, worldName);
            player.getInventory().addItem(rod);
            
            player.sendMessage(ChatColor.GREEN + "✓ Given Stasis Rod");
            player.sendMessage(ChatColor.GRAY + "Teleports to: " + ChatColor.YELLOW + 
                String.format("%.1f, %.1f, %.1f", x, y, z) + ChatColor.GRAY + " in " + worldName);
            
        } catch (NumberFormatException e) {
            player.sendMessage(ChatColor.RED + "Invalid coordinates");
        }
        
        return true;
    }
    
    private ItemStack createStasisRod(double x, double y, double z, String world) {
        ItemStack rod = new ItemStack(Material.FISHING_ROD);
        ItemMeta meta = rod.getItemMeta();
        
        if (meta != null) {
            meta.setDisplayName(ChatColor.LIGHT_PURPLE + "✦ Stasis Rod");
            meta.setLore(Arrays.asList(
                ChatColor.GRAY + "A special fishing rod that teleports",
                ChatColor.GRAY + "you when used. Perfect for traps!",
                "",
                ChatColor.DARK_GRAY + "Target: " + ChatColor.GRAY + world,
                ChatColor.DARK_GRAY + String.format("X: %.0f Y: %.0f Z: %.0f", x, y, z)
            ));
            
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(stasisKey, PersistentDataType.BYTE, (byte) 1);
            pdc.set(targetX, PersistentDataType.DOUBLE, x);
            pdc.set(targetY, PersistentDataType.DOUBLE, y);
            pdc.set(targetZ, PersistentDataType.DOUBLE, z);
            pdc.set(targetWorld, PersistentDataType.STRING, world);
            
            rod.setItemMeta(meta);
        }
        
        return rod;
    }
    
    @EventHandler
    public void onPlayerFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        ItemStack rod = player.getInventory().getItemInMainHand();
        
        if (rod.getType() != Material.FISHING_ROD) {
            rod = player.getInventory().getItemInOffHand();
            if (rod.getType() != Material.FISHING_ROD) return;
        }
        
        ItemMeta meta = rod.getItemMeta();
        if (meta == null) return;
        
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (!pdc.has(stasisKey, PersistentDataType.BYTE)) return;
        
        // This is a stasis rod
        event.setCancelled(true);
        
        double x = pdc.getOrDefault(targetX, PersistentDataType.DOUBLE, player.getLocation().getX());
        double y = pdc.getOrDefault(targetY, PersistentDataType.DOUBLE, player.getLocation().getY());
        double z = pdc.getOrDefault(targetZ, PersistentDataType.DOUBLE, player.getLocation().getZ());
        String worldName = pdc.getOrDefault(targetWorld, PersistentDataType.STRING, player.getWorld().getName());
        
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            player.sendMessage(ChatColor.RED + "Target world not found!");
            return;
        }
        
        Location target = new Location(world, x, y, z);
        
        // Effects
        player.getWorld().spawnParticle(Particle.PORTAL, player.getLocation(), 50);
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        
        // Teleport
        player.teleport(target);
        
        // Effects at destination
        world.spawnParticle(Particle.PORTAL, target, 50);
        player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
        
        player.sendMessage(ChatColor.LIGHT_PURPLE + "✦ Stasis Rod activated!");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return Arrays.asList("<x>");
        if (args.length == 2) return Arrays.asList("<y>");
        if (args.length == 3) return Arrays.asList("<z>");
        if (args.length == 4) return Bukkit.getWorlds().stream().map(World::getName).collect(Collectors.toList());
        return Arrays.asList();
    }
}
