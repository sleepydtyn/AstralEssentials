package com.astral.itemmaker;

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
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.stream.Collectors;

public class ItemMakerManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final NamespacedKey customItemKey;
    private final Map<UUID, Inventory> viewingInventories = new HashMap<>();
    
    public ItemMakerManager(AstralEssentials plugin) {
        this.plugin = plugin;
        this.customItemKey = new NamespacedKey(plugin, "custom_item");
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();

        switch (cmd) {
            case "itemmaker":
                return handleItemMaker(sender, args);
            case "repair":
                return handleRepair(sender, args);
            case "restock":
                return handleRestock(sender, args);
            case "invsee":
                return handleInvSee(sender, args);
            case "durability":
            case "dura":
                return handleDurability(sender, args);
            default:
                return false;
        }
    }
    
    private boolean handleItemMaker(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.item")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        openItemMakerGUI(player);
        return true;
    }
    
    private boolean handleRepair(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.item")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length > 0 && args[0].equalsIgnoreCase("all")) {
            // Repair all
            int repaired = 0;
            for (ItemStack item : player.getInventory().getContents()) {
                if (item != null && isRepairable(item)) {
                    item.setDurability((short) 0);
                    repaired++;
                }
            }
            player.sendMessage(ChatColor.GREEN + "✓ Repaired " + repaired + " item(s)");
            player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 1.0f, 1.0f);
        } else {
            // Repair held item
            ItemStack item = player.getInventory().getItemInMainHand();
            if (item.getType() == Material.AIR) {
                player.sendMessage(ChatColor.RED + "Hold an item to repair!");
                return true;
            }
            if (isRepairable(item)) {
                item.setDurability((short) 0);
                player.sendMessage(ChatColor.GREEN + "✓ Item repaired");
                player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_USE, 1.0f, 1.0f);
            } else {
                player.sendMessage(ChatColor.RED + "This item cannot be repaired");
            }
        }
        
        return true;
    }
    
    private boolean handleRestock(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.item")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        int restocked = 0;
        
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getMaxStackSize() > 1) {
                int current = item.getAmount();
                int max = item.getMaxStackSize();
                if (current < max) {
                    item.setAmount(max);
                    restocked++;
                }
            }
        }
        
        player.sendMessage(ChatColor.GREEN + "✓ Restocked " + restocked + " stack(s) to max");
        return true;
    }
    
    private boolean handleInvSee(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        if (args.length < 1) {
            sender.sendMessage(ChatColor.RED + "Usage: /invsee <player>");
            return true;
        }
        
        Player target = Bukkit.getPlayer(args[0]);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "Player not found.");
            return true;
        }
        
        Player player = (Player) sender;
        openInvSeeGUI(player, target);
        return true;
    }
    
    private void openItemMakerGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.BLACK + "Item Creation GUI");
        
        // Enchantment station
        ItemStack enchant = createItem(Material.ENCHANTING_TABLE, ChatColor.LIGHT_PURPLE + "Enchantment Station",
            "Apply custom enchantments");
        gui.setItem(10, enchant);
        
        // Upgrade station
        ItemStack upgrade = createItem(Material.ANVIL, ChatColor.GOLD + "Upgrade Station",
            "Upgrade tools/armor to next tier");
        gui.setItem(12, upgrade);
        
        // Trim maker
        ItemStack trim = createItem(Material.SMITHING_TABLE, ChatColor.YELLOW + "Trim Maker",
            "Apply armor trims");
        gui.setItem(14, trim);
        
        // Name & Lore
        ItemStack nameLore = createItem(Material.NAME_TAG, ChatColor.AQUA + "Name & Lore",
            "Edit item name and description");
        gui.setItem(16, nameLore);
        
        // Repair
        ItemStack repair = createItem(Material.IRON_PICKAXE, ChatColor.GREEN + "Repair Item",
            "Fix durability instantly");
        gui.setItem(37, repair);
        
        // Repair All
        ItemStack repairAll = createItem(Material.DIAMOND_PICKAXE, ChatColor.GREEN + "Repair All",
            "Repair entire inventory");
        gui.setItem(38, repairAll);
        
        // Restock
        ItemStack restock = createItem(Material.CHEST, ChatColor.BLUE + "Restock",
            "Fill stacks to maximum");
        gui.setItem(40, restock);
        
        // Clear custom
        ItemStack clear = createItem(Material.BARRIER, ChatColor.RED + "Clear Custom Data",
            "Remove all custom NBT");
        gui.setItem(42, clear);
        
        // Placeholder for item input
        ItemStack placeholder = createItem(Material.RED_STAINED_GLASS_PANE, ChatColor.RED + "Place Item Here",
            "Put the item you want to modify");
        gui.setItem(25, placeholder);
        
        // Fill rest
        for (int i = 0; i < 54; i++) {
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
    
    private void openInvSeeGUI(Player viewer, Player target) {
        Inventory inv = Bukkit.createInventory(null, 54, ChatColor.BLACK + target.getName() + "'s Inventory");
        
        // Copy target inventory
        ItemStack[] contents = target.getInventory().getContents();
        for (int i = 0; i < contents.length && i < 54; i++) {
            if (contents[i] != null) {
                inv.setItem(i, contents[i].clone());
            }
        }
        
        viewingInventories.put(viewer.getUniqueId(), inv);
        viewer.openInventory(inv);
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        String title = event.getView().getTitle();
        if (!title.contains("Item Creation") && !title.contains("'s Inventory")) return;
        
        if (title.contains("'s Inventory")) {
            // Allow editing in invsee
            return;
        }
        
        event.setCancelled(true);
        
        Player player = (Player) event.getWhoClicked();
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        
        String name = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());
        
        switch (name) {
            case "Repair Item":
                player.performCommand("repair");
                player.closeInventory();
                break;
            case "Repair All":
                player.performCommand("repair all");
                player.closeInventory();
                break;
            case "Restock":
                player.performCommand("restock");
                player.closeInventory();
                break;
            case "Enchantment Station":
                player.sendMessage(ChatColor.YELLOW + "Place item in slot and use /enchant");
                break;
            case "Upgrade Station":
                player.sendMessage(ChatColor.YELLOW + "Supported items: Swords, Pickaxes, Axes, Shovels, Hoes, Armor");
                break;
        }
    }
    
    private boolean isRepairable(ItemStack item) {
        return item.getType().getMaxDurability() > 0;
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

    private boolean handleDurability(CommandSender sender, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /durability <set|add|remove> <amount>");
            return true;
        }

        Player player = (Player) sender;
        ItemStack item = player.getInventory().getItemInMainHand();

        if (item.getType().isAir()) {
            sender.sendMessage(ChatColor.RED + "You must hold an item in your hand!");
            return true;
        }

        if (!item.getType().isItem() || item.getType().getMaxDurability() == 0) {
            sender.sendMessage(ChatColor.RED + "This item doesn't have durability!");
            return true;
        }

        String action = args[0].toLowerCase();
        int amount;
        try {
            amount = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid amount.");
            return true;
        }

        int maxDurability = item.getType().getMaxDurability();
        int currentDamage = item.getDurability();
        int newDamage;

        switch (action) {
            case "set":
                newDamage = Math.max(0, Math.min(amount, maxDurability));
                item.setDurability((short) newDamage);
                sender.sendMessage(ChatColor.GREEN + "✓ Set durability to " + newDamage + "/" + maxDurability);
                break;
            case "add":
                newDamage = Math.max(0, currentDamage - amount);
                item.setDurability((short) newDamage);
                sender.sendMessage(ChatColor.GREEN + "✓ Added " + amount + " durability");
                break;
            case "remove":
                newDamage = Math.min(maxDurability, currentDamage + amount);
                item.setDurability((short) newDamage);
                sender.sendMessage(ChatColor.GREEN + "✓ Removed " + amount + " durability");
                break;
            default:
                sender.sendMessage(ChatColor.RED + "Invalid action. Use: set, add, or remove");
                return true;
        }

        // Update item in hand
        player.getInventory().setItemInMainHand(item);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("repair")) {
            if (args.length == 1) {
                return Arrays.asList("all");
            }
        }
        if (command.getName().equalsIgnoreCase("invsee")) {
            if (args.length == 1) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
            }
        }
        if (command.getName().equalsIgnoreCase("durability") || command.getName().equalsIgnoreCase("dura")) {
            if (args.length == 1) {
                return Arrays.asList("set", "add", "remove");
            }
            if (args.length == 2) {
                return Arrays.asList("1", "10", "50", "100", "500", "1000");
            }
        }
        return Arrays.asList();
    }
}
