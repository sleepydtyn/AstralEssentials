package com.astral.teams;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;

import java.util.*;
import java.util.stream.Collectors;

public class TeamManager implements CommandExecutor, Listener, TabCompleter {
    
    private final AstralEssentials plugin;
    private final Scoreboard scoreboard;
    private final Map<String, TeamData> teams = new HashMap<>();
    private final Map<UUID, String> playerTeams = new HashMap<>();
    
    public TeamManager(AstralEssentials plugin) {
        this.plugin = plugin;
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        this.scoreboard = manager != null ? manager.getMainScoreboard() : null;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.team")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }
        
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        
        String action = args[0].toLowerCase();
        
        switch (action) {
            case "create":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /team create <name>");
                    return true;
                }
                createTeam(sender, args[1]);
                break;
            case "join":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /team join <team>");
                    return true;
                }
                if (!(sender instanceof Player)) {
                    sender.sendMessage(ChatColor.RED + "Players only.");
                    return true;
                }
                joinTeam((Player) sender, args[1]);
                break;
            case "leave":
                if (!(sender instanceof Player)) {
                    sender.sendMessage(ChatColor.RED + "Players only.");
                    return true;
                }
                leaveTeam((Player) sender);
                break;
            case "add":
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /team add <player/all/random> <team> [number]");
                    return true;
                }
                addToTeam(sender, args[1], args[2], args.length > 3 ? args[3] : null);
                break;
            case "friendlyfire":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /team friendlyfire <team> [on|off]");
                    return true;
                }
                toggleFriendlyFire(sender, args[1], args.length > 2 ? args[2] : null);
                break;
            case "nametags":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /team nametags <team> [on|off]");
                    return true;
                }
                toggleNametags(sender, args[1], args.length > 2 ? args[2] : null);
                break;
            case "tabcolor":
                if (args.length < 3) {
                    sender.sendMessage(ChatColor.RED + "Usage: /team tabcolor <team> <color>");
                    return true;
                }
                setTabColor(sender, args[1], args[2]);
                break;
            default:
                sendHelp(sender);
        }
        
        return true;
    }
    
    private void createTeam(CommandSender sender, String name) {
        if (teams.containsKey(name.toLowerCase())) {
            sender.sendMessage(ChatColor.RED + "Team '" + name + "' already exists.");
            return;
        }
        
        TeamData team = new TeamData(name);
        teams.put(name.toLowerCase(), team);
        
        // Create scoreboard team
        if (scoreboard != null) {
            Team sbTeam = scoreboard.registerNewTeam(name);
            sbTeam.setAllowFriendlyFire(false);
            sbTeam.setCanSeeFriendlyInvisibles(true);
        }
        
        sender.sendMessage(ChatColor.GREEN + "✓ Created team: " + ChatColor.WHITE + name);
    }
    
    private void joinTeam(Player player, String teamName) {
        TeamData team = teams.get(teamName.toLowerCase());
        if (team == null) {
            player.sendMessage(ChatColor.RED + "Team '" + teamName + "' not found.");
            return;
        }
        
        // Remove from old team
        leaveTeam(player);
        
        // Add to new team
        team.addMember(player.getUniqueId());
        playerTeams.put(player.getUniqueId(), teamName.toLowerCase());
        
        // Update scoreboard
        if (scoreboard != null) {
            Team sbTeam = scoreboard.getTeam(teamName);
            if (sbTeam != null) {
                sbTeam.addPlayer(player);
            }
        }
        
        player.sendMessage(ChatColor.GREEN + "✓ You joined team: " + ChatColor.WHITE + teamName);
        
        // Notify team
        for (UUID memberId : team.getMembers()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null && !member.equals(player)) {
                member.sendMessage(ChatColor.GREEN + "✓ " + player.getName() + " joined your team!");
            }
        }
    }
    
    private void leaveTeam(Player player) {
        String currentTeam = playerTeams.get(player.getUniqueId());
        if (currentTeam == null) {
            player.sendMessage(ChatColor.RED + "You are not in a team.");
            return;
        }
        
        TeamData team = teams.get(currentTeam);
        if (team != null) {
            team.removeMember(player.getUniqueId());
        }
        
        // Update scoreboard
        if (scoreboard != null) {
            for (Team t : scoreboard.getTeams()) {
                if (t.hasPlayer(player)) {
                    t.removePlayer(player);
                }
            }
        }
        
        playerTeams.remove(player.getUniqueId());
        player.sendMessage(ChatColor.YELLOW + "You left your team.");
    }
    
    private void addToTeam(CommandSender sender, String target, String teamName, String number) {
        TeamData team = teams.get(teamName.toLowerCase());
        if (team == null) {
            sender.sendMessage(ChatColor.RED + "Team '" + teamName + "' not found.");
            return;
        }
        
        if (target.equalsIgnoreCase("all")) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!playerTeams.containsKey(p.getUniqueId())) {
                    joinTeam(p, teamName);
                }
            }
            sender.sendMessage(ChatColor.GREEN + "✓ Added all players to " + teamName);
        } else if (target.equalsIgnoreCase("random")) {
            int count = number != null ? Integer.parseInt(number) : 1;
            List<Player> available = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!playerTeams.containsKey(p.getUniqueId())) {
                    available.add(p);
                }
            }
            
            Collections.shuffle(available);
            for (int i = 0; i < Math.min(count, available.size()); i++) {
                joinTeam(available.get(i), teamName);
            }
            sender.sendMessage(ChatColor.GREEN + "✓ Added " + Math.min(count, available.size()) + " random players to " + teamName);
        } else {
            Player player = Bukkit.getPlayer(target);
            if (player == null) {
                sender.sendMessage(ChatColor.RED + "Player not found.");
                return;
            }
            joinTeam(player, teamName);
            sender.sendMessage(ChatColor.GREEN + "✓ Added " + player.getName() + " to " + teamName);
        }
    }
    
    private void toggleFriendlyFire(CommandSender sender, String teamName, String state) {
        TeamData team = teams.get(teamName.toLowerCase());
        if (team == null) {
            sender.sendMessage(ChatColor.RED + "Team not found.");
            return;
        }
        
        if (state == null) {
            team.setFriendlyFire(!team.isFriendlyFire());
        } else {
            team.setFriendlyFire(state.equalsIgnoreCase("on"));
        }
        
        // Update scoreboard
        if (scoreboard != null) {
            Team sbTeam = scoreboard.getTeam(teamName);
            if (sbTeam != null) {
                sbTeam.setAllowFriendlyFire(team.isFriendlyFire());
            }
        }
        
        sender.sendMessage(ChatColor.GREEN + "✓ Friendly fire " + (team.isFriendlyFire() ? "enabled" : "disabled") + " for " + teamName);
    }
    
    private void toggleNametags(CommandSender sender, String teamName, String state) {
        TeamData team = teams.get(teamName.toLowerCase());
        if (team == null) {
            sender.sendMessage(ChatColor.RED + "Team not found.");
            return;
        }
        
        if (state == null) {
            team.setNametagsVisible(!team.isNametagsVisible());
        } else {
            team.setNametagsVisible(state.equalsIgnoreCase("on"));
        }
        
        sender.sendMessage(ChatColor.GREEN + "✓ Nametags " + (team.isNametagsVisible() ? "visible" : "hidden") + " for " + teamName);
    }
    
    private void setTabColor(CommandSender sender, String teamName, String color) {
        TeamData team = teams.get(teamName.toLowerCase());
        if (team == null) {
            sender.sendMessage(ChatColor.RED + "Team not found.");
            return;
        }
        
        ChatColor chatColor;
        try {
            chatColor = ChatColor.valueOf(color.toUpperCase());
        } catch (IllegalArgumentException e) {
            sender.sendMessage(ChatColor.RED + "Invalid color. Use: red, blue, green, yellow, etc.");
            return;
        }
        
        team.setTabColor(chatColor);
        
        // Update scoreboard
        if (scoreboard != null) {
            Team sbTeam = scoreboard.getTeam(teamName);
            if (sbTeam != null) {
                sbTeam.setColor(org.bukkit.ChatColor.valueOf(color.toUpperCase()));
            }
        }
        
        sender.sendMessage(ChatColor.GREEN + "✓ Tab color set to " + chatColor + color + ChatColor.GREEN + " for " + teamName);
    }
    
    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player) || !(event.getDamager() instanceof Player)) {
            return;
        }
        
        Player victim = (Player) event.getEntity();
        Player attacker = (Player) event.getDamager();
        
        String victimTeam = playerTeams.get(victim.getUniqueId());
        String attackerTeam = playerTeams.get(attacker.getUniqueId());
        
        if (victimTeam != null && victimTeam.equals(attackerTeam)) {
            TeamData team = teams.get(victimTeam);
            if (team != null && !team.isFriendlyFire()) {
                event.setCancelled(true);
                attacker.sendMessage(ChatColor.RED + "Friendly fire is disabled for your team!");
            }
        }
    }
    
    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "=== Team System ===");
        sender.sendMessage(ChatColor.GRAY + "/team create <name> - Create a new team");
        sender.sendMessage(ChatColor.GRAY + "/team join <team> - Join a team");
        sender.sendMessage(ChatColor.GRAY + "/team leave - Leave current team");
        sender.sendMessage(ChatColor.GRAY + "/team add <player/all/random> <team> - Add players");
        sender.sendMessage(ChatColor.GRAY + "/team friendlyfire <team> [on|off] - Toggle friendly fire");
        sender.sendMessage(ChatColor.GRAY + "/team nametags <team> [on|off] - Toggle nametags");
        sender.sendMessage(ChatColor.GRAY + "/team tabcolor <team> <color> - Set tab color");
    }
    
    public void cleanup() {
        if (scoreboard != null) {
            for (Team team : scoreboard.getTeams()) {
                team.unregister();
            }
        }
    }
    
    private static class TeamData {
        private final String name;
        private final Set<UUID> members = new HashSet<>();
        private boolean friendlyFire = false;
        private boolean nametagsVisible = true;
        private ChatColor tabColor = ChatColor.WHITE;
        
        TeamData(String name) {
            this.name = name;
        }
        
        String getName() { return name; }
        Set<UUID> getMembers() { return new HashSet<>(members); }
        void addMember(UUID id) { members.add(id); }
        void removeMember(UUID id) { members.remove(id); }
        boolean isFriendlyFire() { return friendlyFire; }
        void setFriendlyFire(boolean enabled) { this.friendlyFire = enabled; }
        boolean isNametagsVisible() { return nametagsVisible; }
        void setNametagsVisible(boolean visible) { this.nametagsVisible = visible; }
        ChatColor getTabColor() { return tabColor; }
        void setTabColor(ChatColor color) { this.tabColor = color; }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("create", "join", "leave", "add", "friendlyfire", "nametags", "tabcolor");
        }
        if (args.length == 2) {
        }
        return suggestions;
    }
    
    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.AQUA + "=== Team System ===");
        sender.sendMessage(ChatColor.GRAY + "/team create <name> - Create a new team");
        sender.sendMessage(ChatColor.GRAY + "/team join <team> - Join a team");
        sender.sendMessage(ChatColor.GRAY + "/team leave - Leave current team");
        sender.sendMessage(ChatColor.GRAY + "/team add <player/all/random> <team> - Add players");
        sender.sendMessage(ChatColor.GRAY + "/team friendlyfire <team> [on|off] - Toggle friendly fire");
        sender.sendMessage(ChatColor.GRAY + "/team nametags <team> [on|off] - Toggle nametags");
        sender.sendMessage(ChatColor.GRAY + "/team tabcolor <team> <color> - Set tab color");
    }
    
    public void cleanup() {
        if (scoreboard != null) {
            for (Team team : scoreboard.getTeams()) {
                team.unregister();
            }
        }
        // Save team data to config
        for (Map.Entry<String, TeamData> entry : teams.entrySet()) {
            String path = "teams." + entry.getKey();
            plugin.getConfig().set(path + ".friendlyFire", entry.getValue().isFriendlyFire());
            plugin.getConfig().set(path + ".nametagsVisible", entry.getValue().isNametagsVisible());
            plugin.getConfig().set(path + ".tabColor", entry.getValue().getTabColor().name());
        }
        plugin.saveConfig();
    }

    private static class TeamData {
        private final String name;
        private final Set<UUID> members = new HashSet<>();
        private boolean friendlyFire = false;
        private boolean nametagsVisible = true;
        private ChatColor tabColor = ChatColor.WHITE;
            
        TeamData(String name) {
            this.name = name;
        }
            
        String getName() { return name; }
        Set<UUID> getMembers() { return new HashSet<>(members); }
        void addMember(UUID id) { members.add(id); }
        void removeMember(UUID id) { members.remove(id); }
        boolean isFriendlyFire() { return friendlyFire; }
        void setFriendlyFire(boolean enabled) { this.friendlyFire = enabled; }
        boolean isNametagsVisible() { return nametagsVisible; }
        void setNametagsVisible(boolean visible) { this.nametagsVisible = visible; }
        ChatColor getTabColor() { return tabColor; }
        void setTabColor(ChatColor color) { this.tabColor = color; }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("create", "join", "leave", "add", "friendlyfire", "nametags", "tabcolor");
        }
        if (args.length == 2) {
            String subcmd = args[0].toLowerCase();
            if (subcmd.equals("join") || subcmd.equals("friendlyfire") || subcmd.equals("nametags") || subcmd.equals("tabcolor")) {
                return new ArrayList<>(teams.keySet());
            }
            if (subcmd.equals("add")) {
                List<String> suggestions = Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
                suggestions.addAll(Arrays.asList("all", "random"));
                return suggestions;
            }
        }
        return new ArrayList<>();
    }
}
