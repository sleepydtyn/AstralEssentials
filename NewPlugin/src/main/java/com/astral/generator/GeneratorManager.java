package com.astral.generator;

import com.astral.AstralEssentials;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.stream.Collectors;

public class GeneratorManager implements CommandExecutor, TabCompleter {

    private final AstralEssentials plugin;
    private final Random random = new Random();

    public GeneratorManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("gen")) return false;

        if (!sender.hasPermission("astral.generator")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Player only command.");
            return true;
        }

        Player player = (Player) sender;

        if (args.length < 1) {
            sendHelp(player);
            return true;
        }

        String shape = args[0].toLowerCase();
        Location center = player.getLocation();
        int radius = args.length > 1 ? parseInt(args[1], 5) : 5;

        switch (shape) {
            case "sphere":
            case "ball":
                generateSphere(player, center, radius, Material.STONE);
                break;
            case "ores":
            case "oresphere":
                generateOreSphere(player, center, radius);
                break;
            case "forest":
            case "trees":
                generateForest(player, center, radius);
                break;
            case "maze":
                generateMaze(player, center, radius);
                break;
            case "platform":
            case "flat":
                generatePlatform(player, center, radius);
                break;
            case "hollow":
            case "hollowsphere":
                generateHollowSphere(player, center, radius);
                break;
            case "pillar":
            case "column":
                generatePillar(player, center, radius, args.length > 2 ? parseInt(args[2], 10) : 10);
                break;
            case "clear":
            case "airsphere":
                generateClearSphere(player, center, radius);
                break;
            case "wall":
                generateWall(player, center, radius, args.length > 2 ? parseInt(args[2], 3) : 3);
                break;
            default:
                player.sendMessage(ChatColor.RED + "Unknown shape. Use /gen for list.");
                return true;
        }

        return true;
    }

    private void sendHelp(Player player) {
        player.sendMessage(ChatColor.BLUE + "=== Generator Scripts ===");
        player.sendMessage(ChatColor.YELLOW + "/gen sphere <radius>" + ChatColor.GRAY + " - Stone sphere");
        player.sendMessage(ChatColor.YELLOW + "/gen oresphere <radius>" + ChatColor.GRAY + " - Sphere with ores");
        player.sendMessage(ChatColor.YELLOW + "/gen forest <radius>" + ChatColor.GRAY + " - Tree forest");
        player.sendMessage(ChatColor.YELLOW + "/gen maze <radius>" + ChatColor.GRAY + " - Random maze");
        player.sendMessage(ChatColor.YELLOW + "/gen platform <radius>" + ChatColor.GRAY + " - Flat stone platform");
        player.sendMessage(ChatColor.YELLOW + "/gen hollowsphere <radius>" + ChatColor.GRAY + " - Hollow sphere");
        player.sendMessage(ChatColor.YELLOW + "/gen pillar <radius> <height>" + ChatColor.GRAY + " - Stone pillar");
        player.sendMessage(ChatColor.YELLOW + "/gen clear <radius>" + ChatColor.GRAY + " - Clears sphere to air");
        player.sendMessage(ChatColor.YELLOW + "/gen wall <length> <height>" + ChatColor.GRAY + " - Stone wall");
    }

    private int parseInt(String s, int def) {
        try {
            return Math.min(Math.max(Integer.parseInt(s), 1), 50);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private void generateSphere(Player player, Location center, int radius, Material material) {
        player.sendMessage(ChatColor.YELLOW + "Generating sphere (radius: " + radius + ")...");

        new BukkitRunnable() {
            int x = -radius;

            @Override
            public void run() {
                int blocksThisTick = 0;
                World world = center.getWorld();

                while (x <= radius && blocksThisTick < 1000) {
                    for (int y = -radius; y <= radius; y++) {
                        for (int z = -radius; z <= radius; z++) {
                            if (x*x + y*y + z*z <= radius*radius) {
                                Block block = world.getBlockAt(center.getBlockX() + x, center.getBlockY() + y, center.getBlockZ() + z);
                                block.setType(material, false);
                                blocksThisTick++;
                            }
                        }
                    }
                    x++;
                }

                if (x > radius) {
                    player.sendMessage(ChatColor.GREEN + "✓ Sphere generated!");
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    private void generateOreSphere(Player player, Location center, int radius) {
        player.sendMessage(ChatColor.YELLOW + "Generating ore sphere (radius: " + radius + ")...");

        Material[] ores = {Material.COAL_ORE, Material.IRON_ORE, Material.GOLD_ORE, 
                          Material.REDSTONE_ORE, Material.LAPIS_ORE, Material.DIAMOND_ORE, Material.EMERALD_ORE};
        double[] chances = {0.3, 0.2, 0.1, 0.08, 0.06, 0.03, 0.02};

        new BukkitRunnable() {
            int x = -radius;

            @Override
            public void run() {
                int blocksThisTick = 0;
                World world = center.getWorld();

                while (x <= radius && blocksThisTick < 1000) {
                    for (int y = -radius; y <= radius; y++) {
                        for (int z = -radius; z <= radius; z++) {
                            if (x*x + y*y + z*z <= radius*radius) {
                                Block block = world.getBlockAt(center.getBlockX() + x, center.getBlockY() + y, center.getBlockZ() + z);
                                double rand = random.nextDouble();
                                double cumChance = 0;
                                Material mat = Material.STONE;
                                for (int i = 0; i < ores.length; i++) {
                                    cumChance += chances[i];
                                    if (rand < cumChance) {
                                        mat = ores[i];
                                        break;
                                    }
                                }
                                block.setType(mat, false);
                                blocksThisTick++;
                            }
                        }
                    }
                    x++;
                }

                if (x > radius) {
                    player.sendMessage(ChatColor.GREEN + "✓ Ore sphere generated!");
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    private void generateForest(Player player, Location center, int radius) {
        player.sendMessage(ChatColor.YELLOW + "Generating forest (radius: " + radius + ")...");

        int treeCount = Math.min(radius * 2, 50);
        for (int i = 0; i < treeCount; i++) {
            int x = center.getBlockX() + random.nextInt(radius * 2) - radius;
            int z = center.getBlockZ() + random.nextInt(radius * 2) - radius;
            int y = center.getWorld().getHighestBlockYAt(x, z);
            Location treeLoc = new Location(center.getWorld(), x, y, z);

            // Simple tree
            generateSimpleTree(treeLoc);
        }

        player.sendMessage(ChatColor.GREEN + "✓ Forest generated with " + treeCount + " trees!");
    }

    private void generateSimpleTree(Location loc) {
        World world = loc.getWorld();
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();

        // Trunk
        for (int i = 0; i < 4; i++) {
            world.getBlockAt(x, y + i, z).setType(Material.OAK_LOG);
        }

        // Leaves
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = 2; dy <= 4; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) + Math.abs(dy - 3) + Math.abs(dz) <= 3) {
                        Block leaf = world.getBlockAt(x + dx, y + dy, z + dz);
                        if (leaf.getType() == Material.AIR) {
                            leaf.setType(Material.OAK_LEAVES);
                        }
                    }
                }
            }
        }
    }

    private void generateMaze(Player player, Location center, int size) {
        player.sendMessage(ChatColor.YELLOW + "Generating maze (size: " + size + ")...");

        int mazeSize = size * 2 + 1;
        boolean[][] maze = new boolean[mazeSize][mazeSize];

        // Initialize all walls
        for (int x = 0; x < mazeSize; x++) {
            for (int z = 0; z < mazeSize; z++) {
                maze[x][z] = true;
            }
        }

        // Carve paths using recursive backtracker
        carvePath(maze, 1, 1, mazeSize);

        // Build in world
        World world = center.getWorld();
        int startX = center.getBlockX() - size;
        int startZ = center.getBlockZ() - size;
        int y = center.getBlockY();

        new BukkitRunnable() {
            int x = 0;

            @Override
            public void run() {
                int blocksThisTick = 0;

                while (x < mazeSize && blocksThisTick < 500) {
                    for (int z = 0; z < mazeSize; z++) {
                        Block block = world.getBlockAt(startX + x, y, startZ + z);
                        if (maze[x][z]) {
                            block.setType(Material.STONE_BRICKS);
                        } else {
                            block.setType(Material.AIR);
                        }
                        blocksThisTick++;
                    }
                    x++;
                }

                if (x >= mazeSize) {
                    player.sendMessage(ChatColor.GREEN + "✓ Maze generated!");
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    private void carvePath(boolean[][] maze, int x, int z, int size) {
        maze[x][z] = false;

        int[][] directions = {{0, 2}, {2, 0}, {0, -2}, {-2, 0}};
        Collections.shuffle(Arrays.asList(directions));

        for (int[] dir : directions) {
            int nx = x + dir[0];
            int nz = z + dir[1];

            if (nx > 0 && nx < size - 1 && nz > 0 && nz < size - 1 && maze[nx][nz]) {
                maze[x + dir[0] / 2][z + dir[1] / 2] = false;
                carvePath(maze, nx, nz, size);
            }
        }
    }

    private void generatePlatform(Player player, Location center, int radius) {
        player.sendMessage(ChatColor.YELLOW + "Generating platform (radius: " + radius + ")...");

        World world = center.getWorld();
        int y = center.getBlockY();

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                world.getBlockAt(center.getBlockX() + x, y, center.getBlockZ() + z).setType(Material.STONE);
            }
        }

        player.sendMessage(ChatColor.GREEN + "✓ Platform generated!");
    }

    private void generateHollowSphere(Player player, Location center, int radius) {
        player.sendMessage(ChatColor.YELLOW + "Generating hollow sphere (radius: " + radius + ")...");

        new BukkitRunnable() {
            int x = -radius;

            @Override
            public void run() {
                int blocksThisTick = 0;
                World world = center.getWorld();

                while (x <= radius && blocksThisTick < 1000) {
                    for (int y = -radius; y <= radius; y++) {
                        for (int z = -radius; z <= radius; z++) {
                            int distSq = x*x + y*y + z*z;
                            if (distSq <= radius*radius && distSq >= (radius-1)*(radius-1)) {
                                Block block = world.getBlockAt(center.getBlockX() + x, center.getBlockY() + y, center.getBlockZ() + z);
                                block.setType(Material.GLASS, false);
                                blocksThisTick++;
                            }
                        }
                    }
                    x++;
                }

                if (x > radius) {
                    player.sendMessage(ChatColor.GREEN + "✓ Hollow sphere generated!");
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    private void generatePillar(Player player, Location center, int radius, int height) {
        player.sendMessage(ChatColor.YELLOW + "Generating pillar (radius: " + radius + ", height: " + height + ")...");

        World world = center.getWorld();

        for (int y = 0; y < height; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x*x + z*z <= radius*radius) {
                        world.getBlockAt(center.getBlockX() + x, center.getBlockY() + y, center.getBlockZ() + z).setType(Material.STONE);
                    }
                }
            }
        }

        player.sendMessage(ChatColor.GREEN + "✓ Pillar generated!");
    }

    private void generateClearSphere(Player player, Location center, int radius) {
        player.sendMessage(ChatColor.YELLOW + "Clearing sphere (radius: " + radius + ")...");

        new BukkitRunnable() {
            int x = -radius;

            @Override
            public void run() {
                int blocksThisTick = 0;
                World world = center.getWorld();

                while (x <= radius && blocksThisTick < 2000) {
                    for (int y = -radius; y <= radius; y++) {
                        for (int z = -radius; z <= radius; z++) {
                            if (x*x + y*y + z*z <= radius*radius) {
                                Block block = world.getBlockAt(center.getBlockX() + x, center.getBlockY() + y, center.getBlockZ() + z);
                                block.setType(Material.AIR, false);
                                blocksThisTick++;
                            }
                        }
                    }
                    x++;
                }

                if (x > radius) {
                    player.sendMessage(ChatColor.GREEN + "✓ Sphere cleared!");
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0, 1);
    }

    private void generateWall(Player player, Location center, int length, int height) {
        player.sendMessage(ChatColor.YELLOW + "Generating wall (length: " + length + ", height: " + height + ")...");

        World world = center.getWorld();

        for (int x = 0; x < length; x++) {
            for (int y = 0; y < height; y++) {
                world.getBlockAt(center.getBlockX() + x, center.getBlockY() + y, center.getBlockZ()).setType(Material.STONE_BRICKS);
            }
        }

        player.sendMessage(ChatColor.GREEN + "✓ Wall generated!");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("sphere", "oresphere", "forest", "maze", "platform", 
                "hollowsphere", "pillar", "clear", "wall");
        }
        if (args.length == 2) {
            return Arrays.asList("5", "10", "15", "20", "25");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("pillar")) {
            return Arrays.asList("10", "20", "30", "50");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("wall")) {
            return Arrays.asList("3", "5", "10");
        }
        return Arrays.asList();
    }
}
