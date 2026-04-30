package com.astral.npc;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerNPC {
    // Static cache for skin profiles to avoid repeated API calls
    private static final Map<String, WrappedGameProfile> skinCache = new ConcurrentHashMap<>();
    private static final Map<String, Long> skinCacheTime = new ConcurrentHashMap<>();
    private static final long CACHE_DURATION = 24 * 60 * 60 * 1000; // 24 hours
    
    private final Plugin plugin;
    private final UUID uuid;
    private final int entityId;
    private String name;
    private Location location;
    private String skinOwner;
    private WrappedGameProfile profile;
    private boolean spawned = false;
    private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
    
    // NPC Data
    private float yaw = 0;
    private float pitch = 0;
    private boolean sneaking = false;
    private boolean glowing = false;
    private boolean invisible = false;
    
    // Skin model type (slim = Alex, classic = Steve)
    private SkinModel skinModel = SkinModel.CLASSIC;
    
    // Poses
    private Pose pose = Pose.STANDING;
    
    // Name tag/hologram
    private String displayName = null;
    private boolean showNameTag = true;
    
    // Equipment
    private org.bukkit.inventory.ItemStack mainHand = null;
    private org.bukkit.inventory.ItemStack offHand = null;
    private org.bukkit.inventory.ItemStack helmet = null;
    private org.bukkit.inventory.ItemStack chestplate = null;
    private org.bukkit.inventory.ItemStack leggings = null;
    private org.bukkit.inventory.ItemStack boots = null;
    
    // Health
    private double health = 20.0;
    private double maxHealth = 20.0;
    
    // Hologram name tag (TextDisplay entity)
    private Integer hologramEntityId = null;
    private boolean useHologram = true;
    
    public PlayerNPC(Plugin plugin, String name, Location location, String skinOwner) {
        this.plugin = plugin;
        this.name = name;
        this.location = location.clone();
        this.skinOwner = skinOwner;
        this.uuid = UUID.randomUUID();
        this.entityId = new Random().nextInt(Integer.MAX_VALUE);
        
        // Load profile asynchronously
        loadProfile(skinOwner);
    }
    
    private void loadProfile(String username) {
        // Handle default skins
        String lowerName = username.toLowerCase();
        if (lowerName.equals("steve") || lowerName.equals("alex")) {
            // Use Mojang default skin UUIDs
            UUID defaultUuid = lowerName.equals("steve") 
                ? UUID.fromString("8667ba71-b85a-4004-af54-457d9734f041")  // Steve
                : UUID.fromString("85634634-4972-4f11-b7b6-476c6f76c84e"); // Alex
            this.profile = new WrappedGameProfile(defaultUuid, name);
            return;
        }
        
        // Check cache first
        if (skinCache.containsKey(username)) {
            Long cacheTime = skinCacheTime.get(username);
            if (cacheTime != null && System.currentTimeMillis() - cacheTime < CACHE_DURATION) {
                this.profile = skinCache.get(username);
                return;
            }
        }
        
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                // Try to fetch from Mojang with retry
                int retries = 3;
                WrappedGameProfile fetchedProfile = null;
                
                while (retries > 0 && fetchedProfile == null) {
                    try {
                        fetchedProfile = WrappedGameProfile.fromName(username);
                        break;
                    } catch (Exception e) {
                        retries--;
                        if (retries > 0) {
                            Thread.sleep(500); // Wait before retry
                        }
                    }
                }
                
                if (fetchedProfile != null && fetchedProfile.getName() != null) {
                    this.profile = fetchedProfile;
                    // Cache the profile
                    skinCache.put(username, fetchedProfile);
                    skinCacheTime.put(username, System.currentTimeMillis());
                } else {
                    // Create offline profile with random Steve/Alex skin based on UUID
                    this.profile = createOfflineProfile();
                }
            } catch (Exception e) {
                // Fallback to offline profile
                this.profile = createOfflineProfile();
            }
        });
    }
    
    private WrappedGameProfile createOfflineProfile() {
        // Choose Steve or Alex based on UUID hash (consistent per NPC)
        boolean isSteve = Math.abs(uuid.hashCode()) % 2 == 0;
        UUID defaultUuid = isSteve 
            ? UUID.fromString("8667ba71-b85a-4004-af54-457d9734f041")  // Steve
            : UUID.fromString("85634634-4972-4f11-b7b6-476c6f76c84e"); // Alex
        
        WrappedGameProfile offlineProfile = new WrappedGameProfile(uuid, name);
        // Copy properties from default skin
        WrappedGameProfile defaultProfile = new WrappedGameProfile(defaultUuid, isSteve ? "Steve" : "Alex");
        
        return offlineProfile;
    }
    
    public CompletableFuture<Void> spawn(Player viewer) {
        return CompletableFuture.runAsync(() -> {
            if (spawned && viewers.contains(viewer.getUniqueId())) {
                return;
            }
            
            try {
                // Wait for profile to load with timeout
                int attempts = 0;
                while (profile == null && attempts < 100) {
                    Thread.sleep(50);
                    attempts++;
                }
                
                if (profile == null) {
                    profile = new WrappedGameProfile(uuid, name);
                }
                
                Bukkit.getScheduler().runTask(plugin, () -> {
                    // Add to tab list first (important for skin loading)
                    addPlayerInfo(viewer);
                    
                    // Small delay to ensure tab list entry is processed
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        // Spawn entity
                        spawnEntity(viewer);
                        
                        // Update rotation and head rotation
                        updateRotation(viewer);
                        updateHeadRotation(viewer);
                        
                        // Send initial metadata
                        sendMetadataPacket(viewer);
                        
                        // Send equipment
                        updateAllEquipment(viewer);
                        
                        // Spawn hologram name tag
                        if (useHologram) {
                            spawnHologram(viewer);
                        }
                        
                        viewers.add(viewer.getUniqueId());
                        spawned = true;
                    }, 2L);
                });
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to spawn NPC " + name + " for " + viewer.getName() + ": " + e.getMessage());
            }
        });
    }
    
    public void spawnAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            spawn(player);
        }
    }
    
    private void addPlayerInfo(Player viewer) {
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.PLAYER_INFO);
        
        packet.getPlayerInfoAction().write(0, PlayerInfoAction.ADD_PLAYER);
        packet.getPlayerInfoDataLists().write(0, List.of(new PlayerInfoData(
            profile,
            20,
            GameMode.SURVIVAL,
            WrappedChatComponent.fromText(name)
        )));
        
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
    }
    
    private void spawnEntity(Player viewer) {
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.NAMED_ENTITY_SPAWN);
        
        packet.getUUIDs().write(0, uuid);
        packet.getIntegers().write(0, entityId);
        
        Location loc = location;
        packet.getDoubles().write(0, loc.getX());
        packet.getDoubles().write(1, loc.getY());
        packet.getDoubles().write(2, loc.getZ());
        
        packet.getBytes().write(0, (byte) (loc.getYaw() * 256 / 360));
        packet.getBytes().write(1, (byte) (loc.getPitch() * 256 / 360));
        
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
    }
    
    private void updateRotation(Player viewer) {
        try {
            PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_ROTATION);
            
            packet.getIntegers().write(0, entityId);
            packet.getBytes().write(0, (byte) ((yaw * 256.0f) / 360.0f));
            packet.getBytes().write(1, (byte) ((pitch * 256.0f) / 360.0f));
            packet.getBooleans().write(0, true);
            
            ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to update rotation: " + e.getMessage());
        }
    }
    
    private void updateHeadRotation(Player viewer) {
        try {
            PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_HEAD_ROTATION);
            
            packet.getIntegers().write(0, entityId);
            packet.getBytes().write(0, (byte) ((yaw * 256.0f) / 360.0f));
            
            ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to update head rotation: " + e.getMessage());
        }
    }
    
    public void despawn(Player viewer) {
        if (!viewers.contains(viewer.getUniqueId())) {
            return;
        }
        
        // Remove from tab list
        removePlayerInfo(viewer);
        
        // Destroy entity
        destroyEntity(viewer);
        
        // Destroy hologram
        if (hologramEntityId != null) {
            destroyHologram(viewer);
        }
        
        viewers.remove(viewer.getUniqueId());
    }
    
    private void spawnHologram(Player viewer) {
        try {
            // Generate hologram entity ID if not set
            if (hologramEntityId == null) {
                hologramEntityId = entityId + 1; // Use next ID
            }
            
            // Spawn TextDisplay entity for hologram name
            PacketContainer packet = new PacketContainer(PacketType.Play.Server.SPAWN_ENTITY);
            
            packet.getIntegers().write(0, hologramEntityId);
            packet.getUUIDs().write(0, UUID.randomUUID());
            packet.getEntityTypeModifier().write(0, EntityType.TEXT_DISPLAY);
            
            Location holoLoc = location.clone().add(0, 0.3, 0); // Slightly above head
            packet.getDoubles().write(0, holoLoc.getX());
            packet.getDoubles().write(1, holoLoc.getY());
            packet.getDoubles().write(2, holoLoc.getZ());
            
            ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
            
            // Set hologram text and properties
            updateHologramText(viewer);
            
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to spawn hologram: " + e.getMessage());
        }
    }
    
    private void updateHologramText(Player viewer) {
        if (hologramEntityId == null) return;
        
        try {
            PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_METADATA);
            packet.getIntegers().write(0, hologramEntityId);
            
            List<WrappedDataValue> data = new ArrayList<>();
            
            // Text
            String display = showNameTag ? getDisplayName() : "";
            data.add(new WrappedDataValue(23, WrappedDataWatcher.Registry.getChatComponentSerializer(), 
                Optional.of(WrappedChatComponent.fromText(display).getHandle())));
            
            // Billboard mode (0 = fixed, 1 = vertical, 2 = horizontal, 3 = center)
            data.add(new WrappedDataValue(15, WrappedDataWatcher.Registry.get(Byte.class), (byte) 3));
            
            // Line width
            data.add(new WrappedDataValue(24, WrappedDataWatcher.Registry.get(Integer.class), 200));
            
            // Background color (transparent with slight darkening)
            data.add(new WrappedDataValue(25, WrappedDataWatcher.Registry.get(Integer.class), 0x80000000));
            
            packet.getDataValueCollectionModifier().write(0, data);
            ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
            
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to update hologram: " + e.getMessage());
        }
    }
    
    private void destroyHologram(Player viewer) {
        if (hologramEntityId == null) return;
        
        try {
            PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_DESTROY);
            packet.getIntLists().write(0, List.of(hologramEntityId));
            ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to destroy hologram: " + e.getMessage());
        }
    }
    
    private void teleportHologram(Player viewer, Location newLoc) {
        if (hologramEntityId == null) return;
        
        try {
            PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_TELEPORT);
            packet.getIntegers().write(0, hologramEntityId);
            
            Location holoLoc = newLoc.clone().add(0, 0.3, 0);
            packet.getDoubles().write(0, holoLoc.getX());
            packet.getDoubles().write(1, holoLoc.getY());
            packet.getDoubles().write(2, holoLoc.getZ());
            packet.getBytes().write(0, (byte) 0);
            packet.getBytes().write(1, (byte) 0);
            packet.getBooleans().write(0, false);
            
            ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to teleport hologram: " + e.getMessage());
        }
    }
    
    public void despawnAll() {
        for (UUID viewerId : new HashSet<>(viewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                despawn(viewer);
            }
        }
        viewers.clear();
        spawned = false;
    }
    
    private void removePlayerInfo(Player viewer) {
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.PLAYER_INFO);
        
        packet.getPlayerInfoAction().write(0, PlayerInfoAction.REMOVE_PLAYER);
        packet.getPlayerInfoDataLists().write(0, List.of(new PlayerInfoData(
            profile,
            20,
            GameMode.SURVIVAL,
            WrappedChatComponent.fromText(name)
        )));
        
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
    }
    
    private void destroyEntity(Player viewer) {
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_DESTROY);
        
        packet.getIntLists().write(0, List.of(entityId));
        
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
    }
    
    public void teleport(Location newLocation) {
        this.location = newLocation.clone();
        this.yaw = newLocation.getYaw();
        this.pitch = newLocation.getPitch();
        
        for (UUID viewerId : new HashSet<>(viewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                teleport(viewer, newLocation);
            }
        }
    }
    
    private void teleport(Player viewer, Location newLocation) {
        try {
            PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_TELEPORT);
            
            packet.getIntegers().write(0, entityId);
            packet.getDoubles().write(0, newLocation.getX());
            packet.getDoubles().write(1, newLocation.getY());
            packet.getDoubles().write(2, newLocation.getZ());
            packet.getBytes().write(0, (byte) ((yaw * 256.0f) / 360.0f));
            packet.getBytes().write(1, (byte) ((pitch * 256.0f) / 360.0f));
            packet.getBooleans().write(0, false);
            
            ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
            
            // Update head rotation after teleport
            updateHeadRotation(viewer);
            
            // Move hologram with NPC
            if (useHologram && hologramEntityId != null) {
                teleportHologram(viewer, newLocation);
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to teleport NPC: " + e.getMessage());
        }
    }
    
    public void setRotation(float yaw, float pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        
        for (UUID viewerId : new HashSet<>(viewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                updateRotation(viewer);
            }
        }
    }
    
    public void lookAt(Location target) {
        Location loc = location.clone();
        double dx = target.getX() - loc.getX();
        double dy = target.getY() - loc.getY();
        double dz = target.getZ() - loc.getZ();
        
        double distanceXZ = Math.sqrt(dx * dx + dz * dz);
        
        // Calculate yaw (horizontal rotation)
        float newYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        
        // Calculate pitch (vertical rotation)
        float newPitch = (float) -Math.toDegrees(Math.atan2(dy, distanceXZ));
        
        // Clamp pitch to valid range (-90 to 90)
        newPitch = Math.max(-90.0f, Math.min(90.0f, newPitch));
        
        setRotation(newYaw, newPitch);
        
        // Also update head rotation for all viewers
        for (UUID viewerId : new HashSet<>(viewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                updateHeadRotation(viewer);
            }
        }
    }
    
    public void setSneaking(boolean sneaking) {
        this.sneaking = sneaking;
        updateMetadata();
    }
    
    public void setGlowing(boolean glowing) {
        this.glowing = glowing;
        updateMetadata();
    }
    
    public void animate(Animation animation) {
        try {
            PacketContainer packet = new PacketContainer(PacketType.Play.Server.ANIMATION);
            
            packet.getIntegers().write(0, entityId);
            packet.getIntegers().write(1, animation.getId());
            
            for (UUID viewerId : new HashSet<>(viewers)) {
                Player viewer = Bukkit.getPlayer(viewerId);
                if (viewer != null && viewer.isOnline()) {
                    ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
                }
            }
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to animate NPC: " + e.getMessage());
        }
    }
    
    public enum Animation {
        SWING_MAIN_HAND(0),
        TAKE_DAMAGE(1),
        LEAVE_BED(2),
        SWING_OFF_HAND(3),
        CRITICAL_EFFECT(4),
        MAGIC_CRITICAL(5);
        
        private final int id;
        
        Animation(int id) {
            this.id = id;
        }
        
        public int getId() {
            return id;
        }
    }
    
    // Equipment methods
    public void setEquipment(org.bukkit.inventory.ItemStack item, EquipmentSlot slot) {
        switch (slot) {
            case HAND -> mainHand = item;
            case OFF_HAND -> offHand = item;
            case HEAD -> helmet = item;
            case CHEST -> chestplate = item;
            case LEGS -> leggings = item;
            case FEET -> boots = item;
        }
        
        // Update equipment for all viewers
        for (UUID viewerId : viewers) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                sendEquipmentPacket(viewer, slot, item);
            }
        }
    }
    
    private void sendEquipmentPacket(Player viewer, EquipmentSlot slot, org.bukkit.inventory.ItemStack item) {
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_EQUIPMENT);
        packet.getIntegers().write(0, entityId);
        
        List<Pair<EnumWrappers.ItemSlot, org.bukkit.inventory.ItemStack>> equipment = new ArrayList<>();
        equipment.add(new Pair<>(slot.toProtocol(), item));
        
        packet.getSlotStackPairLists().write(0, equipment);
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
    }
    
    public void updateAllEquipment(Player viewer) {
        List<Pair<EnumWrappers.ItemSlot, org.bukkit.inventory.ItemStack>> equipment = new ArrayList<>();
        
        if (mainHand != null) equipment.add(new Pair<>(EnumWrappers.ItemSlot.MAINHAND, mainHand));
        if (offHand != null) equipment.add(new Pair<>(EnumWrappers.ItemSlot.OFFHAND, offHand));
        if (helmet != null) equipment.add(new Pair<>(EnumWrappers.ItemSlot.HEAD, helmet));
        if (chestplate != null) equipment.add(new Pair<>(EnumWrappers.ItemSlot.CHEST, chestplate));
        if (leggings != null) equipment.add(new Pair<>(EnumWrappers.ItemSlot.LEGS, leggings));
        if (boots != null) equipment.add(new Pair<>(EnumWrappers.ItemSlot.FEET, boots));
        
        if (equipment.isEmpty()) return;
        
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_EQUIPMENT);
        packet.getIntegers().write(0, entityId);
        packet.getSlotStackPairLists().write(0, equipment);
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
    }
    
    // Health methods
    public void setHealth(double health) {
        this.health = Math.max(0, Math.min(health, maxHealth));
        updateMetadata();
    }
    
    public void damage(double amount) {
        setHealth(health - amount);
        if (health <= 0) {
            animate(Animation.TAKE_DAMAGE);
            // Could trigger death animation here
        }
    }
    
    public double getHealth() { return health; }
    public double getMaxHealth() { return maxHealth; }
    public void setMaxHealth(double maxHealth) { this.maxHealth = maxHealth; }
    
    // Visibility
    public void setInvisible(boolean invisible) {
        this.invisible = invisible;
        updateMetadata();
    }
    
    public boolean isInvisible() { return invisible; }
    
    private void updateMetadata() {
        for (UUID viewerId : viewers) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                sendMetadataPacket(viewer);
            }
        }
    }
    
    private void sendMetadataPacket(Player viewer) {
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_METADATA);
        packet.getIntegers().write(0, entityId);
        
        List<WrappedDataValue> data = new ArrayList<>();
        
        // Entity flags (invisible, sneaking, glowing, etc.)
        byte flags = 0x00;
        if (sneaking) flags |= 0x02;
        if (glowing) flags |= 0x40;
        if (invisible) flags |= 0x20;
        data.add(new WrappedDataValue(0, WrappedDataWatcher.Registry.get(Byte.class), flags));
        
        // Health (optional - for display)
        data.add(new WrappedDataValue(9, WrappedDataWatcher.Registry.get(Float.class), (float) health));
        
        packet.getDataValueCollectionModifier().write(0, data);
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
    }
    
    // Getters and Setters
    public UUID getUuid() { return uuid; }
    public int getEntityId() { return entityId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Location getLocation() { return location; }
    public String getSkinOwner() { return skinOwner; }
    public void setSkinOwner(String skinOwner) { 
        this.skinOwner = skinOwner;
        loadProfile(skinOwner);
    }
    public boolean isSpawned() { return spawned; }
    public Set<UUID> getViewers() { return new HashSet<>(viewers); }
    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }
    public boolean isSneaking() { return sneaking; }
    public boolean isGlowing() { return glowing; }
    
    public enum EquipmentSlot {
        HAND(EnumWrappers.ItemSlot.MAINHAND),
        OFF_HAND(EnumWrappers.ItemSlot.OFFHAND),
        HEAD(EnumWrappers.ItemSlot.HEAD),
        CHEST(EnumWrappers.ItemSlot.CHEST),
        LEGS(EnumWrappers.ItemSlot.LEGS),
        FEET(EnumWrappers.ItemSlot.FEET);
        
        private final EnumWrappers.ItemSlot protocolSlot;
        
        EquipmentSlot(EnumWrappers.ItemSlot protocolSlot) {
            this.protocolSlot = protocolSlot;
        }
        
        public EnumWrappers.ItemSlot toProtocol() {
            return protocolSlot;
        }
    }
    
    public enum SkinModel {
        CLASSIC("default"),    // Steve - 4px arms
        SLIM("slim");           // Alex - 3px arms
        
        private final String modelName;
        
        SkinModel(String modelName) {
            this.modelName = modelName;
        }
        
        public String getModelName() {
            return modelName;
        }
    }
    
    public enum Pose {
        STANDING,
        FALL_FLYING,
        SLEEPING,
        SWIMMING,
        SPIN_ATTACK,
        SNEAKING,
        LONG_JUMPING,
        DYING,
        CROUCHING,
        CRAWLING
    }
    
    // Skin model getters/setters
    public SkinModel getSkinModel() { return skinModel; }
    public void setSkinModel(SkinModel model) { 
        this.skinModel = model;
        // Would need to respawn to change model
    }
    
    // Pose methods
    public void setPose(Pose newPose) {
        this.pose = newPose;
        updateMetadata();
    }
    
    public Pose getPose() { return pose; }
    
    public void sit() {
        setPose(Pose.CROUCHING);
    }
    
    public void stand() {
        setPose(Pose.STANDING);
    }
    
    public void sleep() {
        setPose(Pose.SLEEPING);
    }
    
    public void swim() {
        setPose(Pose.SWIMMING);
    }
    
    // Name tag methods
    public void setDisplayName(String name) {
        this.displayName = name;
    }
    
    public String getDisplayName() {
        return displayName != null ? displayName : name;
    }
    
    public void setShowNameTag(boolean show) {
        this.showNameTag = show;
        // Update tab list entry
        for (UUID viewerId : viewers) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                updatePlayerInfo(viewer);
            }
        }
    }
    
    private void updatePlayerInfo(Player viewer) {
        // Remove and re-add to tab list with new name
        removePlayerInfo(viewer);
        addPlayerInfo(viewer);
    }
    
    public boolean isShowingNameTag() { return showNameTag; }
    
    // Hologram control
    public void setUseHologram(boolean use) {
        this.useHologram = use;
        if (!use && hologramEntityId != null) {
            // Remove holograms
            for (UUID viewerId : viewers) {
                Player viewer = Bukkit.getPlayer(viewerId);
                if (viewer != null && viewer.isOnline()) {
                    destroyHologram(viewer);
                }
            }
        } else if (use && spawned) {
            // Add holograms
            for (UUID viewerId : viewers) {
                Player viewer = Bukkit.getPlayer(viewerId);
                if (viewer != null && viewer.isOnline()) {
                    spawnHologram(viewer);
                }
            }
        }
    }
    
    public boolean isUsingHologram() { return useHologram; }
}
