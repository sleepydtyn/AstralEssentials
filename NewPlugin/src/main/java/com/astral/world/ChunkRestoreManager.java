package com.astral.world;

import com.astral.AstralEssentials;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;

import java.util.*;
import java.util.stream.Collectors;

public class ChunkRestoreManager implements CommandExecutor, Listener, TabCompleter {

    private final AstralEssentials plugin;
    // chunkKey -> list of block changes, ordered by time
    private final Map<Long, List<BlockChange>> chunkHistory = new HashMap<>();
    private final Map<UUID, Set<Long>> playerModifiedChunks = new HashMap<>();
    private static final int MAX_HISTORY_PER_CHUNK = 10000; // Prevent memory issues

    public ChunkRestoreManager(AstralEssentials plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("astral.admin")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Players only.");
            return true;
        }

        Player player = (Player) sender;

        if (args.length == 0 || args[0].equalsIgnoreCase("here")) {
            // Restore current chunk
            restoreChunk(player.getLocation().getChunk(), player, 0);
            return true;
        }

        if (args[0].equalsIgnoreCase("time") && args.length > 1) {
            try {
                int minutes = Integer.parseInt(args[1]);
                restoreChunk(player.getLocation().getChunk(), player, minutes);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Invalid number of minutes.");
            }
            return true;
        }

        // Check if first arg is a player name
        Player targetPlayer = Bukkit.getPlayer(args[0]);
        if (targetPlayer != null) {
            restoreChunksByPlayer(player, targetPlayer.getUniqueId());
            return true;
        }

        // Try parsing as chunk coordinates
        if (args.length >= 2) {
            try {
                int x = Integer.parseInt(args[0]);
                int z = Integer.parseInt(args[1]);
                World world = player.getWorld();
                Chunk chunk = world.getChunkAt(x, z);
                restoreChunk(chunk, player, 0);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Usage: /chunkrestore [x] [z] | [player] | [time <minutes>] | [here]");
            }
            return true;
        }

        sender.sendMessage(ChatColor.RED + "Usage: /chunkrestore [x] [z] | [player] | [time <minutes>] | [here]");
        return true;
    }

    private void restoreChunk(Chunk chunk, Player restorer, int minutesAgo) {
        long chunkKey = getChunkKey(chunk);
        List<BlockChange> history = chunkHistory.get(chunkKey);

        if (history == null || history.isEmpty()) {
            restorer.sendMessage(ChatColor.YELLOW + "No history found for this chunk.");
            return;
        }

        int restored = 0;
        long cutoffTime = System.currentTimeMillis() - (minutesAgo * 60 * 1000);

        // Work backwards through history
        ListIterator<BlockChange> iterator = history.listIterator(history.size());
        while (iterator.hasPrevious()) {
            BlockChange change = iterator.previous();

            // If restoring to specific time, skip changes after that time
            if (minutesAgo > 0 && change.timestamp > cutoffTime) {
                continue;
            }

            Block block = chunk.getWorld().getBlockAt(
                change.x,
                change.y,
                change.z
            );

            // Only restore if current state is different
            if (!block.getBlockData().matches(change.fromData)) {
                block.setBlockData(change.fromData);
                restored++;
            }
        }

        restorer.sendMessage(ChatColor.GREEN + "✓ Restored " + restored + " blocks in chunk [" + chunk.getX() + ", " + chunk.getZ() + "]");
        if (minutesAgo > 0) {
            restorer.sendMessage(ChatColor.GRAY + "(Restored to state " + minutesAgo + " minutes ago)");
        }
    }

    private void restoreChunksByPlayer(Player restorer, UUID targetId) {
        Set<Long> modifiedChunks = playerModifiedChunks.get(targetId);

        if (modifiedChunks == null || modifiedChunks.isEmpty()) {
            restorer.sendMessage(ChatColor.YELLOW + "No chunks found modified by that player.");
            return;
        }

        int totalRestored = 0;
        World world = restorer.getWorld();

        for (Long chunkKey : modifiedChunks) {
            int chunkX = (int) (chunkKey >> 32);
            int chunkZ = (int) (long) chunkKey;

            Chunk chunk = world.getChunkAt(chunkX, chunkZ);
            List<BlockChange> history = chunkHistory.get(chunkKey);

            if (history != null) {
                // Find changes by this player
                for (BlockChange change : history) {
                    if (change.playerId.equals(targetId)) {
                        Block block = world.getBlockAt(change.x, change.y, change.z);
                        if (!block.getBlockData().matches(change.fromData)) {
                            block.setBlockData(change.fromData);
                            totalRestored++;
                        }
                    }
                }
            }
        }

        restorer.sendMessage(ChatColor.GREEN + "✓ Restored " + totalRestored + " blocks modified by player");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        BlockState state = event.getBlock().getState();

        recordChange(player.getUniqueId(), block, state.getBlockData(), null);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        Block block = event.getBlock();
        BlockData placedData = event.getBlock().getBlockData();
        BlockData replacedData = event.getBlockReplacedState().getBlockData();

        recordChange(player.getUniqueId(), block, replacedData, placedData);
    }

    private void recordChange(UUID playerId, Block block, BlockData fromData, BlockData toData) {
        Chunk chunk = block.getChunk();
        long chunkKey = getChunkKey(chunk);

        BlockChange change = new BlockChange(
            playerId,
            block.getX(),
            block.getY(),
            block.getZ(),
            fromData,
            toData,
            System.currentTimeMillis()
        );

        // Add to chunk history
        chunkHistory.computeIfAbsent(chunkKey, k -> new ArrayList<>()).add(change);

        // Track which player modified which chunks
        playerModifiedChunks.computeIfAbsent(playerId, k -> new HashSet<>()).add(chunkKey);

        // Trim history if too large
        List<BlockChange> history = chunkHistory.get(chunkKey);
        if (history.size() > MAX_HISTORY_PER_CHUNK) {
            history.subList(0, history.size() - MAX_HISTORY_PER_CHUNK).clear();
        }
    }

    private long getChunkKey(Chunk chunk) {
        return ((long) chunk.getX() << 32) | (chunk.getZ() & 0xFFFFFFFFL);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            options.add("here");
            options.add("time");
            options.addAll(Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()));
            return options;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("time")) {
            return Arrays.asList("5", "10", "30", "60");
        }
        return Arrays.asList();
    }

    // Inner class to store block change data
    private static class BlockChange {
        final UUID playerId;
        final int x, y, z;
        final BlockData fromData;
        final BlockData toData;
        final long timestamp;

        BlockChange(UUID playerId, int x, int y, int z, BlockData fromData, BlockData toData, long timestamp) {
            this.playerId = playerId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.fromData = fromData.clone();
            this.toData = toData != null ? toData.clone() : null;
            this.timestamp = timestamp;
        }
    }
}
