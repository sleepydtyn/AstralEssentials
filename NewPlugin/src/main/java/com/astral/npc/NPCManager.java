package com.astral.npc;

import com.astral.AstralEssentials;
import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.api.npc.NPCRegistry;
// Note: Citizens traits imported dynamically via CitizensAPI
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

public class NPCManager implements CommandExecutor, Listener, TabCompleter {

    private final AstralEssentials plugin;
    private final Map<Integer, NPCEntity> npcs = new HashMap<>();
    private final Map<UUID, Integer> editingPlayers = new HashMap<>();
    private final Map<String, Integer> fakeTabCounts = new HashMap<>();
    private BukkitTask aiTask;
    private boolean citizensEnabled = false;

    public NPCManager(AstralEssentials plugin) {
        this.plugin = plugin;
        checkCitizens();
        if (citizensEnabled) {
            startCombatAITask();
        }
    }

    private void checkCitizens() {
        if (Bukkit.getPluginManager().getPlugin("Citizens") != null &&
            Bukkit.getPluginManager().getPlugin("Citizens").isEnabled()) {
            citizensEnabled = true;
            plugin.getLogger().info("Citizens integration enabled!");
        } else {
            plugin.getLogger().warning("Citizens plugin not found! NPC features will be disabled.");
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.npc")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (!citizensEnabled) {
            sender.sendMessage(ChatColor.RED + "NPC system requires Citizens plugin!");
            sender.sendMessage(ChatColor.GRAY + "Download from: https://ci.citizensnpcs.co/job/citizens2/");
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }

        Player player = (Player) sender;

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "spawn":
                String name = args.length > 1 ? String.join(" ", Arrays.copyOfRange(args, 1, args.length)) : "NPC";
                spawnNPC(player, name);
                break;
            case "target":
                handleTargetCommand(player, args);
                break;
            case "boundary":
                handleBoundaryCommand(player, args);
                break;
            case "equipment":
            case "equip":
                handleEquipmentCommand(player, args);
                break;
            case "skin":
                handleSkinCommand(player, args);
                break;
            case "remove":
                if (args.length > 1) {
                    removeNPCByName(player, args[1]);
                } else {
                    removeNPCLooking(player);
                }
                break;
            case "tphere":
                if (args.length > 1) {
                    teleportNPCToPlayer(player, args[1]);
                } else {
                    player.sendMessage(ChatColor.RED + "Usage: /npc tphere <name|id>");
                }
                break;
            case "respawn":
                if (args.length > 1 && args[1].equalsIgnoreCase("all")) {
                    respawnAllNPCs(player);
                } else {
                    respawnNPC(player, args.length > 1 ? args[1] : null);
                }
                break;
            case "list":
                listNPCs(player);
                break;
            case "tab":
                if (args.length > 1) {
                    handleTabCommand(player, args);
                } else {
                    player.sendMessage(ChatColor.RED + "Usage: /npc tab <count|clear|list> [args]");
                }
                break;
            case "ai":
                handleAICommand(player, args);
                break;
            case "look":
                handleLookCommand(player, args);
                break;
            case "edit":
                handleEditCommand(player, args);
                break;
            case "clear":
                handleClearCommand(player, args);
                break;
            case "fight":
                handleFightCommand(player, args);
                break;
            default:
                sendHelp(player);
        }

        return true;
    }

    private void spawnNPC(Player player, String name) {
        spawnNPC(player, name, player.getName());
    }

    private void spawnNPC(Player player, String name, String skinOwner) {
        Location loc = player.getLocation();

        NPCRegistry registry = CitizensAPI.getNPCRegistry();
        NPC npc = registry.createNPC(EntityType.PLAYER, name);

        npc.spawn(loc);

        // Set skin via metadata (compatible with Citizens 2.0.35)
        npc.data().setPersistent("player-skin-name", skinOwner);
        
        // Enable look close behavior via metadata
        npc.data().setPersistent("look-close", true);

        // Create wrapper
        NPCEntity npcEntity = new NPCEntity(npc.getId(), name, loc, skinOwner);
        npcs.put(npc.getId(), npcEntity);

        player.sendMessage(ChatColor.GREEN + "✓ Spawned Player NPC: " + ChatColor.WHITE + name);
        player.sendMessage(ChatColor.GRAY + "Skin: " + skinOwner + " (fetched from Mojang)");
        player.sendMessage(ChatColor.GRAY + "Use /npc skin to change skin, /npc remove to delete");
    }

    @EventHandler
    public void onNPCInteract(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        org.bukkit.entity.Entity entity = event.getRightClicked();

        // Check if this is a Citizens NPC
        NPC npc = CitizensAPI.getNPCRegistry().getNPC(entity);
        if (npc == null) return;

        // Find our wrapper
        NPCEntity npcEntity = npcs.get(npc.getId());
        if (npcEntity == null) return;

        event.setCancelled(true);

        if (editingPlayers.containsKey(player.getUniqueId())) {
            openEditGUI(player, npc.getId());
        } else {
            handleNPCClick(player, npcEntity);
        }
    }

    private void handleNPCClick(Player player, NPCEntity npc) {
        // Execute command if set
        if (npc.getCommand() != null && !npc.getCommand().isEmpty()) {
            String cmd = npc.getCommand().replace("%player%", player.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        }

        // Give kit if set
        if (npc.getKitName() != null && !npc.getKitName().isEmpty()) {
            player.performCommand("kit give " + npc.getKitName() + " " + player.getName());
        }

        // Make NPC look at player
        NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npc.getId());
        if (citizensNPC != null && citizensNPC.isSpawned()) {
            citizensNPC.faceLocation(player.getLocation());
        }

        player.sendMessage(ChatColor.GRAY + "You interacted with " + npc.getName());
    }

    private void openEditGUI(Player player, int npcId) {
        NPCEntity npc = npcs.get(npcId);
        if (npc == null) return;

        player.sendMessage(ChatColor.AQUA + "=== NPC Control: " + npc.getName() + " ===");
        player.sendMessage(ChatColor.GRAY + "[1] Change Skin - /npc skin " + npc.getName() + " <player>");
        player.sendMessage(ChatColor.GRAY + "[2] Change Name - Citizens /npc rename command");
        player.sendMessage(ChatColor.GRAY + "[3] Set Command - Configure in data");
        player.sendMessage(ChatColor.GRAY + "[4] Toggle Behavior - /npc ai " + npc.getName() + " <type>");
        player.sendMessage(ChatColor.GRAY + "[5] Give Kit - Configure in data");
        player.sendMessage(ChatColor.GRAY + "[✖] Delete NPC - /npc remove " + npc.getName());

        editingPlayers.put(player.getUniqueId(), npcId);
    }

    private void removeNPCLooking(Player player) {
        NPC target = null;
        double closestDist = 5.0;

        for (NPC npc : CitizensAPI.getNPCRegistry()) {
            if (!npc.isSpawned()) continue;
            double dist = npc.getEntity().getLocation().distance(player.getLocation());
            if (dist < closestDist) {
                closestDist = dist;
                target = npc;
            }
        }

        if (target != null) {
            npcs.remove(target.getId());
            target.destroy();
            player.sendMessage(ChatColor.GREEN + "✓ Removed NPC.");
        } else {
            player.sendMessage(ChatColor.RED + "No NPC found nearby.");
        }
    }

    private void removeNPCByName(Player player, String name) {
        int removed = 0;
        Iterator<Map.Entry<Integer, NPCEntity>> it = npcs.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, NPCEntity> entry = it.next();
            if (entry.getValue().getName().equalsIgnoreCase(name)) {
                NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(entry.getKey());
                if (citizensNPC != null) {
                    citizensNPC.destroy();
                }
                it.remove();
                removed++;
            }
        }
        player.sendMessage(ChatColor.GREEN + "✓ Removed " + removed + " NPC(s) named '" + name + "'");
    }

    private void teleportNPCToPlayer(Player player, String nameOrId) {
        for (Map.Entry<Integer, NPCEntity> entry : npcs.entrySet()) {
            if (entry.getValue().getName().equalsIgnoreCase(nameOrId) ||
                String.valueOf(entry.getKey()).startsWith(nameOrId)) {
                NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(entry.getKey());
                if (citizensNPC != null && citizensNPC.isSpawned()) {
                    citizensNPC.teleport(player.getLocation(), org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN);
                    player.sendMessage(ChatColor.GREEN + "✓ Teleported NPC '" + entry.getValue().getName() + "' to you.");
                } else {
                    player.sendMessage(ChatColor.RED + "NPC is not spawned.");
                }
                return;
            }
        }
        player.sendMessage(ChatColor.RED + "NPC not found.");
    }

    private void respawnNPC(Player player, String nameOrId) {
        for (Map.Entry<Integer, NPCEntity> entry : npcs.entrySet()) {
            if (nameOrId == null || entry.getValue().getName().equalsIgnoreCase(nameOrId) ||
                String.valueOf(entry.getKey()).startsWith(nameOrId)) {
                NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(entry.getKey());
                if (citizensNPC == null || !citizensNPC.isSpawned()) {
                    // Respawn at saved location
                    NPCEntity npc = entry.getValue();
                    Location loc = npc.getLocation();

                    NPC newNPC = CitizensAPI.getNPCRegistry().createNPC(EntityType.PLAYER, npc.getName());
                    newNPC.spawn(loc);

                    // Set skin via metadata (compatible with Citizens 2.0.35)
                    newNPC.data().setPersistent("player-skin-name", npc.getSkinOwner());
                    
                    // Enable look close behavior via metadata
                    newNPC.data().setPersistent("look-close", true);

                    // Update ID
                    npcs.remove(entry.getKey());
                    npcs.put(newNPC.getId(), new NPCEntity(newNPC.getId(), npc.getName(), loc, npc.getSkinOwner()));

                    player.sendMessage(ChatColor.GREEN + "✓ Respawned NPC: " + npc.getName());
                } else {
                    player.sendMessage(ChatColor.YELLOW + "NPC already exists.");
                }
                return;
            }
        }
        player.sendMessage(ChatColor.RED + "NPC not found.");
    }

    private void respawnAllNPCs(Player player) {
        int respawned = 0;
        List<Integer> toRemove = new ArrayList<>();
        List<NPCEntity> toRespawn = new ArrayList<>();

        for (Map.Entry<Integer, NPCEntity> entry : npcs.entrySet()) {
            NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(entry.getKey());
            if (citizensNPC == null || !citizensNPC.isSpawned()) {
                toRemove.add(entry.getKey());
                toRespawn.add(entry.getValue());
            }
        }

        for (int id : toRemove) {
            npcs.remove(id);
        }

        for (NPCEntity npc : toRespawn) {
            Location loc = npc.getLocation();
            NPC newNPC = CitizensAPI.getNPCRegistry().createNPC(EntityType.PLAYER, npc.getName());
            newNPC.spawn(loc);

            // Set skin via metadata (compatible with Citizens 2.0.35)
            newNPC.data().setPersistent("player-skin-name", npc.getSkinOwner());
            
            // Enable look close behavior via metadata
            newNPC.data().setPersistent("look-close", true);

            npcs.put(newNPC.getId(), new NPCEntity(newNPC.getId(), npc.getName(), loc, npc.getSkinOwner()));
            respawned++;
        }

        player.sendMessage(ChatColor.GREEN + "✓ Respawned " + respawned + " NPC(s).");
    }

    private void listNPCs(Player player) {
        if (npcs.isEmpty()) {
            player.sendMessage(ChatColor.YELLOW + "No NPCs on this server.");
            return;
        }
        player.sendMessage(ChatColor.AQUA + "=== Active NPCs ===");
        for (NPCEntity npc : npcs.values()) {
            NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npc.getId());
            String status = (citizensNPC != null && citizensNPC.isSpawned()) ?
                ChatColor.GREEN + "[Spawned]" : ChatColor.RED + "[Despawned]";
            Location loc = npc.getLocation();
            player.sendMessage(status + ChatColor.GRAY + " - " + npc.getName() +
                ChatColor.DARK_GRAY + " (ID: " + npc.getId() + ")" +
                ChatColor.GRAY + " at " + String.format("%.0f, %.0f, %.0f", loc.getX(), loc.getY(), loc.getZ()));
        }
    }

    private void handleTabCommand(Player player, String[] args) {
        switch (args[1].toLowerCase()) {
            case "count":
                if (args.length > 2) {
                    try {
                        int count = Integer.parseInt(args[2]);
                        fakeTabCounts.put(player.getWorld().getName(), count);
                        player.sendMessage(ChatColor.GREEN + "✓ Fake tab count set to " + count);
                    } catch (NumberFormatException e) {
                        player.sendMessage(ChatColor.RED + "Invalid number.");
                    }
                }
                break;
            case "clear":
                fakeTabCounts.clear();
                player.sendMessage(ChatColor.GREEN + "✓ Fake tab players cleared.");
                break;
            case "list":
                player.sendMessage(ChatColor.AQUA + "=== Fake Tab Configuration ===");
                fakeTabCounts.forEach((world, count) ->
                    player.sendMessage(ChatColor.GRAY + "- " + world + ": " + count + " fake players"));
                break;
            default:
                player.sendMessage(ChatColor.RED + "Usage: /npc tab <count|clear|list>");
        }
    }

    public void runDiagnostic(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "=== NPC Diagnostic ===");
        sender.sendMessage(ChatColor.GRAY + "Citizens Enabled: " + (citizensEnabled ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
        sender.sendMessage(ChatColor.GRAY + "Total NPCs: " + npcs.size());
        sender.sendMessage(ChatColor.GRAY + "Editing players: " + editingPlayers.size());

        int spawned = 0;
        int despawned = 0;
        for (NPCEntity npc : npcs.values()) {
            NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npc.getId());
            if (citizensNPC != null && citizensNPC.isSpawned()) {
                spawned++;
            } else {
                despawned++;
            }
        }

        sender.sendMessage(ChatColor.GRAY + "Spawned: " + ChatColor.GREEN + spawned);
        sender.sendMessage(ChatColor.GRAY + "Despawned: " + (despawned > 0 ? ChatColor.YELLOW : ChatColor.GREEN) + despawned);

        if (!citizensEnabled) {
            sender.sendMessage(ChatColor.RED + "⚠ Citizens plugin is not installed or enabled!");
            sender.sendMessage(ChatColor.GRAY + "Download from: https://ci.citizensnpcs.co/job/citizens2/");
        }
    }

    public void cleanup() {
        npcs.clear();
        editingPlayers.clear();
    }

    private void sendHelp(Player player) {
        player.sendMessage(ChatColor.AQUA + "=== NPC Commands ===");
        player.sendMessage(ChatColor.GRAY + "/npc spawn <name> - Create NPC");
        player.sendMessage(ChatColor.GRAY + "/npc edit <npc> <name|skin> <value> - Edit NPC");
        player.sendMessage(ChatColor.GRAY + "/npc remove [name] - Remove NPC");
        player.sendMessage(ChatColor.GRAY + "/npc clear - Remove ALL NPCs");
        player.sendMessage(ChatColor.GRAY + "/npc list - List all NPCs");
        player.sendMessage(ChatColor.GRAY + "/npc fight <npc> [target] - Make NPC fight");
        player.sendMessage(ChatColor.GRAY + "/npc tphere [name|id] - Teleport NPC to you");
        player.sendMessage(ChatColor.GRAY + "/npc respawn [all] - Respawn dead/stuck NPCs");
        player.sendMessage(ChatColor.GRAY + "/npc skin <npc> <player> - Change NPC skin");
        player.sendMessage(ChatColor.GRAY + "/npc equip <npc> <slot> - Equip item to NPC");
        player.sendMessage(ChatColor.GRAY + "/npc look <npc> <true|false> - Toggle look-at-player");
        player.sendMessage(ChatColor.AQUA + "=== Combat Commands ===");
        player.sendMessage(ChatColor.GRAY + "/npc ai <npc> [behavior] [on|off] - Set AI behavior");
        player.sendMessage(ChatColor.GRAY + "  Behaviors: stationary, wander, patrol, guard, target, aggressive");
        player.sendMessage(ChatColor.GRAY + "/npc target <npc> <player|clear> - Set target player");
        player.sendMessage(ChatColor.GRAY + "/npc boundary <set|clear> <npc> [radius] - Set movement boundary");
        player.sendMessage(ChatColor.GRAY + "/se npcdiag - Run full diagnostic");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!citizensEnabled) return Arrays.asList();

        if (args.length == 1) {
            return Arrays.asList("spawn", "edit", "remove", "clear", "list", "tphere", "respawn", "fight", "tab", "ai", "look", "skin", "equip", "boundary", "target");
        }

        if (args.length == 2) {
            String subcmd = args[0].toLowerCase();
            if (subcmd.equals("remove") || subcmd.equals("tphere") || subcmd.equals("respawn") ||
                subcmd.equals("skin") || subcmd.equals("equip") || subcmd.equals("look") ||
                subcmd.equals("boundary") || subcmd.equals("target") || subcmd.equals("ai") ||
                subcmd.equals("edit") || subcmd.equals("fight")) {
                return new ArrayList<>(npcs.values().stream().map(NPCEntity::getName).collect(java.util.stream.Collectors.toList()));
            }
            if (subcmd.equals("clear")) {
                return Arrays.asList("confirm");
            }
            if (subcmd.equals("tab")) {
                return Arrays.asList("count", "clear", "list");
            }
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("look")) {
            return Arrays.asList("true", "false");
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("equip")) {
            return Arrays.asList("hand", "offhand", "head", "chest", "legs", "feet");
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("ai")) {
            return Arrays.asList("stationary", "wander", "patrol", "guard", "target", "aggressive", "on", "off");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("edit")) {
            return Arrays.asList("name", "skin");
        }

        if (args.length == 4 && args[0].equalsIgnoreCase("ai")) {
            return Arrays.asList("on", "off");
        }

        return Arrays.asList();
    }

    private void handleAICommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /npc ai <name> [behavior] [on|off]");
            player.sendMessage(ChatColor.GRAY + "Behaviors: stationary, wander, patrol, guard, target, aggressive");
            player.sendMessage(ChatColor.GRAY + "  guard - Attacks players in aggro range");
            player.sendMessage(ChatColor.GRAY + "  target - Attacks specific player (use /npc target)");
            player.sendMessage(ChatColor.GRAY + "  aggressive - Attacks any nearby player");
            return;
        }

        String npcName = args[1];
        NPCEntity npc = findNPCByName(npcName);

        if (npc == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + npcName);
            return;
        }

        NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npc.getId());
        if (citizensNPC == null) {
            player.sendMessage(ChatColor.RED + "NPC not found in Citizens registry.");
            return;
        }

        if (args.length == 2) {
            // Show current status
            player.sendMessage(ChatColor.AQUA + "=== AI Status: " + npc.getName() + " ===");
            player.sendMessage(ChatColor.GRAY + "Behavior: " + ChatColor.YELLOW + npc.getAIBehavior().getDisplay());
            player.sendMessage(ChatColor.GRAY + "Enabled: " + (npc.isBehaviorEnabled() ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
            player.sendMessage(ChatColor.GRAY + "Attack Damage: " + npc.getAttackDamage());
            player.sendMessage(ChatColor.GRAY + "Attack Range: " + npc.getAttackRange() + " blocks");
            player.sendMessage(ChatColor.GRAY + "Aggro Range: " + npc.getAggroRange() + " blocks");
            player.sendMessage(ChatColor.GRAY + "Target: " + (npc.getTargetPlayer() != null ? Bukkit.getPlayer(npc.getTargetPlayer()) != null ? Bukkit.getPlayer(npc.getTargetPlayer()).getName() : "Offline" : "None"));
            player.sendMessage(ChatColor.GRAY + "");
            player.sendMessage(ChatColor.GRAY + "Set behavior: /npc ai " + npcName + " <behavior> [on|off]");
            return;
        }

        // Set behavior
        String behaviorStr = args[2].toUpperCase();
        NPCEntity.AIBehavior behavior;
        try {
            behavior = NPCEntity.AIBehavior.valueOf(behaviorStr);
        } catch (IllegalArgumentException e) {
            player.sendMessage(ChatColor.RED + "Invalid behavior. Available: stationary, wander, patrol, guard, target, aggressive");
            return;
        }

        npc.setAIBehavior(behavior);

        // Enable/disable
        if (args.length > 3) {
            boolean enabled = args[3].equalsIgnoreCase("on");
            npc.setBehaviorEnabled(enabled);
        } else {
            npc.setBehaviorEnabled(true); // Default to enabled when setting behavior
        }

        // Update location to current position
        if (citizensNPC.isSpawned()) {
            npc.setLocation(citizensNPC.getEntity().getLocation());
            npc.setPatrolCenter(citizensNPC.getEntity().getLocation().clone());
        }

        player.sendMessage(ChatColor.GREEN + "✓ Set " + npc.getName() + " AI to: " + ChatColor.YELLOW + behavior.getDisplay());
        player.sendMessage(ChatColor.GRAY + "Enabled: " + (npc.isBehaviorEnabled() ? "Yes" : "No"));

        if (behavior == NPCEntity.AIBehavior.TARGET) {
            player.sendMessage(ChatColor.YELLOW + "Use /npc target " + npcName + " <player> to set target");
        }

        if (behavior == NPCEntity.AIBehavior.GUARD || behavior == NPCEntity.AIBehavior.AGGRESSIVE) {
            player.sendMessage(ChatColor.GRAY + "Equip a weapon to increase damage!");
        }
    }

    private void handleLookCommand(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /npc look <npc> <true|false>");
            return;
        }

        String npcName = args[1];
        NPCEntity npc = findNPCByName(npcName);

        if (npc == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + npcName);
            return;
        }

        NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npc.getId());
        if (citizensNPC == null) {
            player.sendMessage(ChatColor.RED + "NPC not found in Citizens registry.");
            return;
        }

        boolean look = Boolean.parseBoolean(args[2]);
        citizensNPC.data().setPersistent("look-close", look);

        player.sendMessage(ChatColor.GREEN + "✓ " + npc.getName() + " will " + (look ? "now" : "no longer") + " look at players.");
    }

    private void handleTargetCommand(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /npc target <npc> <player|clear>");
            player.sendMessage(ChatColor.GRAY + "Example: /npc target GuardNPC Notch");
            player.sendMessage(ChatColor.GRAY + "Example: /npc target GuardNPC clear");
            return;
        }

        String npcName = args[1];
        String targetName = args[2];

        NPCEntity npc = findNPCByName(npcName);
        if (npc == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + npcName);
            return;
        }

        NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npc.getId());
        if (citizensNPC == null) {
            player.sendMessage(ChatColor.RED + "NPC not found in Citizens registry.");
            return;
        }

        if (targetName.equalsIgnoreCase("clear")) {
            npc.setTargetPlayer(null);
            npc.setAIBehavior(NPCEntity.AIBehavior.STATIONARY);
            npc.setBehaviorEnabled(false);
            player.sendMessage(ChatColor.GREEN + "✓ Cleared target for " + npc.getName());
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null) {
            player.sendMessage(ChatColor.RED + "Player not found: " + targetName);
            return;
        }

        npc.setTargetPlayer(target.getUniqueId());
        npc.setAIBehavior(NPCEntity.AIBehavior.TARGET);
        npc.setBehaviorEnabled(true);

        // Update location
        if (citizensNPC.isSpawned()) {
            npc.setLocation(citizensNPC.getEntity().getLocation());
        }

        player.sendMessage(ChatColor.GREEN + "✓ " + npc.getName() + " will now target " + target.getName());
        player.sendMessage(ChatColor.GRAY + "The NPC will attack when in range (" + npc.getAggroRange() + " blocks)");
    }

    private void handleBoundaryCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /npc boundary <set|clear> [npc] [radius]");
            return;
        }

        String action = args[1].toLowerCase();

        if (action.equals("clear")) {
            if (args.length < 3) {
                player.sendMessage(ChatColor.RED + "Usage: /npc boundary clear <npc>");
                return;
            }

            NPCEntity npc = findNPCByName(args[2]);
            if (npc == null) {
                player.sendMessage(ChatColor.RED + "NPC not found: " + args[2]);
                return;
            }

            npc.setHasBoundary(false);
            npc.setBoundaryMin(null);
            npc.setBoundaryMax(null);
            player.sendMessage(ChatColor.GREEN + "✓ Cleared boundary for " + npc.getName());
            return;
        }

        if (action.equals("set")) {
            if (args.length < 3) {
                player.sendMessage(ChatColor.RED + "Usage: /npc boundary set <npc> [radius]");
                return;
            }

            NPCEntity npc = findNPCByName(args[2]);
            if (npc == null) {
                player.sendMessage(ChatColor.RED + "NPC not found: " + args[2]);
                return;
            }

            Location center = npc.getLocation();
            double radius = args.length > 3 ? Double.parseDouble(args[3]) : 20.0;

            Location min = center.clone().subtract(radius, 0, radius);
            Location max = center.clone().add(radius, 0, radius);

            npc.setBoundaryMin(min);
            npc.setBoundaryMax(max);
            npc.setHasBoundary(true);

            player.sendMessage(ChatColor.GREEN + "✓ Set boundary for " + npc.getName());
            player.sendMessage(ChatColor.GRAY + "Center: " + String.format("%.0f, %.0f", center.getX(), center.getZ()));
            player.sendMessage(ChatColor.GRAY + "Radius: " + radius + " blocks");
            return;
        }

        player.sendMessage(ChatColor.RED + "Invalid action. Use: set or clear");
    }

    private void handleEquipmentCommand(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /npc equip <npc> <slot>");
            player.sendMessage(ChatColor.GRAY + "Slots: hand, offhand, head, chest, legs, feet");
            player.sendMessage(ChatColor.GRAY + "Hold the item you want to equip!");
            return;
        }

        String npcName = args[1];
        String slotName = args[2].toLowerCase();

        // Validate slot
        List<String> validSlots = Arrays.asList("hand", "offhand", "off", "head", "helmet", 
                                                "chest", "chestplate", "legs", "leggings", "feet", "boots");
        if (!validSlots.contains(slotName)) {
            player.sendMessage(ChatColor.RED + "Invalid slot. Use: hand, offhand, head, chest, legs, feet");
            return;
        }

        // Normalize slot name
        String normalizedSlot = slotName;
        if (slotName.equals("off")) normalizedSlot = "offhand";
        if (slotName.equals("helmet")) normalizedSlot = "head";
        if (slotName.equals("chestplate")) normalizedSlot = "chest";
        if (slotName.equals("leggings")) normalizedSlot = "legs";
        if (slotName.equals("boots")) normalizedSlot = "feet";

        NPCEntity npc = findNPCByName(npcName);
        if (npc == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + npcName);
            return;
        }

        NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npc.getId());
        if (citizensNPC == null || !citizensNPC.isSpawned()) {
            player.sendMessage(ChatColor.RED + "NPC is not spawned properly.");
            return;
        }

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            player.sendMessage(ChatColor.RED + "You must hold an item in your hand!");
            return;
        }

        // Store equipment in our wrapper for persistence
        npc.setEquipment(normalizedSlot, item.clone());
        
        // Also store in Citizens metadata
        citizensNPC.data().setPersistent("astral-equipment-" + normalizedSlot, item.clone());
        
        // Apply to actual entity if possible
        if (citizensNPC.getEntity() instanceof Player) {
            Player npcPlayer = (Player) citizensNPC.getEntity();
            switch (normalizedSlot) {
                case "hand":
                    npcPlayer.getInventory().setItemInMainHand(item.clone());
                    break;
                case "offhand":
                    npcPlayer.getInventory().setItemInOffHand(item.clone());
                    break;
                case "head":
                    npcPlayer.getInventory().setHelmet(item.clone());
                    break;
                case "chest":
                    npcPlayer.getInventory().setChestplate(item.clone());
                    break;
                case "legs":
                    npcPlayer.getInventory().setLeggings(item.clone());
                    break;
                case "feet":
                    npcPlayer.getInventory().setBoots(item.clone());
                    break;
            }
        }
        
        player.sendMessage(ChatColor.GREEN + "✓ Equipped " + item.getType().name().toLowerCase() + " to " + npc.getName() + "'s " + normalizedSlot);
    }

    private void handleSkinCommand(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /npc skin <npc> <player|steve|alex>");
            player.sendMessage(ChatColor.GRAY + "Use 'steve' or 'alex' for default skins");
            player.sendMessage(ChatColor.GRAY + "Use any player name for their skin");
            return;
        }

        String npcName = args[1];
        String skinName = args[2];

        NPCEntity npc = findNPCByName(npcName);
        if (npc == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + npcName);
            return;
        }

        NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npc.getId());
        if (citizensNPC == null) {
            player.sendMessage(ChatColor.RED + "NPC not found in Citizens registry.");
            return;
        }

        // Set skin via metadata (compatible with Citizens 2.0.35)
        citizensNPC.data().setPersistent("player-skin-name", skinName);
        npc.setSkinOwner(skinName);

        player.sendMessage(ChatColor.GREEN + "✓ Changed " + npc.getName() + "'s skin to: " + skinName);
        player.sendMessage(ChatColor.GRAY + "Skin will be fetched from Mojang on respawn.");
    }

    private NPCEntity findNPCByName(String name) {
        for (NPCEntity npc : npcs.values()) {
            if (npc.getName().equalsIgnoreCase(name)) {
                return npc;
            }
        }
        return null;
    }

    // ==========================================
    // COMBAT AI SYSTEM
    // ==========================================

    private void startCombatAITask() {
        aiTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (!citizensEnabled) return;

                for (NPCEntity npcEntity : npcs.values()) {
                    if (!npcEntity.isBehaviorEnabled()) continue;

                    NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npcEntity.getId());
                    if (citizensNPC == null || !citizensNPC.isSpawned()) continue;

                    processCombatAI(npcEntity, citizensNPC);
                }
            }
        }.runTaskTimer(plugin, 0, 5); // Run every 5 ticks (0.25 seconds)
    }

    private void processCombatAI(NPCEntity npc, NPC citizensNPC) {
        switch (npc.getAIBehavior()) {
            case GUARD:
                processGuardBehavior(npc, citizensNPC);
                break;
            case TARGET:
                processTargetBehavior(npc, citizensNPC);
                break;
            case AGGRESSIVE:
                processAggressiveBehavior(npc, citizensNPC);
                break;
            case WANDER:
                processWanderBehavior(npc, citizensNPC);
                break;
            case PATROL:
                processPatrolBehavior(npc, citizensNPC);
                break;
            case STATIONARY:
                // Do nothing - just stand still
                break;
        }
    }

    private void processGuardBehavior(NPCEntity npc, NPC citizensNPC) {
        Location npcLoc = citizensNPC.getEntity().getLocation();
        double aggroRange = npc.getAggroRange();

        // Find nearest hostile player
        Player target = null;
        double closestDist = aggroRange;

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            if (player.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
            if (player.hasPermission("astral.admin")) continue; // Don't attack admins
            if (isNPCPlayer(player)) continue; // Don't attack other NPCs!

            double dist = player.getLocation().distance(npcLoc);
            if (dist < closestDist) {
                closestDist = dist;
                target = player;
            }
        }

        if (target != null) {
            // Look at target
            citizensNPC.faceLocation(target.getLocation());

            // Attack if in range
            if (closestDist <= npc.getAttackRange() && npc.canAttack()) {
                attackPlayer(npc, citizensNPC, target);
            }
        }
    }

    private void processTargetBehavior(NPCEntity npc, NPC citizensNPC) {
        UUID targetId = npc.getTargetPlayer();
        if (targetId == null) return;

        Player target = Bukkit.getPlayer(targetId);
        if (target == null || !target.isOnline()) return;

        Location npcLoc = citizensNPC.getEntity().getLocation();
        Location targetLoc = target.getLocation();
        double distance = npcLoc.distance(targetLoc);

        // Always look at target
        citizensNPC.faceLocation(targetLoc);

        // Check if within aggro range
        if (distance <= npc.getAggroRange()) {
            if (distance > npc.getAttackRange()) {
                // Move towards target if too far
                if (distance > npc.getAttackRange() + 2) {
                    moveTowards(citizensNPC, targetLoc, npc);
                }
            } else {
                // In attack range - attack!
                if (npc.canAttack()) {
                    attackPlayer(npc, citizensNPC, target);
                }
            }
        }
    }

    private void processAggressiveBehavior(NPCEntity npc, NPC citizensNPC) {
        Location npcLoc = citizensNPC.getEntity().getLocation();
        double aggroRange = npc.getAggroRange();

        // Find closest player
        Player closest = null;
        double closestDist = aggroRange;

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            if (player.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
            if (isNPCPlayer(player)) continue; // Don't attack other NPCs!

            double dist = player.getLocation().distance(npcLoc);
            if (dist < closestDist) {
                closestDist = dist;
                closest = player;
            }
        }

        if (closest != null) {
            citizensNPC.faceLocation(closest.getLocation());

            if (closestDist <= npc.getAttackRange() && npc.canAttack()) {
                attackPlayer(npc, citizensNPC, closest);
            } else if (closestDist > npc.getAttackRange()) {
                // Move towards target
                moveTowards(citizensNPC, closest.getLocation(), npc);
            }
        }
    }

    private void processWanderBehavior(NPCEntity npc, NPC citizensNPC) {
        Random random = new Random();
        if (random.nextDouble() < 0.05) { // 5% chance per tick
            Location current = citizensNPC.getEntity().getLocation();
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = 1 + random.nextDouble() * 2;

            Location target = current.clone().add(
                Math.cos(angle) * distance,
                0,
                Math.sin(angle) * distance
            );
            target.setY(current.getY());

            // Clamp to boundary
            target = npc.clampToBoundary(target);

            if (npc.isWithinBoundary(target)) {
                citizensNPC.teleport(target, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN);
                npc.setLocation(target);
            }
        }
    }

    private void processPatrolBehavior(NPCEntity npc, NPC citizensNPC) {
        Location center = npc.getPatrolCenter();
        double radius = npc.getPatrolRadius();
        Location current = citizensNPC.getEntity().getLocation();

        if (current.distance(center) > radius) {
            // Return to center
            Vector direction = center.toVector().subtract(current.toVector()).normalize();
            Location target = current.clone().add(direction.multiply(0.5));
            target.setY(current.getY());
            target = npc.clampToBoundary(target);

            if (npc.isWithinBoundary(target)) {
                citizensNPC.teleport(target, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN);
                npc.setLocation(target);
                citizensNPC.faceLocation(center);
            }
        } else {
            // Random movement within radius
            Random random = new Random();
            if (random.nextDouble() < 0.03) {
                double angle = random.nextDouble() * Math.PI * 2;
                double distance = 1 + random.nextDouble() * 2;
                Location target = current.clone().add(
                    Math.cos(angle) * distance,
                    0,
                    Math.sin(angle) * distance
                );
                target.setY(current.getY());

                if (target.distance(center) <= radius && npc.isWithinBoundary(target)) {
                    citizensNPC.teleport(target, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN);
                    npc.setLocation(target);
                }
            }
        }
    }

    private void moveTowards(NPC citizensNPC, Location target, NPCEntity npc) {
        Location current = citizensNPC.getEntity().getLocation();
        Vector direction = target.toVector().subtract(current.toVector()).normalize();
        Location newLoc = current.clone().add(direction.multiply(0.3));
        newLoc.setY(current.getY());

        // Clamp to boundary
        newLoc = npc.clampToBoundary(newLoc);

        if (npc.isWithinBoundary(newLoc)) {
            citizensNPC.teleport(newLoc, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN);
            npc.setLocation(newLoc);
        }
    }

    private void attackPlayer(NPCEntity npc, NPC citizensNPC, Player target) {
        if (!npc.canAttack()) return;

        // Calculate damage based on equipment
        double damage = calculateDamage(citizensNPC, npc.getAttackDamage());

        // Deal damage
        target.damage(damage, citizensNPC.getEntity());
        target.playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.0f, 1.0f);

        // Knockback
        Location npcLoc = citizensNPC.getEntity().getLocation();
        Vector knockback = target.getLocation().toVector().subtract(npcLoc.toVector()).normalize().multiply(0.5).setY(0.3);
        target.setVelocity(knockback);

        // Swing arm animation
        swingArm(citizensNPC);

        npc.resetAttackCooldown();

        // Visual feedback at NPC location
        citizensNPC.getEntity().getWorld().spawnParticle(Particle.SWEEP_ATTACK, npcLoc.clone().add(0, 1, 0), 1, 0.3, 0.3, 0.3, 0);
    }

    private double calculateDamage(NPC citizensNPC, double baseDamage) {
        // Get equipment from our wrapper instead of Citizens trait
        NPCEntity npcEntity = null;
        for (NPCEntity entity : npcs.values()) {
            if (entity.getId() == citizensNPC.getId()) {
                npcEntity = entity;
                break;
            }
        }
        if (npcEntity == null) return baseDamage;

        ItemStack weapon = npcEntity.getEquipment("hand");
        if (weapon == null || weapon.getType().isAir()) return baseDamage;

        // Add weapon damage to base damage
        double weaponDamage = getWeaponDamage(weapon.getType());
        return baseDamage + weaponDamage;
    }

    private double getWeaponDamage(org.bukkit.Material material) {
        return switch (material) {
            case NETHERITE_SWORD -> 8;
            case DIAMOND_SWORD -> 7;
            case IRON_SWORD -> 6;
            case STONE_SWORD -> 5;
            case WOODEN_SWORD, GOLDEN_SWORD -> 4;
            case NETHERITE_AXE -> 10;
            case DIAMOND_AXE -> 9;
            case IRON_AXE -> 9;
            case STONE_AXE -> 9;
            case WOODEN_AXE, GOLDEN_AXE -> 7;
            case TRIDENT -> 9;
            default -> 1; // Fists or other items
        };
    }

    private void swingArm(NPC citizensNPC) {
        // Use animation packet through ProtocolLib if available
        // For now, just use the entity animation method if possible
        if (citizensNPC.getEntity() instanceof Player playerNPC) {
            playerNPC.swingMainHand();
        }
    }

    private boolean isNPCPlayer(Player player) {
        // Check if this player is actually a Citizens NPC
        return CitizensAPI.getNPCRegistry().isNPC(player);
    }

    // ==========================================
    // SCRIPTEDESSENTIALS NPC FEATURES
    // ==========================================

    private void handleEditCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /npc edit <name|id> <name|skin> <value>");
            player.sendMessage(ChatColor.GRAY + "  name - Change NPC name");
            player.sendMessage(ChatColor.GRAY + "  skin - Change NPC skin");
            return;
        }

        NPCEntity npcEntity = findNPCByName(args[1]);
        if (npcEntity == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + args[1]);
            return;
        }

        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /npc edit <npc> <name|skin> <value>");
            return;
        }

        String property = args[2].toLowerCase();
        String value = args.length > 3 ? String.join(" ", Arrays.copyOfRange(args, 3, args.length)) : "";

        switch (property) {
            case "name":
                if (value.isEmpty()) {
                    player.sendMessage(ChatColor.RED + "Usage: /npc edit <npc> name <newname>");
                    return;
                }
                String oldName = npcEntity.getName();
                npcEntity.setName(value);
                player.sendMessage(ChatColor.GREEN + "✓ Renamed NPC from " + oldName + " to " + value);
                break;
            case "skin":
                String skinOwner = value.isEmpty() ? player.getName() : value;
                NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npcEntity.getId());
                if (citizensNPC != null && citizensNPC.getEntity() instanceof Player) {
                    citizensNPC.data().setPersistent("player-skin-name", skinOwner);
                    npcEntity.setSkinOwner(skinOwner);
                    player.sendMessage(ChatColor.GREEN + "✓ Set NPC skin to: " + skinOwner);
                    player.sendMessage(ChatColor.GRAY + "(Respawn NPC to apply changes)");
                }
                break;
            default:
                player.sendMessage(ChatColor.RED + "Unknown property: " + property);
                player.sendMessage(ChatColor.GRAY + "Available: name, skin");
        }
    }

    private void handleClearCommand(Player player, String[] args) {
        if (args.length > 1 && args[1].equalsIgnoreCase("confirm")) {
            int count = 0;
            for (NPC npc : CitizensAPI.getNPCRegistry()) {
                npc.destroy();
                count++;
            }
            npcs.clear();
            editingPlayers.clear();
            player.sendMessage(ChatColor.GREEN + "✓ Cleared " + count + " NPCs");
        } else {
            player.sendMessage(ChatColor.YELLOW + "⚠ This will remove ALL NPCs!");
            player.sendMessage(ChatColor.RED + "Run /npc clear confirm to proceed");
        }
    }

    private void handleFightCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /npc fight <npc> [target]");
            player.sendMessage(ChatColor.GRAY + "  target can be: player name, 'me', or another NPC name");
            return;
        }

        NPCEntity npcEntity = findNPCByName(args[1]);
        if (npcEntity == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + args[1]);
            return;
        }

        NPC citizensNPC = CitizensAPI.getNPCRegistry().getById(npcEntity.getId());
        if (citizensNPC == null || !(citizensNPC.getEntity() instanceof Player)) {
            player.sendMessage(ChatColor.RED + "This entity type cannot fight!");
            return;
        }

        Player npcPlayer = (Player) citizensNPC.getEntity();

        // Determine target
        Player target = null;
        if (args.length > 2) {
            String targetName = args[2];
            if (targetName.equalsIgnoreCase("me")) {
                target = player;
            } else {
                target = Bukkit.getPlayer(targetName);
                if (target == null) {
                    // Check if it's an NPC
                    NPCEntity targetNPCEntity = findNPCByName(targetName);
                    if (targetNPCEntity != null) {
                        NPC targetCitizensNPC = CitizensAPI.getNPCRegistry().getById(targetNPCEntity.getId());
                        if (targetCitizensNPC != null && targetCitizensNPC.getEntity() instanceof Player) {
                            target = (Player) targetCitizensNPC.getEntity();
                        }
                    }
                }
            }
        }

        if (target == null) {
            // Find nearest player as target
            double closestDist = Double.MAX_VALUE;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p != npcPlayer) {
                    double dist = p.getLocation().distance(npcPlayer.getLocation());
                    if (dist < closestDist && dist < 50) {
                        closestDist = dist;
                        target = p;
                    }
                }
            }
        }

        if (target == null) {
            player.sendMessage(ChatColor.RED + "No target found!");
            return;
        }

        // Set up fight behavior
        NPCEntity fightingNPC = npcs.get(npcEntity.getId());
        if (fightingNPC != null) {
            fightingNPC.setAIBehavior(NPCEntity.AIBehavior.AGGRESSIVE);
            fightingNPC.setTargetPlayer(target.getUniqueId());

            // Make NPC look at target
            if (citizensNPC.isSpawned()) {
                citizensNPC.faceLocation(target.getLocation());
            }

            player.sendMessage(ChatColor.GREEN + "✓ " + npcEntity.getName() + " is now fighting " + target.getName());
        } else {
            player.sendMessage(ChatColor.RED + "NPC entity data not found!");
        }
    }
}
