package com.astral;

import com.astral.npc.NPCManager;
import com.astral.permission.PermissionManager;
import com.astral.nickskin.NickSkinManager;
import com.astral.kit.KitManager;
import com.astral.voicechat.VoiceChatManager;
import com.astral.death.DeathManager;
import com.astral.itemmaker.ItemMakerManager;
import com.astral.creator.CreatorManager;
import com.astral.chat.ChatManager;
import com.astral.warp.WarpManager;
import com.astral.combat.CombatManager;
import com.astral.playercontrol.PlayerControlManager;
import com.astral.stasis.StasisRodManager;
import com.astral.teams.TeamManager;
import com.astral.admin.AdminManager;
import com.astral.watch.WatchManager;
import com.astral.generator.GeneratorManager;
import com.astral.inspect.BlockInspectManager;
import com.astral.world.WorldManager;
import com.astral.world.ChunkRestoreManager;
import com.astral.history.PlayerHistoryManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.command.TabCompleter;

public class AstralEssentials extends JavaPlugin {
    
    private static AstralEssentials instance;
    
    private NPCManager npcManager;
    private PermissionManager permissionManager;
    private NickSkinManager nickSkinManager;
    private KitManager kitManager;
    private VoiceChatManager voiceChatManager;
    private DeathManager deathManager;
    private ItemMakerManager itemMakerManager;
    private CreatorManager creatorManager;
    private ChatManager chatManager;
    private WarpManager warpManager;
    private CombatManager combatManager;
    private PlayerControlManager playerControlManager;
    private StasisRodManager stasisRodManager;
    private TeamManager teamManager;
    private AdminManager adminManager;
    private WatchManager watchManager;
    private GeneratorManager generatorManager;
    private BlockInspectManager blockInspectManager;
    private WorldManager worldManager;
    private PlayerHistoryManager playerHistoryManager;
    private ChunkRestoreManager chunkRestoreManager;
    
    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        
        npcManager = new NPCManager(this);
        permissionManager = new PermissionManager(this);
        nickSkinManager = new NickSkinManager(this);
        kitManager = new KitManager(this);
        voiceChatManager = new VoiceChatManager(this);
        deathManager = new DeathManager(this);
        itemMakerManager = new ItemMakerManager(this);
        creatorManager = new CreatorManager(this);
        chatManager = new ChatManager(this);
        warpManager = new WarpManager(this);
        combatManager = new CombatManager(this);
        playerControlManager = new PlayerControlManager(this);
        stasisRodManager = new StasisRodManager(this);
        teamManager = new TeamManager(this);
        adminManager = new AdminManager(this);
        watchManager = new WatchManager(this);
        generatorManager = new GeneratorManager(this);
        blockInspectManager = new BlockInspectManager(this);
        worldManager = new WorldManager(this);
        playerHistoryManager = new PlayerHistoryManager(this);
        chunkRestoreManager = new ChunkRestoreManager(this);
        
        registerCommands();
        registerListeners();
        
        getLogger().info("§bSciiptededEssentials §fv2.0.1 §aenabled!");
        getLogger().info("§7Experience the way of making content on another level");
    }
    
    @Override
    public void onDisable() {
        if (npcManager != null) npcManager.cleanup();
        if (teamManager != null) teamManager.cleanup();
        if (watchManager != null) watchManager.cleanup();
        if (blockInspectManager != null) blockInspectManager.cleanup();
        if (playerHistoryManager != null) playerHistoryManager.cleanup();
        if (worldManager != null) worldManager.cleanup();
        getLogger().info("§cAstralEssentials disabled!");
    }
    
    private void registerCommands() {
        getCommand("se").setExecutor(new SECommand(this));
        getCommand("se").setTabCompleter((TabCompleter) getCommand("se").getExecutor());
        getCommand("npc").setExecutor(npcManager);
        getCommand("npc").setTabCompleter(npcManager);
        getCommand("seperm").setExecutor(permissionManager);
        getCommand("seperm").setTabCompleter(permissionManager);
        getCommand("featureperms").setExecutor(permissionManager);
        getCommand("featureperms").setTabCompleter(permissionManager);
        getCommand("nick").setExecutor(nickSkinManager);
        getCommand("nick").setTabCompleter(nickSkinManager);
        getCommand("nicklist").setExecutor(nickSkinManager);
        getCommand("skin").setExecutor(nickSkinManager);
        getCommand("skin").setTabCompleter(nickSkinManager);
        getCommand("kit").setExecutor(kitManager);
        getCommand("kit").setTabCompleter(kitManager);
        getCommand("vcmute").setExecutor(voiceChatManager);
        getCommand("vcmute").setTabCompleter(voiceChatManager);
        getCommand("disablemsg").setExecutor(voiceChatManager);
        getCommand("disablemsg").setTabCompleter(voiceChatManager);
        getCommand("ondeath").setExecutor(deathManager);
        getCommand("ondeath").setTabCompleter(deathManager);
        getCommand("itemmaker").setExecutor(itemMakerManager);
        getCommand("repair").setExecutor(itemMakerManager);
        getCommand("repair").setTabCompleter(itemMakerManager);
        getCommand("restock").setExecutor(itemMakerManager);
        getCommand("restock").setTabCompleter(itemMakerManager);
        getCommand("durability").setExecutor(itemMakerManager);
        getCommand("durability").setTabCompleter(itemMakerManager);
        getCommand("dura").setExecutor(itemMakerManager);
        getCommand("dura").setTabCompleter(itemMakerManager);
        getCommand("invsee").setExecutor(itemMakerManager);
        getCommand("invsee").setTabCompleter(itemMakerManager);
        getCommand("recsession").setExecutor(creatorManager);
        getCommand("recsession").setTabCompleter(creatorManager);
        getCommand("sudo").setExecutor(creatorManager);
        getCommand("sudo").setTabCompleter(creatorManager);
        getCommand("inventory").setExecutor(creatorManager);
        getCommand("inventory").setTabCompleter(creatorManager);
        getCommand("gmc").setExecutor(creatorManager);
        getCommand("gmc").setTabCompleter(creatorManager);
        getCommand("gms").setExecutor(creatorManager);
        getCommand("gms").setTabCompleter(creatorManager);
        getCommand("gma").setExecutor(creatorManager);
        getCommand("gma").setTabCompleter(creatorManager);
        getCommand("gmsp").setExecutor(creatorManager);
        getCommand("gmsp").setTabCompleter(creatorManager);
        getCommand("fakedeath").setExecutor(chatManager);
        getCommand("fakedeath").setTabCompleter(chatManager);
        getCommand("fakejoin").setExecutor(chatManager);
        getCommand("fakejoin").setTabCompleter(chatManager);
        getCommand("fakeleave").setExecutor(chatManager);
        getCommand("fakeleave").setTabCompleter(chatManager);
        getCommand("clearchat").setExecutor(chatManager);
        getCommand("clearchatself").setExecutor(chatManager);
        getCommand("chatmute").setExecutor(chatManager);
        getCommand("chatmute").setTabCompleter(chatManager);
        getCommand("togglejoinmessages").setExecutor(chatManager);
        getCommand("togglejoinmessages").setTabCompleter(chatManager);
        getCommand("togglequitmessages").setExecutor(chatManager);
        getCommand("togglequitmessages").setTabCompleter(chatManager);
        getCommand("deathmsgradius").setExecutor(chatManager);
        getCommand("deathmsgradius").setTabCompleter(chatManager);
        getCommand("warp").setExecutor(warpManager);
        getCommand("warp").setTabCompleter(warpManager);
        getCommand("top").setExecutor(warpManager);
        getCommand("worldtp").setExecutor(warpManager);
        getCommand("worldtp").setTabCompleter(warpManager);
        getCommand("otp").setExecutor(warpManager);
        getCommand("otp").setTabCompleter(warpManager);
        getCommand("pot").setExecutor(combatManager);
        getCommand("pot").setTabCompleter(combatManager);
        getCommand("pvp").setExecutor(combatManager);
        getCommand("pvp").setTabCompleter(combatManager);
        getCommand("totem").setExecutor(combatManager);
        getCommand("totem").setTabCompleter(combatManager);
        getCommand("randomhead").setExecutor(combatManager);
        getCommand("randomhead").setTabCompleter(combatManager);
        getCommand("halfheart").setExecutor(playerControlManager);
        getCommand("keepinv").setExecutor(playerControlManager);
        getCommand("freeze").setExecutor(playerControlManager);
        getCommand("freeze").setTabCompleter(playerControlManager);
        getCommand("invis").setExecutor(playerControlManager);
        getCommand("invis").setTabCompleter(playerControlManager);
        getCommand("heal").setExecutor(playerControlManager);
        getCommand("heal").setTabCompleter(playerControlManager);
        getCommand("feed").setExecutor(playerControlManager);
        getCommand("feed").setTabCompleter(playerControlManager);
        getCommand("health").setExecutor(playerControlManager);
        getCommand("health").setTabCompleter(playerControlManager);
        getCommand("hunger").setExecutor(playerControlManager);
        getCommand("hunger").setTabCompleter(playerControlManager);
        getCommand("endersee").setExecutor(playerControlManager);
        getCommand("stasisrod").setExecutor(stasisRodManager);
        getCommand("stasisrod").setTabCompleter(stasisRodManager);
        getCommand("team").setExecutor(teamManager);
        getCommand("team").setTabCompleter(teamManager);
        getCommand("vanish").setExecutor(adminManager);
        getCommand("serverlock").setExecutor(adminManager);
        getCommand("serverlock").setTabCompleter(adminManager);
        getCommand("build").setExecutor(adminManager);
        getCommand("build").setTabCompleter(adminManager);
        getCommand("break").setExecutor(adminManager);
        getCommand("break").setTabCompleter(adminManager);
        getCommand("broadcast").setExecutor(adminManager);
        getCommand("autoclear").setExecutor(adminManager);
        getCommand("autoclear").setTabCompleter(adminManager);
        getCommand("watch").setExecutor(watchManager);
        getCommand("watch").setTabCompleter(watchManager);
        getCommand("unwatch").setExecutor(watchManager);
        getCommand("unwatch").setTabCompleter(watchManager);
        getCommand("gen").setExecutor(generatorManager);
        getCommand("gen").setTabCompleter(generatorManager);
        getCommand("inspect").setExecutor(blockInspectManager);
        getCommand("inspect").setTabCompleter(blockInspectManager);
        getCommand("weatherlock").setExecutor(worldManager);
        getCommand("weatherlock").setTabCompleter(worldManager);
        getCommand("timelock").setExecutor(worldManager);
        getCommand("timelock").setTabCompleter(worldManager);
        getCommand("day").setExecutor(worldManager);
        getCommand("night").setExecutor(worldManager);
        getCommand("noon").setExecutor(worldManager);
        getCommand("midnight").setExecutor(worldManager);
        getCommand("worldborder").setExecutor(worldManager);
        getCommand("worldborder").setTabCompleter(worldManager);
        getCommand("chunkrestore").setExecutor(chunkRestoreManager);
        getCommand("chunkrestore").setTabCompleter(chunkRestoreManager);
        getCommand("chunkr").setExecutor(chunkRestoreManager);
        getCommand("crestore").setExecutor(chunkRestoreManager);
        getCommand("history").setExecutor(playerHistoryManager);
        getCommand("history").setTabCompleter(playerHistoryManager);
    }
    
    private void registerListeners() {
        getServer().getPluginManager().registerEvents(npcManager, this);
        getServer().getPluginManager().registerEvents(nickSkinManager, this);
        getServer().getPluginManager().registerEvents(deathManager, this);
        getServer().getPluginManager().registerEvents(itemMakerManager, this);
        getServer().getPluginManager().registerEvents(creatorManager, this);
        getServer().getPluginManager().registerEvents(chatManager, this);
        getServer().getPluginManager().registerEvents(combatManager, this);
    }
    
    public static AstralEssentials getInstance() { return instance; }
    
    public NPCManager getNPCManager() { return npcManager; }
    public PermissionManager getPermissionManager() { return permissionManager; }
    public NickSkinManager getNickSkinManager() { return nickSkinManager; }
    public KitManager getKitManager() { return kitManager; }
    public VoiceChatManager getVoiceChatManager() { return voiceChatManager; }
    public DeathManager getDeathManager() { return deathManager; }
    public ItemMakerManager getItemMakerManager() { return itemMakerManager; }
    public CreatorManager getCreatorManager() { return creatorManager; }
    public ChatManager getChatManager() { return chatManager; }
    public WarpManager getWarpManager() { return warpManager; }
    public CombatManager getCombatManager() { return combatManager; }
    public PlayerControlManager getPlayerControlManager() { return playerControlManager; }
    public StasisRodManager getStasisRodManager() { return stasisRodManager; }
    public TeamManager getTeamManager() { return teamManager; }
    public AdminManager getAdminManager() { return adminManager; }
    public WatchManager getWatchManager() { return watchManager; }
    public GeneratorManager getGeneratorManager() { return generatorManager; }
    public BlockInspectManager getBlockInspectManager() { return blockInspectManager; }
    public WorldManager getWorldManager() { return worldManager; }
    public PlayerHistoryManager getPlayerHistoryManager() { return playerHistoryManager; }
}
