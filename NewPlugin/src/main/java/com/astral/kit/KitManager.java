package com.astral.kit;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.stream.Collectors;

public class KitManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Map<String, Kit> kits = new HashMap<>();
    private final Map<String, String> kitPermissions = new HashMap<>();
    private final Map<UUID, Long> kitCooldowns = new HashMap<>();
    private final Map<UUID, String> editingKit = new HashMap<>();
    private final Map<UUID, KitCreationState> creationStates = new HashMap<>();
    
    public KitManager(AstralEssentials plugin) {
        this.plugin = plugin;
        loadKits();
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.kit")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            if (args.length >= 2 && args[0].equalsIgnoreCase("give")) {
                // Console can give kits
                Player target = Bukkit.getPlayer(args[1]);
                if (target != null && args.length >= 3) {
                    giveKit(target, args[2], sender);
                } else if (target != null && args.length == 2) {
                    giveKit(target, args[1], sender);
                }
                return true;
            }
            sender.sendMessage(ChatColor.RED + "Players only for this command.");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            openKitGUI(player);
            return true;
        }
        
        switch (args[0].toLowerCase()) {
            case "create":
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Usage: /kit create <name>");
                    return true;
                }
                startKitCreation(player, args[1]);
                break;
            case "manage":
                openKitManagementGUI(player);
                break;
            case "setperm":
                if (args.length < 3) {
                    player.sendMessage(ChatColor.RED + "Usage: /kit setperm <kit> <permission|Operator Only|Everyone|Custom Permission>");
                    return true;
                }
                setKitPermission(args[1], args[2]);
                player.sendMessage(ChatColor.GREEN + "✓ Kit permission updated.");
                break;
            case "give":
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Usage: /kit give <kit> [player]");
                    return true;
                }
                String kitName = args[1];
                Player target = args.length > 2 ? Bukkit.getPlayer(args[2]) : player;
                
                if (target == null) {
                    player.sendMessage(ChatColor.RED + "Player not found.");
                    return true;
                }
                giveKit(target, kitName, player);
                break;
            case "delete":
            case "remove":
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Usage: /kit delete <name>");
                    return true;
                }
                deleteKit(player, args[1]);
                break;
            case "save":
                saveCurrentKit(player);
                break;
            case "list":
                listKits(player);
                break;
            default:
                // Try to give kit by name
                if (kits.containsKey(args[0].toLowerCase())) {
                    giveKit(player, args[0], player);
                } else {
                    player.sendMessage(ChatColor.RED + "Unknown kit: " + args[0]);
                    player.sendMessage(ChatColor.GRAY + "Use /kit list to see available kits");
                }
        }
        
        return true;
    }
    
    private void startKitCreation(Player player, String name) {
        creationStates.put(player.getUniqueId(), new KitCreationState(name));
        
        player.sendMessage(ChatColor.AQUA + "=== Kit Creation: " + name + " ===");
        player.sendMessage(ChatColor.GRAY + "1. Put items in your inventory");
        player.sendMessage(ChatColor.GRAY + "2. Type /kit save when ready");
        player.sendMessage(ChatColor.GRAY + "3. Configure options in GUI");
        
        // Open the creation GUI
        openCreationGUI(player, name);
    }
    
    private void openCreationGUI(Player player, String kitName) {
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.BLACK + "Kit: " + kitName);
        
        // Fill with options
        ItemStack saveItem = createItem(Material.LIME_WOOL, ChatColor.GREEN + "✓ Save Kit", 
            "Click to save current inventory");
        ItemStack randomize = createItem(Material.CHEST, ChatColor.YELLOW + "Randomization", 
            "Click to enable randomization");
        ItemStack permItem = createItem(Material.NAME_TAG, ChatColor.AQUA + "Permission", 
            "Click to set who can claim");
        ItemStack cancel = createItem(Material.RED_WOOL, ChatColor.RED + "✕ Cancel", 
            "Cancel kit creation");
        
        gui.setItem(45, saveItem);
        gui.setItem(46, randomize);
        gui.setItem(47, permItem);
        gui.setItem(49, cancel);
        
        // Fill empty slots
        for (int i = 0; i < 45; i++) {
            if (gui.getItem(i) == null) {
                gui.setItem(i, new ItemStack(Material.AIR));
            }
        }
        
        player.openInventory(gui);
        editingKit.put(player.getUniqueId(), kitName);
    }
    
    private void openKitGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.BLACK + "Kits / Root");
        
        int slot = 0;
        for (Map.Entry<String, Kit> entry : kits.entrySet()) {
            if (slot >= 45) break;
            
            String kitName = entry.getKey();
            Kit kit = entry.getValue();
            
            ItemStack icon = new ItemStack(kit.getIcon());
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(ChatColor.YELLOW + kitName);
                List<String> lore = new ArrayList<>();
                lore.add(ChatColor.GRAY + "Items: " + kit.getItemCount());
                lore.add(ChatColor.GRAY + "Permission: " + kitPermissions.getOrDefault(kitName, "Everyone"));
                lore.add("");
                lore.add(ChatColor.GREEN + "Click to claim!");
                meta.setLore(lore);
                icon.setItemMeta(meta);
            }
            gui.setItem(slot++, icon);
        }
        
        // Fill rest
        for (int i = slot; i < 54; i++) {
            ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
            ItemMeta meta = filler.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(" ");
                filler.setItemMeta(meta);
            }
            gui.setItem(i, filler);
        }
        
        player.openInventory(gui);
    }
    
    private void openKitManagementGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.BLACK + "Kit Management");
        
        int slot = 0;
        for (String kitName : kits.keySet()) {
            if (slot >= 54) break;
            
            ItemStack icon = new ItemStack(Material.BOOK);
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(ChatColor.YELLOW + kitName);
                meta.setLore(Arrays.asList(
                    ChatColor.GRAY + "Left Click: Edit",
                    ChatColor.GRAY + "Right Click: Delete"
                ));
                icon.setItemMeta(meta);
            }
            gui.setItem(slot++, icon);
        }
        
        player.openInventory(gui);
    }
    
    private void giveKit(Player player, String kitName, CommandSender sender) {
        Kit kit = kits.get(kitName.toLowerCase());
        if (kit == null) {
            sender.sendMessage(ChatColor.RED + "Kit '" + kitName + "' not found.");
            return;
        }
        
        // Check permission
        String perm = kitPermissions.getOrDefault(kitName, "Everyone");
        if (!perm.equals("Everyone") && !player.hasPermission("scripted.kit." + kitName) && 
            !perm.equals("Operator Only") && !player.isOp()) {
            player.sendMessage(ChatColor.RED + "You don't have permission for this kit.");
            return;
        }
        
        // Check cooldown
        UUID pid = player.getUniqueId();
        if (kitCooldowns.containsKey(pid)) {
            long remaining = kitCooldowns.get(pid) - System.currentTimeMillis();
            if (remaining > 0) {
                player.sendMessage(ChatColor.RED + "Cooldown: " + (remaining / 1000) + "s remaining");
                return;
            }
        }
        
        // Give items
        for (ItemStack item : kit.getItems()) {
            if (item != null) {
                ItemStack toGive = item.clone();
                
                // Apply randomization if enabled
                if (kit.isRandomized()) {
                    toGive = randomizeItem(toGive, kit);
                }
                
                player.getInventory().addItem(toGive);
            }
        }
        
        // Set cooldown
        kitCooldowns.put(pid, System.currentTimeMillis() + (kit.getCooldownSeconds() * 1000L));
        
        player.sendMessage(ChatColor.GREEN + "✓ Received kit: " + ChatColor.WHITE + kitName);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
    }
    
    private ItemStack randomizeItem(ItemStack original, Kit kit) {
        ItemStack result = original.clone();
        
        // Randomize durability (for armor/tools)
        if (result.getType().isItem() && !result.getType().isBlock()) {
            // Randomize enchants
            for (Enchantment enc : result.getEnchantments().keySet()) {
                int level = result.getEnchantmentLevel(enc);
                int newLevel = Math.max(1, level + (int)(Math.random() * 3) - 1);
                result.addUnsafeEnchantment(enc, Math.min(newLevel, enc.getMaxLevel()));
            }
        }
        
        return result;
    }
    
    private void saveKit(Player player, String name) {
        ItemStack[] contents = player.getInventory().getContents();
        Kit kit = new Kit(name, contents, Material.CHEST);
        kits.put(name.toLowerCase(), kit);
        
        player.sendMessage(ChatColor.GREEN + "✓ Kit '" + name + "' saved!");
        player.sendMessage(ChatColor.GRAY + "Use /kit setperm to configure permissions");
    }
    
    private void setKitPermission(String kitName, String permission) {
        kitPermissions.put(kitName.toLowerCase(), permission);
    }
    
    private ItemStack createItem(Material mat, String name, String... lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(Arrays.asList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        String title = event.getView().getTitle();
        if (!title.startsWith(ChatColor.BLACK + "Kit")) return;
        
        event.setCancelled(true);
        
        Player player = (Player) event.getWhoClicked();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        
        String itemName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());
        
        if (title.contains("Kit Management")) {
            // Handle management clicks
            if (event.isRightClick()) {
                kits.remove(itemName.toLowerCase());
                player.sendMessage(ChatColor.GREEN + "✓ Kit deleted.");
                openKitManagementGUI(player);
            }
        } else if (title.equals(ChatColor.BLACK + "Kits / Root")) {
            // Give kit
            giveKit(player, itemName, player);
            player.closeInventory();
        } else if (title.startsWith(ChatColor.BLACK + "Kit: ")) {
            // Creation GUI
            if (itemName.equals("✓ Save Kit")) {
                String kitName = title.substring((ChatColor.BLACK + "Kit: ").length());
                saveKit(player, kitName);
                player.closeInventory();
            } else if (itemName.equals("✕ Cancel")) {
                creationStates.remove(player.getUniqueId());
                player.closeInventory();
                player.sendMessage(ChatColor.YELLOW + "Kit creation cancelled.");
            }
        }
    }
    
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getView().getTitle().startsWith(ChatColor.BLACK + "Kit: ")) {
            Player player = (Player) event.getPlayer();
            String kitName = editingKit.get(player.getUniqueId());
            if (kitName != null && creationStates.containsKey(player.getUniqueId())) {
                // Auto-save if they had items
                Inventory inv = event.getInventory();
                List<ItemStack> items = new ArrayList<>();
                for (int i = 0; i < 45; i++) {
                    ItemStack item = inv.getItem(i);
                    if (item != null && item.getType() != Material.AIR) {
                        items.add(item);
                    }
                }
                if (!items.isEmpty()) {
                    Kit kit = new Kit(kitName, items.toArray(new ItemStack[0]), Material.CHEST);
                    kits.put(kitName.toLowerCase(), kit);
                    player.sendMessage(ChatColor.GREEN + "✓ Kit '" + kitName + "' auto-saved!");
                }
                editingKit.remove(player.getUniqueId());
            }
        }
    }
    
    private void deleteKit(Player player, String name) {
        String key = name.toLowerCase();
        if (!kits.containsKey(key)) {
            player.sendMessage(ChatColor.RED + "Kit not found: " + name);
            return;
        }
        kits.remove(key);
        kitPermissions.remove(key);
        player.sendMessage(ChatColor.GREEN + "✓ Kit '" + name + "' deleted!");
    }
    
    private void saveCurrentKit(Player player) {
        UUID id = player.getUniqueId();
        if (!creationStates.containsKey(id)) {
            player.sendMessage(ChatColor.RED + "You are not creating a kit. Use /kit create <name> first.");
            return;
        }
        
        KitCreationState state = creationStates.get(id);
        String name = state.name;
        ItemStack[] contents = player.getInventory().getContents();
        Kit kit = new Kit(name, contents, Material.CHEST);
        kits.put(name.toLowerCase(), kit);
        kitPermissions.put(name.toLowerCase(), state.permission);
        
        creationStates.remove(id);
        player.closeInventory();
        player.sendMessage(ChatColor.GREEN + "✓ Kit '" + name + "' saved!");
    }
    
    private void listKits(Player player) {
        if (kits.isEmpty()) {
            player.sendMessage(ChatColor.YELLOW + "No kits available.");
            return;
        }
        
        player.sendMessage(ChatColor.AQUA + "=== Available Kits ===");
        for (String name : kits.keySet()) {
            String perm = kitPermissions.getOrDefault(name, "Everyone");
            player.sendMessage(ChatColor.GRAY + "- " + name + " (" + perm + ")");
        }
    }
    
    private void openKitGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.BLACK + "Kits / Root");
        
        int slot = 0;
        for (Kit kit : kits.values()) {
            if (slot >= 54) break;
            
            ItemStack display = new ItemStack(kit.getIcon());
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(ChatColor.GREEN + kit.getName());
                meta.setLore(Arrays.asList(
                    ChatColor.GRAY + "Click to claim",
                    ChatColor.GRAY + "Permission: " + kitPermissions.getOrDefault(kit.getName().toLowerCase(), "Everyone")
                ));
                display.setItemMeta(meta);
            }
            gui.setItem(slot++, display);
        }
        
        player.openInventory(gui);
    }
    
    private void openKitManagementGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.BLACK + "Kit Management");
        
        int slot = 0;
        for (Kit kit : kits.values()) {
            if (slot >= 54) break;
            
            ItemStack display = new ItemStack(kit.getIcon());
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(ChatColor.GREEN + kit.getName());
                meta.setLore(Arrays.asList(
                    ChatColor.GRAY + "Left-click: Edit",
                    ChatColor.GRAY + "Right-click: Delete",
                    ChatColor.GRAY + "Permission: " + kitPermissions.getOrDefault(kit.getName().toLowerCase(), "Everyone")
                ));
                display.setItemMeta(meta);
            }
            gui.setItem(slot++, display);
        }
        
        player.openInventory(gui);
    }
    
    private void loadKits() {
        // Load from config
        if (plugin.getConfig().contains("kits")) {
            for (String key : plugin.getConfig().getConfigurationSection("kits").getKeys(false)) {
                // Deserialize kit
            }
        }
    }
    
    private static class KitCreationState {
        final String name;
        boolean randomized = false;
        String permission = "Everyone";
        
        KitCreationState(String name) {
            this.name = name;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("create", "manage", "setperm", "give", "delete", "save", "list");
        }
        if (args.length == 2) {
            String subcmd = args[0].toLowerCase();
            if (subcmd.equals("give") || subcmd.equals("setperm") || subcmd.equals("delete")) {
                return new ArrayList<>(kits.keySet());
            }
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
        }
        return Arrays.asList();
    }
}
