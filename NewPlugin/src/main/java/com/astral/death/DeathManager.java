package com.astral.death;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class DeathManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Map<UUID, DeathMode> playerDeathModes = new HashMap<>();
    private final Map<UUID, String> playerDeathSounds = new HashMap<>();
    
    public enum DeathMode {
        SPECTATE("Spectate", "Enter spectator mode on death"),
        KICK("Kick", "Get kicked from server"),
        NONE("None", "Normal vanilla death");
        
        private final String display;
        private final String description;
        
        DeathMode(String display, String description) {
            this.display = display;
            this.description = description;
        }
        
        public String getDisplay() { return display; }
        public String getDescription() { return description; }
        
        public static DeathMode fromString(String str) {
            try {
                return valueOf(str.toUpperCase());
            } catch (Exception e) {
                return NONE;
            }
        }
    }
    
    public DeathManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.death")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }
        
        Player player = (Player) sender;
        
        if (args.length == 0) {
            showCurrentSettings(player);
            return true;
        }
        
        String action = args[0].toLowerCase();
        
        switch (action) {
            case "spectate":
                setDeathMode(player, DeathMode.SPECTATE);
                break;
            case "kick":
                setDeathMode(player, DeathMode.KICK);
                break;
            case "none":
                setDeathMode(player, DeathMode.NONE);
                break;
            case "sound":
                if (args.length > 1) {
                    if (args[1].equalsIgnoreCase("gui")) {
                        openSoundGUI(player);
                    } else if (args[1].equalsIgnoreCase("none")) {
                        playerDeathSounds.remove(player.getUniqueId());
                        player.sendMessage(ChatColor.GREEN + "✓ Death sound disabled");
                    } else if (args[1].equalsIgnoreCase("list")) {
                        listSounds(player);
                    } else {
                        String sound = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                        setDeathSound(player, sound);
                    }
                } else {
                    player.sendMessage(ChatColor.RED + "Usage: /ondeath sound <gui|none|list|<sound>>");
                }
                break;
            default:
                player.sendMessage(ChatColor.RED + "Usage: /ondeath <spectate|kick|none|sound>");
        }
        
        return true;
    }
    
    private void setDeathMode(Player player, DeathMode mode) {
        playerDeathModes.put(player.getUniqueId(), mode);
        player.sendMessage(ChatColor.GREEN + "✓ Death mode set to: " + ChatColor.WHITE + mode.getDisplay());
        player.sendMessage(ChatColor.GRAY + mode.getDescription());
    }
    
    private void setDeathSound(Player player, String sound) {
        playerDeathSounds.put(player.getUniqueId(), sound);
        player.sendMessage(ChatColor.GREEN + "✓ Death sound set to: " + ChatColor.WHITE + sound);
        
        // Play preview
        try {
            Sound s = Sound.valueOf(sound.toUpperCase());
            player.playSound(player.getLocation(), s, 1.0f, 1.0f);
        } catch (IllegalArgumentException e) {
            player.sendMessage(ChatColor.YELLOW + "⚠ Sound not found. Use /ondeath sound gui to pick");
        }
    }
    
    private void openSoundGUI(Player player) {
        Inventory gui = Bukkit.createInventory(null, 54, ChatColor.BLACK + "Death Sound Picker");
        
        Sound[] sounds = {
            Sound.ENTITY_PLAYER_DEATH, Sound.ENTITY_WITHER_DEATH, Sound.ENTITY_DRAGON_DEATH,
            Sound.ENTITY_VILLAGER_DEATH, Sound.ENTITY_ZOMBIE_DEATH, Sound.ENTITY_SKELETON_DEATH,
            Sound.ENTITY_CREEPER_DEATH, Sound.ENTITY_SPIDER_DEATH, Sound.ENTITY_ENDERMAN_DEATH,
            Sound.ENTITY_GHAST_DEATH, Sound.ENTITY_SLIME_DEATH, Sound.ENTITY_MAGMA_CUBE_DEATH,
            Sound.ENTITY_BLAZE_DEATH, Sound.ENTITY_WITCH_DEATH, Sound.ENTITY_GUARDIAN_DEATH,
            Sound.ENTITY_ELDER_GUARDIAN_DEATH, Sound.ENTITY_ENDER_DRAGON_DEATH, Sound.ENTITY_IRON_GOLEM_DEATH
        };
        
        for (int i = 0; i < sounds.length && i < 54; i++) {
            ItemStack item = new ItemStack(Material.NOTE_BLOCK);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                String name = sounds[i].name().replace("_", " ");
                meta.setDisplayName(ChatColor.YELLOW + name);
                meta.setLore(Arrays.asList(
                    ChatColor.GRAY + "Click to preview and select",
                    "",
                    ChatColor.GREEN + "✓ Set as death sound"
                ));
                item.setItemMeta(meta);
            }
            gui.setItem(i, item);
        }
        
        player.openInventory(gui);
    }
    
    private void listSounds(Player player) {
        player.sendMessage(ChatColor.AQUA + "=== Available Death Sounds ===");
        String[] sounds = {"ENTITY_PLAYER_DEATH", "ENTITY_WITHER_DEATH", "ENTITY_DRAGON_DEATH",
            "ENTITY_VILLAGER_DEATH", "ENTITY_ZOMBIE_DEATH", "ENTITY_SKELETON_DEATH",
            "ENTITY_CREEPER_DEATH", "ENTITY_SPIDER_DEATH", "ENTITY_ENDERMAN_DEATH"};
        for (String sound : sounds) {
            player.sendMessage(ChatColor.GRAY + "- " + sound);
        }
        player.sendMessage(ChatColor.GRAY + "Use /ondeath sound <name> or /ondeath sound gui");
    }
    
    private void showCurrentSettings(Player player) {
        DeathMode mode = playerDeathModes.getOrDefault(player.getUniqueId(), DeathMode.NONE);
        String sound = playerDeathSounds.get(player.getUniqueId());
        
        player.sendMessage(ChatColor.AQUA + "=== Death Settings ===");
        player.sendMessage(ChatColor.GRAY + "Current mode: " + ChatColor.YELLOW + mode.getDisplay());
        player.sendMessage(ChatColor.GRAY + mode.getDescription());
        player.sendMessage(ChatColor.GRAY + "Sound: " + (sound != null ? ChatColor.YELLOW + sound : ChatColor.GRAY + "None (vanilla)"));
        player.sendMessage(ChatColor.GRAY + "Usage: /ondeath <spectate|kick|none>");
        player.sendMessage(ChatColor.GRAY + "Usage: /ondeath sound <gui|none|list|<sound>>");
    }
    
    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        DeathMode mode = playerDeathModes.getOrDefault(player.getUniqueId(), DeathMode.NONE);
        String soundName = playerDeathSounds.get(player.getUniqueId());
        
        // Play custom death sound
        if (soundName != null) {
            try {
                Sound sound = Sound.valueOf(soundName.toUpperCase());
                player.getWorld().playSound(player.getLocation(), sound, 1.0f, 1.0f);
            } catch (IllegalArgumentException e) {
                // Ignore invalid sound
            }
        }
        
        // Apply death mode
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                switch (mode) {
                    case SPECTATE:
                        player.setGameMode(GameMode.SPECTATOR);
                        player.sendMessage(ChatColor.GRAY + "You died! Spectator mode enabled.");
                        break;
                    case KICK:
                        player.kickPlayer(ChatColor.RED + "You died!");
                        Bukkit.broadcastMessage(ChatColor.YELLOW + player.getName() + " died and was kicked");
                        break;
                    case NONE:
                    default:
                        // Normal vanilla death
                        break;
                }
            }
        }.runTaskLater(plugin, 1);
    }
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!event.getView().getTitle().equals(ChatColor.BLACK + "Death Sound Picker")) return;
        
        event.setCancelled(true);
        
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        
        Player player = (Player) event.getWhoClicked();
        String soundName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName()).replace(" ", "_").toUpperCase();
        
        // Preview
        try {
            Sound sound = Sound.valueOf(soundName);
            player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
        } catch (IllegalArgumentException e) {
            // Ignore
        }
        
        playerDeathSounds.put(player.getUniqueId(), soundName);
        player.sendMessage(ChatColor.GREEN + "✓ Death sound set to: " + ChatColor.WHITE + soundName);
        player.closeInventory();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("spectate", "kick", "none", "sound");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("sound")) {
            return Arrays.asList("gui", "none", "list", "ENTITY_PLAYER_DEATH", "ENTITY_WITHER_DEATH", "ENTITY_DRAGON_DEATH");
        }
        return Arrays.asList();
    }
}
