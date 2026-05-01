package com.astral.kit;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class Kit {
    private final String name;
    private final List<ItemStack> items;
    private Material icon;
    private int cooldownSeconds;
    private boolean randomized;
    private boolean saveEnderChest;
    
    public Kit(String name, ItemStack[] contents, Material icon) {
        this.name = name;
        this.items = new ArrayList<>();
        for (ItemStack item : contents) {
            if (item != null && item.getType() != Material.AIR) {
                this.items.add(item.clone());
            }
        }
        this.icon = icon;
        this.cooldownSeconds = 0;
        this.randomized = false;
        this.saveEnderChest = false;
    }
    
    public String getName() { return name; }
    public List<ItemStack> getItems() { return new ArrayList<>(items); }
    public int getItemCount() { return items.size(); }
    public Material getIcon() { return icon; }
    public void setIcon(Material icon) { this.icon = icon; }
    public int getCooldownSeconds() { return cooldownSeconds; }
    public void setCooldownSeconds(int seconds) { this.cooldownSeconds = seconds; }
    public boolean isRandomized() { return randomized; }
    public void setRandomized(boolean randomized) { this.randomized = randomized; }
    public boolean isSaveEnderChest() { return saveEnderChest; }
    public void setSaveEnderChest(boolean save) { this.saveEnderChest = save; }
}
