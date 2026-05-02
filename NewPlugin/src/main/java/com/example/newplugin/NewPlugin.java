package com.example.newplugin;

import org.bukkit.plugin.java.JavaPlugin;

public class NewPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        getLogger().info("NewPlugin enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("NewPlugin disabled!");
    }
}
