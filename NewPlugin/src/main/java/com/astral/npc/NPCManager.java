package com.astral.npc;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

public class NPCManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Map<UUID, NPCEntity> npcs = new HashMap<>();
    private final Map<UUID, UUID> editingPlayers = new HashMap<>();
    private final Map<String, Integer> fakeTabCounts = new HashMap<>();
    private final NamespacedKey npcKey;
    private BukkitTask aiTask;
    
    public NPCManager(AstralEssentials plugin) {
        this.plugin = plugin;
        this.npcKey = new NamespacedKey(plugin, "astral_npc");
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.npc")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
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
            default:
                sendHelp(player);
        }
        
        return true;
    }
    
    private void spawnNPC(Player player, String name) {
        spawnNPC(player, name, player.getName()); // Use player's name as skin by default
    }
    
    private void spawnNPC(Player player, String name, String skinOwner) {
        Location loc = player.getLocation();
        
        // Create PlayerNPC using ProtocolLib
        UUID npcId = UUID.randomUUID();
        PlayerNPC playerNPC = new PlayerNPC(plugin, name, loc, skinOwner);
        
        // Create NPCEntity wrapper
        NPCEntity npc = new NPCEntity(npcId, name, loc, skinOwner);
        npc.setPlayerNPC(playerNPC);
        npcs.put(npcId, npc);
        
        // Spawn for all online players
        playerNPC.spawnAll();
        
        player.sendMessage(ChatColor.GREEN + "✓ Spawned Player NPC: " + ChatColor.WHITE + name);
        player.sendMessage(ChatColor.GRAY + "Skin: " + skinOwner + " (or default if not found)");
        player.sendMessage(ChatColor.GRAY + "Use /npc skin to change skin, /npc remove to delete");
    }
    
    private void spawnNameTag(Location loc, String name) {
        // Use text display for floating name
        World world = loc.getWorld();
        if (world == null) return;
        
        new BukkitRunnable() {
            int ticks = 0;
            @Override
            public void run() {
                if (ticks >= 100) {
                    cancel();
                    return;
                }
                world.spawnParticle(Particle.END_ROD, loc.clone().add(0, 2, 0), 1, 0, 0, 0, 0);
                ticks++;
            }
        }.runTaskTimer(plugin, 0, 1);
    }
    
    private void toggleEditMode(Player player) {
        if (editingPlayers.containsKey(player.getUniqueId())) {
            editingPlayers.remove(player.getUniqueId());
            player.sendMessage(ChatColor.YELLOW + "Edit mode disabled.");
        } else {
            editingPlayers.put(player.getUniqueId(), null);
            player.sendMessage(ChatColor.GREEN + "✓ Edit mode enabled - Right-click any NPC to edit");
            player.sendMessage(ChatColor.GRAY + "Configure skin, name, commands, and behavior");
        }
    }
    
    @EventHandler
    public void onNPCInteract(PlayerInteractAtEntityEvent event) {
        Player player = event.getPlayer();
        Entity entity = event.getRightClicked();
        
        // Check if clicking on PlayerNPC (invisible armor stand marker)
        if (entity.getType() == EntityType.ARMOR_STAND) {
            // Find closest NPC to this location
            NPCEntity clickedNPC = findNPCAtLocation(entity.getLocation(), 1.0);
            if (clickedNPC != null) {
                event.setCancelled(true);
                
                if (editingPlayers.containsKey(player.getUniqueId())) {
                    openEditGUI(player, clickedNPC.getId());
                } else {
                    // Regular interaction
                    handleNPCClick(player, clickedNPC, event.getHand());
                }
            }
        }
    }
    
    private NPCEntity findNPCAtLocation(Location loc, double radius) {
        NPCEntity closest = null;
        double closestDist = radius;
        
        for (NPCEntity npc : npcs.values()) {
            double dist = npc.getLocation().distance(loc);
            if (dist < closestDist) {
                closestDist = dist;
                closest = npc;
            }
        }
        return closest;
    }
    
    private void handleNPCClick(Player player, NPCEntity npc, org.bukkit.inventory.EquipmentSlot hand) {
        // Execute command if set
        if (npc.getCommand() != null && !npc.getCommand().isEmpty()) {
            String cmd = npc.getCommand().replace("%player%", player.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
        }
        
        // Give kit if set
        if (npc.getKitName() != null && !npc.getKitName().isEmpty()) {
            player.performCommand("kit give " + npc.getKitName() + " " + player.getName());
        }
        
        // Make NPC look at player briefly
        PlayerNPC playerNPC = npc.getPlayerNPC();
        if (playerNPC != null) {
            playerNPC.lookAt(player.getLocation());
            
            // Swing arm animation
            playerNPC.animate(PlayerNPC.Animation.SWING_MAIN_HAND);
        }
        
        // Send message
        player.sendMessage(ChatColor.GRAY + "You interacted with " + npc.getName());
    }
    
    private void openEditGUI(Player player, UUID npcId) {
        NPCEntity npc = npcs.get(npcId);
        if (npc == null) return;
        
        // Open NPC control GUI
        player.sendMessage(ChatColor.AQUA + "=== NPC Control: " + npc.getName() + " ===");
        player.sendMessage(ChatColor.GRAY + "[1] Change Skin");
        player.sendMessage(ChatColor.GRAY + "[2] Change Name");
        player.sendMessage(ChatColor.GRAY + "[3] Set Command");
        player.sendMessage(ChatColor.GRAY + "[4] Toggle Behavior");
        player.sendMessage(ChatColor.GRAY + "[5] Give Kit");
        player.sendMessage(ChatColor.GRAY + "[✖] Delete NPC");
        
        editingPlayers.put(player.getUniqueId(), npcId);
    }
    
    private void removeNPCLooking(Player player) {
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection();
        
        for (Entity e : player.getWorld().getNearbyEntities(eye, 5, 5, 5)) {
            if (e.getPersistentDataContainer().has(npcKey, PersistentDataType.STRING)) {
                Location eLoc = e.getLocation();
                Vector toEntity = eLoc.toVector().subtract(eye.toVector());
                if (dir.angle(toEntity) < 0.3) {
                    e.remove();
                    npcs.remove(e.getUniqueId());
                    player.sendMessage(ChatColor.GREEN + "✓ Removed NPC.");
                    return;
                }
            }
        }
        player.sendMessage(ChatColor.RED + "No NPC found. Look at an NPC and try again.");
    }
    
    private void removeNPCByName(Player player, String name) {
        int removed = 0;
        Iterator<Map.Entry<UUID, NPCEntity>> it = npcs.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, NPCEntity> entry = it.next();
            if (entry.getValue().getName().equalsIgnoreCase(name)) {
                Entity e = Bukkit.getEntity(entry.getKey());
                if (e != null) e.remove();
                it.remove();
                removed++;
            }
        }
        player.sendMessage(ChatColor.GREEN + "✓ Removed " + removed + " NPC(s) named '" + name + "'");
    }
    
    private void teleportNPCToPlayer(Player player, String nameOrId) {
        for (Map.Entry<UUID, NPCEntity> entry : npcs.entrySet()) {
            if (entry.getValue().getName().equalsIgnoreCase(nameOrId) || 
                entry.getKey().toString().startsWith(nameOrId)) {
                Entity e = Bukkit.getEntity(entry.getKey());
                if (e != null) {
                    e.teleport(player.getLocation());
                    player.sendMessage(ChatColor.GREEN + "✓ Teleported NPC '" + entry.getValue().getName() + "' to you.");
                    return;
                }
            }
        }
        player.sendMessage(ChatColor.RED + "NPC not found.");
    }
    
    private void respawnNPC(Player player, String nameOrId) {
        for (Map.Entry<UUID, NPCEntity> entry : npcs.entrySet()) {
            if (nameOrId == null || entry.getValue().getName().equalsIgnoreCase(nameOrId) || 
                entry.getKey().toString().startsWith(nameOrId)) {
                Entity e = Bukkit.getEntity(entry.getKey());
                if (e == null) {
                    // Respawn missing NPC
                    NPCEntity npc = entry.getValue();
                    Location loc = npc.getLocation();
                    World world = loc.getWorld();
                    if (world != null) {
                        ArmorStand armorStand = (ArmorStand) world.spawnEntity(loc, EntityType.ARMOR_STAND);
                        armorStand.setVisible(false);
                        armorStand.setSmall(true);
                        armorStand.setGravity(false);
                        armorStand.setInvulnerable(true);
                        armorStand.getPersistentDataContainer().set(npcKey, PersistentDataType.STRING, npc.getName());
                        
                        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                        SkullMeta meta = (SkullMeta) head.getItemMeta();
                        if (meta != null && npc.getSkinOwner() != null) {
                            OfflinePlayer skinOwner = Bukkit.getOfflinePlayer(npc.getSkinOwner());
                            meta.setOwningPlayer(skinOwner);
                            head.setItemMeta(meta);
                        }
                        armorStand.setHelmet(head);
                        
                        spawnNameTag(loc.clone().add(0, 0.5, 0), npc.getName());
                        
                        player.sendMessage(ChatColor.GREEN + "✓ Respawned NPC: " + npc.getName());
                    }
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
        for (Map.Entry<UUID, NPCEntity> entry : npcs.entrySet()) {
            PlayerNPC playerNPC = entry.getValue().getPlayerNPC();
            if (playerNPC == null || !playerNPC.isSpawned()) {
                NPCEntity npc = entry.getValue();
                Location loc = npc.getLocation();
                
                PlayerNPC newPlayerNPC = new PlayerNPC(plugin, npc.getName(), loc, npc.getSkinOwner());
                npc.setPlayerNPC(newPlayerNPC);
                newPlayerNPC.spawnAll();
                respawned++;
            }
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
            Location loc = npc.getLocation();
            player.sendMessage(ChatColor.GRAY + "- " + npc.getName() + ChatColor.DARK_GRAY + " (ID: " + 
                npc.getId().toString().substring(0, 8) + ")" + ChatColor.GRAY + " at " + 
                String.format("%.0f, %.0f, %.0f", loc.getX(), loc.getY(), loc.getZ()));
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
        sender.sendMessage(ChatColor.GRAY + "Total NPCs: " + npcs.size());
        sender.sendMessage(ChatColor.GRAY + "Editing players: " + editingPlayers.size());
        
        int duplicates = 0;
        Set<String> names = new HashSet<>();
        for (NPCEntity npc : npcs.values()) {
            if (!names.add(npc.getName())) duplicates++;
        }
        
        if (duplicates > 0) {
            sender.sendMessage(ChatColor.YELLOW + "⚠ Found " + duplicates + " duplicate name(s)");
        } else {
            sender.sendMessage(ChatColor.GREEN + "✓ No duplicates found");
        }
        
        int stuck = 0;
        for (UUID id : npcs.keySet()) {
            if (Bukkit.getEntity(id) == null) stuck++;
        }
        
        if (stuck > 0) {
            sender.sendMessage(ChatColor.YELLOW + "⚠ " + stuck + " stuck NPC(s) detected");
        } else {
            sender.sendMessage(ChatColor.GREEN + "✓ All NPCs active");
        }
    }
    
    public void cleanup() {
        npcs.clear();
        editingPlayers.clear();
    }
    
    private void sendHelp(Player player) {
        player.sendMessage(ChatColor.AQUA + "=== NPC System ===");
        player.sendMessage(ChatColor.GRAY + "/npc spawn [name] - Spawn NPC at your location");
        player.sendMessage(ChatColor.GRAY + "/npc edit - Toggle edit mode (right-click NPC to edit)");
        player.sendMessage(ChatColor.GRAY + "/npc remove [name|id] - Remove NPC you're looking at");
        player.sendMessage(ChatColor.GRAY + "/npc tphere [name|id] - Teleport NPC to you");
        player.sendMessage(ChatColor.GRAY + "/npc respawn [all] - Respawn dead/stuck NPCs");
        player.sendMessage(ChatColor.GRAY + "/npc list - View all NPCs");
        player.sendMessage(ChatColor.GRAY + "/npc ai <behavior> - Set AI behavior");
        player.sendMessage(ChatColor.GRAY + "/npc target <player> - Set NPC to fight player");
        player.sendMessage(ChatColor.GRAY + "/npc boundary <set|clear> - Set recording area boundary");
        player.sendMessage(ChatColor.GRAY + "/npc skin <npc> <player|steve|alex> - Change NPC skin");
        player.sendMessage(ChatColor.GRAY + "/npc equip <npc> <slot> - Equip item to NPC");
        player.sendMessage(ChatColor.GRAY + "/npc tab count <0-100> - Set fake tab count");
        player.sendMessage(ChatColor.GRAY + "/npc tab clear - Remove fake tab players");
        player.sendMessage(ChatColor.GRAY + "/se npcdiag - Run full diagnostic");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("spawn", "edit", "remove", "tphere", "respawn", "list", "tab", "ai", "target", "boundary", "equip", "skin");
        }
        
        if (args.length == 2) {
            String subcmd = args[0].toLowerCase();
            if (subcmd.equals("edit") || subcmd.equals("remove") || subcmd.equals("tphere") || subcmd.equals("respawn") || subcmd.equals("ai") || subcmd.equals("target") || subcmd.equals("boundary") || subcmd.equals("equip") || subcmd.equals("skin")) {
                return new ArrayList<>(npcs.values().stream().map(NPCEntity::getName).collect(java.util.stream.Collectors.toList()));
            }
            if (subcmd.equals("tab")) {
                return Arrays.asList("count", "clear", "list");
            }
            if (subcmd.equals("ai")) {
                return Arrays.asList("stationary", "wander", "patrol", "guard", "target", "aggressive");
            }
            if (subcmd.equals("boundary")) {
                return Arrays.asList("set", "clear");
            }
            if (subcmd.equals("equip")) {
                return Arrays.asList("hand", "offhand", "head", "chest", "legs", "feet");
            }
        }
        
        if (args.length == 3 && args[0].equalsIgnoreCase("ai")) {
            return Arrays.asList("on", "off");
        }
        
        if (args.length == 3 && args[0].equalsIgnoreCase("equip")) {
            return Arrays.asList("hand", "offhand", "head", "chest", "legs", "feet");
        }
        
        if (args.length == 3 && args[0].equalsIgnoreCase("skin")) {
            return Arrays.asList("steve", "alex");
        }
        
        return Arrays.asList();
    }
    
    private void startAITask() {
        aiTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (NPCEntity npc : npcs.values()) {
                    if (!npc.isBehaviorEnabled()) continue;
                    
                    // Get PlayerNPC from the NPCEntity
                    PlayerNPC playerNPC = npc.getPlayerNPC();
                    if (playerNPC == null) continue;
                    
                    processAI(npc, playerNPC);
                }
            }
        }.runTaskTimer(plugin, 0, 5); // Run every 5 ticks (0.25 seconds)
    }
    
    private void processAI(NPCEntity npc, PlayerNPC playerNPC) {
        switch (npc.getAIBehavior()) {
            case STATIONARY:
                // Do nothing
                break;
            case WANDER:
                processWander(npc, playerNPC);
                break;
            case PATROL:
                processPatrol(npc, playerNPC);
                break;
            case GUARD:
                processGuard(npc, playerNPC);
                break;
            case TARGET:
                processTarget(npc, playerNPC);
                break;
            case AGGRESSIVE:
                processAggressive(npc, playerNPC);
                break;
        }
    }
    
    private void processWander(NPCEntity npc, PlayerNPC playerNPC) {
        Random random = new Random();
        if (random.nextDouble() < 0.1) { // 10% chance to move each tick
            Location current = npc.getLocation();
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = 1 + random.nextDouble() * 2;
            
            Location target = current.clone().add(
                Math.cos(angle) * distance,
                0,
                Math.sin(angle) * distance
            );
            
            // Ensure Y stays the same
            target.setY(current.getY());
            
            // Clamp to boundary if set
            target = npc.clampToBoundary(target);
            
            // Only move if within boundary
            if (npc.isWithinBoundary(target)) {
                playerNPC.teleport(target);
                npc.setLocation(target);
                playerNPC.lookAt(target.clone().add(Math.cos(angle), 0, Math.sin(angle)));
            }
        }
    }
    
    private void processPatrol(NPCEntity npc, PlayerNPC playerNPC) {
        Location center = npc.getPatrolCenter();
        double radius = npc.getPatrolRadius();
        Location current = npc.getLocation();
        
        if (current.distance(center) > radius) {
            // Return to center
            Vector direction = center.toVector().subtract(current.toVector()).normalize();
            Location target = current.clone().add(direction.multiply(0.5));
            target.setY(current.getY());
            target = npc.clampToBoundary(target);
            
            if (npc.isWithinBoundary(target)) {
                playerNPC.teleport(target);
                npc.setLocation(target);
                playerNPC.lookAt(center);
            }
        } else {
            // Random movement within radius
            Random random = new Random();
            if (random.nextDouble() < 0.05) {
                double angle = random.nextDouble() * Math.PI * 2;
                double distance = 1 + random.nextDouble() * 2;
                Location target = current.clone().add(
                    Math.cos(angle) * distance,
                    0,
                    Math.sin(angle) * distance
                );
                target.setY(current.getY());
                
                // Check both patrol radius and boundary
                if (target.distance(center) <= radius && npc.isWithinBoundary(target)) {
                    playerNPC.teleport(target);
                    npc.setLocation(target);
                }
            }
        }
    }
    
    private void processGuard(NPCEntity npc, PlayerNPC playerNPC) {
        Location current = npc.getLocation();
        double aggroRange = npc.getAggroRange();
        
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getLocation().distance(current) <= aggroRange) {
                playerNPC.lookAt(player.getLocation());
                attackPlayer(npc, player);
                break;
            }
        }
    }
    
    private void processTarget(NPCEntity npc, PlayerNPC playerNPC) {
        UUID targetId = npc.getTargetPlayer();
        if (targetId == null) return;
        
        Player target = Bukkit.getPlayer(targetId);
        if (target == null || !target.isOnline()) return;
        
        Location current = npc.getLocation();
        double aggroRange = npc.getAggroRange();
        double attackRange = npc.getAttackRange();
        
        double distance = current.distance(target.getLocation());
        
        if (distance <= aggroRange) {
            playerNPC.lookAt(target.getLocation());
            
            if (distance > attackRange) {
                // Move towards target but don't follow constantly
                // Only move if far enough to need to close distance
                if (distance > attackRange + 2) {
                    Vector direction = target.getLocation().toVector().subtract(current.toVector()).normalize();
                    Location targetLoc = current.clone().add(direction.multiply(0.3));
                    targetLoc.setY(current.getY());
                    
                    // Clamp to boundary
                    targetLoc = npc.clampToBoundary(targetLoc);
                    
                    // Only move if within boundary
                    if (npc.isWithinBoundary(targetLoc)) {
                        playerNPC.teleport(targetLoc);
                        npc.setLocation(targetLoc);
                    }
                }
            } else {
                // In attack range - attack!
                attackPlayer(npc, target);
            }
        }
    }
    
    private void processAggressive(NPCEntity npc, PlayerNPC playerNPC) {
        Location current = npc.getLocation();
        double aggroRange = npc.getAggroRange();
        
        Player closest = null;
        double closestDist = aggroRange;
        
        for (Player player : Bukkit.getOnlinePlayers()) {
            // Skip if player is an NPC
            if (isNPC(player.getUniqueId())) continue;
            
            double dist = current.distance(player.getLocation());
            if (dist < closestDist) {
                closestDist = dist;
                closest = player;
            }
        }
        
        if (closest != null) {
            playerNPC.lookAt(closest.getLocation());
            
            double attackRange = npc.getAttackRange();
            if (closestDist > attackRange) {
                // Move towards closest player
                Vector direction = closest.getLocation().toVector().subtract(current.toVector()).normalize();
                Location targetLoc = current.clone().add(direction.multiply(0.3));
                targetLoc.setY(current.getY());
                
                // Clamp to boundary
                targetLoc = npc.clampToBoundary(targetLoc);
                
                // Only move if within boundary
                if (npc.isWithinBoundary(targetLoc)) {
                    playerNPC.teleport(targetLoc);
                    npc.setLocation(targetLoc);
                }
            } else {
                attackPlayer(npc, closest);
            }
        }
    }
    
    private void attackPlayer(NPCEntity npc, Player player) {
        if (!npc.canAttack()) return;
        
        // Skip if target is an NPC
        if (isNPC(player.getUniqueId())) return;
        
        // Deal damage
        player.damage(npc.getAttackDamage());
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.0f, 1.0f);
        
        // Knockback
        Location npcLoc = npc.getLocation();
        Vector knockback = player.getLocation().toVector().subtract(npcLoc.toVector()).normalize().multiply(0.5);
        player.setVelocity(knockback);
        
        // Animate NPC
        PlayerNPC playerNPC = npc.getPlayerNPC();
        if (playerNPC != null) {
            playerNPC.animate(PlayerNPC.Animation.SWING_MAIN_HAND);
        }
        
        npc.resetAttackCooldown();
    }
    
    private boolean isNPC(UUID uuid) {
        // Check if this UUID belongs to any NPC
        for (NPCEntity npc : npcs.values()) {
            PlayerNPC playerNPC = npc.getPlayerNPC();
            if (playerNPC != null && playerNPC.getUuid().equals(uuid)) {
                return true;
            }
        }
        return false;
    }
    
    private void handleAICommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /npc ai <name> <behavior> [on|off]");
            player.sendMessage(ChatColor.GRAY + "Behaviors: stationary, wander, patrol, guard, target, aggressive");
            return;
        }
        
        String npcName = args[1];
        NPCEntity npc = findNPCByName(npcName);
        
        if (npc == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + npcName);
            return;
        }
        
        if (args.length == 2) {
            // Show current AI status
            player.sendMessage(ChatColor.AQUA + "=== AI Status: " + npc.getName() + " ===");
            player.sendMessage(ChatColor.GRAY + "Behavior: " + ChatColor.YELLOW + npc.getAIBehavior().getDisplay());
            player.sendMessage(ChatColor.GRAY + "Enabled: " + (npc.isBehaviorEnabled() ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
            player.sendMessage(ChatColor.GRAY + "Attack Damage: " + npc.getAttackDamage());
            player.sendMessage(ChatColor.GRAY + "Attack Range: " + npc.getAttackRange());
            player.sendMessage(ChatColor.GRAY + "Aggro Range: " + npc.getAggroRange());
            if (npc.getTargetPlayer() != null) {
                Player target = Bukkit.getPlayer(npc.getTargetPlayer());
                player.sendMessage(ChatColor.GRAY + "Target: " + (target != null ? target.getName() : "Offline"));
            }
            return;
        }
        
        String behaviorStr = args[2].toLowerCase();
        NPCEntity.AIBehavior behavior;
        
        try {
            behavior = NPCEntity.AIBehavior.valueOf(behaviorStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            player.sendMessage(ChatColor.RED + "Invalid behavior. Available: stationary, wander, patrol, guard, target, aggressive");
            return;
        }
        
        npc.setAIBehavior(behavior);
        
        if (args.length > 3) {
            boolean enabled = args[3].equalsIgnoreCase("on");
            npc.setBehaviorEnabled(enabled);
        } else {
            npc.setBehaviorEnabled(true);
        }
        
        player.sendMessage(ChatColor.GREEN + "✓ Set AI behavior to " + behavior.getDisplay() + " for " + npc.getName());
    }
    
    private void handleTargetCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /npc target <npc> <player|clear>");
            return;
        }
        
        String npcName = args[1];
        NPCEntity npc = findNPCByName(npcName);
        
        if (npc == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + npcName);
            return;
        }
        
        if (args[2].equalsIgnoreCase("clear")) {
            npc.setTargetPlayer(null);
            npc.setAIBehavior(NPCEntity.AIBehavior.STATIONARY);
            npc.setBehaviorEnabled(false);
            player.sendMessage(ChatColor.GREEN + "✓ Cleared target for " + npc.getName());
            return;
        }
        
        Player target = Bukkit.getPlayer(args[2]);
        if (target == null) {
            player.sendMessage(ChatColor.RED + "Player not found: " + args[2]);
            return;
        }
        
        npc.setTargetPlayer(target.getUniqueId());
        npc.setAIBehavior(NPCEntity.AIBehavior.TARGET);
        npc.setBehaviorEnabled(true);
        
        player.sendMessage(ChatColor.GREEN + "✓ " + npc.getName() + " will now fight " + target.getName());
        player.sendMessage(ChatColor.GRAY + "The NPC will fight when in range but won't constantly follow.");
    }
    
    private NPCEntity findNPCByName(String name) {
        for (NPCEntity npc : npcs.values()) {
            if (npc.getName().equalsIgnoreCase(name)) {
                return npc;
            }
        }
        return null;
    }
    
    private void handleBoundaryCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /npc boundary <set|clear> [npc]");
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
            player.sendMessage(ChatColor.GRAY + "NPC will not leave this area.");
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
        
        NPCEntity npc = findNPCByName(npcName);
        if (npc == null) {
            player.sendMessage(ChatColor.RED + "NPC not found: " + npcName);
            return;
        }
        
        PlayerNPC playerNPC = npc.getPlayerNPC();
        if (playerNPC == null) {
            player.sendMessage(ChatColor.RED + "NPC is not spawned properly.");
            return;
        }
        
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            player.sendMessage(ChatColor.RED + "You must hold an item in your hand!");
            return;
        }
        
        PlayerNPC.EquipmentSlot slot;
        switch (slotName) {
            case "hand":
                slot = PlayerNPC.EquipmentSlot.HAND;
                break;
            case "offhand":
            case "off":
                slot = PlayerNPC.EquipmentSlot.OFF_HAND;
                break;
            case "head":
            case "helmet":
                slot = PlayerNPC.EquipmentSlot.HEAD;
                break;
            case "chest":
            case "chestplate":
                slot = PlayerNPC.EquipmentSlot.CHEST;
                break;
            case "legs":
            case "leggings":
                slot = PlayerNPC.EquipmentSlot.LEGS;
                break;
            case "feet":
            case "boots":
                slot = PlayerNPC.EquipmentSlot.FEET;
                break;
            default:
                player.sendMessage(ChatColor.RED + "Invalid slot. Use: hand, offhand, head, chest, legs, feet");
                return;
        }
        
        playerNPC.setEquipment(item.clone(), slot);
        player.sendMessage(ChatColor.GREEN + "✓ Equipped " + item.getType().name().toLowerCase() + " to " + npc.getName() + "'s " + slotName);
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
        
        PlayerNPC playerNPC = npc.getPlayerNPC();
        if (playerNPC == null) {
            player.sendMessage(ChatColor.RED + "NPC is not spawned properly.");
            return;
        }
        
        // Despawn old NPC
        playerNPC.despawnAll();
        
        // Create new PlayerNPC with new skin
        Location loc = npc.getLocation();
        PlayerNPC newNPC = new PlayerNPC(plugin, npc.getName(), loc, skinName);
        npc.setPlayerNPC(newNPC);
        npc.setSkinOwner(skinName);
        
        // Respawn with new skin
        newNPC.spawnAll();
        
        player.sendMessage(ChatColor.GREEN + "✓ Changed " + npc.getName() + "'s skin to: " + skinName);
        player.sendMessage(ChatColor.GRAY + "If the player doesn't exist, a default skin will be used.");
    }
}
