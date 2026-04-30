package com.astral.permission;

import com.astral.AstralEssentials;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.stream.Collectors;

public class PermissionManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Map<UUID, Set<String>> playerPermissions = new HashMap<>();
    private final Map<String, PermissionLevel> featurePermissions = new HashMap<>();
    
    public enum PermissionLevel {
        EVERYONE("§a✓ Everyone", "Anyone can use"),
        OP_ONLY("§6⚠ Op Only", "Operators only"),
        CUSTOM("§c⚡ Custom", "Requires permission");
        
        private final String display;
        private final String description;
        
        PermissionLevel(String display, String description) {
            this.display = display;
            this.description = description;
        }
        
        public String getDisplay() { return display; }
        public String getDescription() { return description; }
        
        public PermissionLevel next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }
    
    public PermissionManager(AstralEssentials plugin) {
        this.plugin = plugin;
        // Initialize default feature permissions
        featurePermissions.put("npc", PermissionLevel.CUSTOM);
        featurePermissions.put("kit", PermissionLevel.CUSTOM);
        featurePermissions.put("warp", PermissionLevel.EVERYONE);
        featurePermissions.put("pvp", PermissionLevel.OP_ONLY);
        featurePermissions.put("gamemode", PermissionLevel.OP_ONLY);
        featurePermissions.put("vanish", PermissionLevel.CUSTOM);
        featurePermissions.put("broadcast", PermissionLevel.OP_ONLY);
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (command.getName().equalsIgnoreCase("featureperms")) {
            if (sender instanceof Player) {
                openFeaturePermsGUI((Player) sender);
            }
            return true;
        }
        
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /seperm <grant|revoke|list|check> <player> [permission]");
            return true;
        }
        
        String action = args[0].toLowerCase();
        Player target = Bukkit.getPlayer(args[1]);
        
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }
        
        switch (action) {
            case "grant":
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /seperm grant <player> <permission>");
                    return true;
                }
                grantPermission(target, args[2]);
                sender.sendMessage(ChatColor.GREEN + "✓ Granted '" + args[2] + "' to " + target.getName());
                break;
            case "revoke":
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /seperm revoke <player> <permission>");
                    return true;
                }
                revokePermission(target, args[2]);
                sender.sendMessage(ChatColor.GREEN + "✓ Revoked '" + args[2] + "' from " + target.getName());
                break;
            case "list":
                listPermissions(sender, target);
                break;
            case "check":
                checkPermission(sender, target, args.length > 2 ? args[2] : "scripted.*");
                break;
            default:
                sender.sendMessage(ChatColor.RED + "Unknown action. Use grant, revoke, list, or check.");
        }
        
        return true;
    }
    
    private void grantPermission(Player player, String permission) {
        playerPermissions.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>()).add(permission.toLowerCase());
    }
    
    private void revokePermission(Player player, String permission) {
        Set<String> perms = playerPermissions.get(player.getUniqueId());
        if (perms != null) {
            perms.remove(permission.toLowerCase());
        }
    }
    
    private void listPermissions(CommandSender sender, Player target) {
        Set<String> perms = playerPermissions.getOrDefault(target.getUniqueId(), new HashSet<>());
        sender.sendMessage(ChatColor.AQUA + "=== Permissions for " + target.getName() + " ===");
        if (perms.isEmpty()) {
            sender.sendMessage(ChatColor.GRAY + "No custom permissions.");
        } else {
            perms.forEach(p -> sender.sendMessage(ChatColor.GRAY + "- " + p));
        }
    }
    
    private void checkPermission(CommandSender sender, Player target, String permission) {
        boolean has = target.hasPermission(permission) || 
            playerPermissions.getOrDefault(target.getUniqueId(), new HashSet<>()).contains(permission.toLowerCase());
        sender.sendMessage(ChatColor.AQUA + target.getName() + ChatColor.GRAY + " has '" + permission + "': " + 
            (has ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
    }
    
    private void openFeaturePermsGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.BLACK + "Feature Permissions");
        
        String[] features = {"npc", "kit", "warp", "pvp", "gamemode", "vanish", "broadcast", 
            "combat", "chat", "death", "voice", "team", "stasis", "player", "item"};
        
        Material[] icons = {Material.PLAYER_HEAD, Material.CHEST, Material.ENDER_PEARL, Material.DIAMOND_SWORD,
            Material.COMMAND_BLOCK, Material.POTION, Material.PAPER, Material.GOLDEN_APPLE, Material.BOOK,
            Material.SKELETON_SKULL, Material.BELL, Material.SHIELD, Material.FISHING_ROD, Material.ARMOR_STAND,
            Material.ANVIL};
        
        for (int i = 0; i < features.length && i < icons.length; i++) {
            PermissionLevel level = featurePermissions.getOrDefault(features[i], PermissionLevel.CUSTOM);
            ItemStack item = new ItemStack(icons[i]);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(ChatColor.YELLOW + features[i].toUpperCase());
                meta.setLore(Arrays.asList(
                    ChatColor.GRAY + "Click to cycle through:",
                    level.getDisplay(),
                    ChatColor.DARK_GRAY + level.getDescription(),
                    "",
                    ChatColor.GRAY + "Page: 1/2"
                ));
                item.setItemMeta(meta);
            }
            gui.setItem(i, item);
        }
        
        // Fill empty slots
        for (int i = features.length; i < 54; i++) {
            if (gui.getItem(i) == null) {
                ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
                ItemMeta meta = filler.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName(" ");
                    filler.setItemMeta(meta);
                }
                gui.setItem(i, filler);
            }
        }
        
        player.openInventory(gui);
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!event.getView().getTitle().equals(ChatColor.BLACK + "Feature Permissions")) return;
        
        event.setCancelled(true);
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        
        String featureName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName()).toLowerCase();
        PermissionLevel current = featurePermissions.getOrDefault(featureName, PermissionLevel.CUSTOM);
        PermissionLevel next = current.next();
        featurePermissions.put(featureName, next);
        
        // Update lore
        ItemMeta meta = clicked.getItemMeta();
        if (meta != null) {
            meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Click to cycle through:",
                next.getDisplay(),
                ChatColor.DARK_GRAY + next.getDescription(),
                "",
                ChatColor.GREEN + "✓ Changed!",
                ChatColor.GRAY + "Page: 1/2"
            ));
            clicked.setItemMeta(meta);
        }
        
        event.getWhoClicked().sendMessage(ChatColor.GREEN + "✓ '" + featureName + "' is now: " + next.getDisplay());
    }
    
    public PermissionLevel getFeaturePermission(String feature) {
        return featurePermissions.getOrDefault(feature, PermissionLevel.CUSTOM);
    }
    
    public boolean canUseFeature(Player player, String feature) {
        PermissionLevel level = getFeaturePermission(feature);
        
        switch (level) {
            case EVERYONE:
                return true;
            case OP_ONLY:
                return player.isOp();
            case CUSTOM:
            default:
                return player.hasPermission("scripted." + feature) || 
                    playerPermissions.getOrDefault(player.getUniqueId(), new HashSet<>()).contains("scripted." + feature);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("seperm")) {
            if (args.length == 1) {
                return Arrays.asList("grant", "revoke", "list", "check");
            }
            if (args.length == 2) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        return Arrays.asList();
    }
}
