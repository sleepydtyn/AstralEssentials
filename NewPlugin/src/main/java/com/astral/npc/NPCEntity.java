package com.astral.npc;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class NPCEntity {
    private final int id;
    private String name;
    private Location location;
    private String skinOwner;
    private String command;
    private boolean behaviorEnabled;
    private String kitName;

    // AI Behavior
    private AIBehavior aiBehavior = AIBehavior.STATIONARY;
    private UUID targetPlayer;
    private double attackRange = 3.0;
    private double aggroRange = 10.0;
    private int attackDamage = 2;
    private long lastAttackTime = 0;
    private long attackCooldown = 1000; // 1 second
    private Location patrolCenter;
    private double patrolRadius = 10.0;

    // Recording area boundary
    private Location boundaryMin;
    private Location boundaryMax;
    private boolean hasBoundary = false;

    // Equipment storage
    private Map<String, ItemStack> equipment = new HashMap<>();

    public enum AIBehavior {
        STATIONARY("Stationary", "Stays in place"),
        WANDER("Wander", "Randomly moves around"),
        PATROL("Patrol", "Patrols around center"),
        GUARD("Guard", "Attacks hostile players"),
        TARGET("Target", "Fights specific player"),
        AGGRESSIVE("Aggressive", "Attacks nearby players");

        private final String display;
        private final String description;

        AIBehavior(String display, String description) {
            this.display = display;
            this.description = description;
        }

        public String getDisplay() { return display; }
        public String getDescription() { return description; }
    }

    public NPCEntity(int id, String name, Location location) {
        this.id = id;
        this.name = name;
        this.location = location;
        this.skinOwner = name;
        this.behaviorEnabled = false;
        this.patrolCenter = location.clone();
    }

    public NPCEntity(int id, String name, Location location, String skinOwner) {
        this.id = id;
        this.name = name;
        this.location = location;
        this.skinOwner = skinOwner;
        this.behaviorEnabled = false;
        this.patrolCenter = location.clone();
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Location getLocation() { return location; }
    public void setLocation(Location location) { this.location = location; }
    public String getSkinOwner() { return skinOwner; }
    public void setSkinOwner(String skinOwner) { this.skinOwner = skinOwner; }
    public String getCommand() { return command; }
    public void setCommand(String command) { this.command = command; }
    public boolean isBehaviorEnabled() { return behaviorEnabled; }
    public void setBehaviorEnabled(boolean enabled) { this.behaviorEnabled = enabled; }
    public String getKitName() { return kitName; }
    public void setKitName(String kitName) { this.kitName = kitName; }

    public AIBehavior getAIBehavior() { return aiBehavior; }
    public void setAIBehavior(AIBehavior behavior) { this.aiBehavior = behavior; }
    public UUID getTargetPlayer() { return targetPlayer; }
    public void setTargetPlayer(UUID target) { this.targetPlayer = target; }
    public double getAttackRange() { return attackRange; }
    public void setAttackRange(double range) { this.attackRange = range; }
    public double getAggroRange() { return aggroRange; }
    public void setAggroRange(double range) { this.aggroRange = range; }
    public int getAttackDamage() { return attackDamage; }
    public void setAttackDamage(int damage) { this.attackDamage = damage; }
    public long getLastAttackTime() { return lastAttackTime; }
    public void setLastAttackTime(long time) { this.lastAttackTime = time; }
    public long getAttackCooldown() { return attackCooldown; }
    public void setAttackCooldown(long cooldown) { this.attackCooldown = cooldown; }
    public Location getPatrolCenter() { return patrolCenter; }
    public void setPatrolCenter(Location center) { this.patrolCenter = center; }
    public double getPatrolRadius() { return patrolRadius; }
    public void setPatrolRadius(double radius) { this.patrolRadius = radius; }
    public Location getBoundaryMin() { return boundaryMin; }
    public void setBoundaryMin(Location min) { this.boundaryMin = min; }
    public Location getBoundaryMax() { return boundaryMax; }
    public void setBoundaryMax(Location max) { this.boundaryMax = max; }
    public boolean hasBoundary() { return hasBoundary; }
    public void setHasBoundary(boolean has) { this.hasBoundary = has; }

    public boolean isWithinBoundary(Location loc) {
        if (!hasBoundary || boundaryMin == null || boundaryMax == null) return true;
        return loc.getX() >= boundaryMin.getX() && loc.getX() <= boundaryMax.getX() &&
               loc.getZ() >= boundaryMin.getZ() && loc.getZ() <= boundaryMax.getZ();
    }

    public Location clampToBoundary(Location loc) {
        if (!hasBoundary || boundaryMin == null || boundaryMax == null) return loc;

        double x = Math.max(boundaryMin.getX(), Math.min(boundaryMax.getX(), loc.getX()));
        double z = Math.max(boundaryMin.getZ(), Math.min(boundaryMax.getZ(), loc.getZ()));

        Location clamped = loc.clone();
        clamped.setX(x);
        clamped.setZ(z);
        return clamped;
    }

    public boolean canAttack() {
        return System.currentTimeMillis() - lastAttackTime >= attackCooldown;
    }

    public void resetAttackCooldown() {
        this.lastAttackTime = System.currentTimeMillis();
    }

    public void setEquipment(String slot, ItemStack item) {
        this.equipment.put(slot, item);
    }

    public ItemStack getEquipment(String slot) {
        return this.equipment.get(slot);
    }

    public Map<String, ItemStack> getAllEquipment() {
        return new HashMap<>(this.equipment);
    }
}
