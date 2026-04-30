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

public class PlayerNPC {
    private final Plugin plugin;
    private final UUID uuid;
    private final int entityId;
    private String name;
    private Location location;
    private String skinOwner;
    private WrappedGameProfile profile;
    private boolean spawned = false;
    private final Set<UUID> viewers = new HashSet<>();
    
    // NPC Data
    private float yaw = 0;
    private float pitch = 0;
    private boolean sneaking = false;
    private boolean glowing = false;
    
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
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                WrappedGameProfile profile = WrappedGameProfile.fromName(username);
                this.profile = profile;
            } catch (Exception e) {
                // Fallback to empty profile
                this.profile = new WrappedGameProfile(uuid, name);
            }
        });
    }
    
    public CompletableFuture<Void> spawn(Player viewer) {
        return CompletableFuture.runAsync(() -> {
            if (spawned && viewers.contains(viewer.getUniqueId())) {
                return;
            }
            
            try {
                // Wait for profile to load
                int attempts = 0;
                while (profile == null && attempts < 50) {
                    Thread.sleep(50);
                    attempts++;
                }
                
                if (profile == null) {
                    profile = new WrappedGameProfile(uuid, name);
                }
                
                Bukkit.getScheduler().runTask(plugin, () -> {
                    // Add to tab list
                    addPlayerInfo(viewer);
                    
                    // Spawn entity
                    spawnEntity(viewer);
                    
                    // Update rotation
                    updateRotation(viewer);
                    
                    viewers.add(viewer.getUniqueId());
                    spawned = true;
                });
            } catch (Exception e) {
                e.printStackTrace();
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
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_ROTATION);
        
        packet.getIntegers().write(0, entityId);
        packet.getBytes().write(0, (byte) (yaw * 256 / 360));
        packet.getBytes().write(1, (byte) (pitch * 256 / 360));
        packet.getBooleans().write(0, true);
        
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
    }
    
    public void despawn(Player viewer) {
        if (!viewers.contains(viewer.getUniqueId())) {
            return;
        }
        
        // Remove from tab list
        removePlayerInfo(viewer);
        
        // Destroy entity
        destroyEntity(viewer);
        
        viewers.remove(viewer.getUniqueId());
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
        
        for (UUID viewerId : new HashSet<>(viewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                teleport(viewer, newLocation);
            }
        }
    }
    
    private void teleport(Player viewer, Location newLocation) {
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_TELEPORT);
        
        packet.getIntegers().write(0, entityId);
        packet.getDoubles().write(0, newLocation.getX());
        packet.getDoubles().write(1, newLocation.getY());
        packet.getDoubles().write(2, newLocation.getZ());
        packet.getBytes().write(0, (byte) (yaw * 256 / 360));
        packet.getBytes().write(1, (byte) (pitch * 256 / 360));
        packet.getBooleans().write(0, false);
        
        ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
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
        Location loc = location;
        double dx = target.getX() - loc.getX();
        double dy = target.getY() - loc.getY();
        double dz = target.getZ() - loc.getZ();
        
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        
        yaw = (float) Math.toDegrees(Math.atan2(-dz, dx)) - 90;
        pitch = (float) -Math.toDegrees(Math.asin(dy / distance));
        
        setRotation(yaw, pitch);
    }
    
    public void setSneaking(boolean sneaking) {
        this.sneaking = sneaking;
        
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_METADATA);
        
        packet.getIntegers().write(0, entityId);
        
        List<WrappedDataValue> data = new ArrayList<>();
        data.add(new WrappedDataValue(0, WrappedDataWatcher.Registry.get(Byte.class), 
            (byte) (sneaking ? 0x02 : 0x00)));
        
        packet.getDataValueCollectionModifier().write(0, data);
        
        for (UUID viewerId : new HashSet<>(viewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
            }
        }
    }
    
    public void setGlowing(boolean glowing) {
        this.glowing = glowing;
        
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ENTITY_METADATA);
        
        packet.getIntegers().write(0, entityId);
        
        List<WrappedDataValue> data = new ArrayList<>();
        byte flags = (byte) (glowing ? 0x40 : 0x00);
        data.add(new WrappedDataValue(0, WrappedDataWatcher.Registry.get(Byte.class), flags));
        
        packet.getDataValueCollectionModifier().write(0, data);
        
        for (UUID viewerId : new HashSet<>(viewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
            }
        }
    }
    
    public void animate(Animation animation) {
        PacketContainer packet = new PacketContainer(PacketType.Play.Server.ANIMATION);
        
        packet.getIntegers().write(0, entityId);
        packet.getIntegers().write(1, animation.getId());
        
        for (UUID viewerId : new HashSet<>(viewers)) {
            Player viewer = Bukkit.getPlayer(viewerId);
            if (viewer != null && viewer.isOnline()) {
                ProtocolLibrary.getProtocolManager().sendServerPacket(viewer, packet);
            }
        }
    }
    
    public enum Animation {
        SWING_MAIN_HAND(0),
        TAKE_DAMAGE(1),
        LEAVE_BED(2),
        SWING_OFF_HAND(3),
        CRITICAL_EFFECT(4);
        
        private final int id;
        
        Animation(int id) {
            this.id = id;
        }
        
        public int getId() {
            return id;
        }
    }
    
    // Getters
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
}
