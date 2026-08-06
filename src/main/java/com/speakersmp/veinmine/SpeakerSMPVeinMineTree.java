package com.speakersmp.veinmine;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

public final class SpeakerSMPVeinMineTree extends JavaPlugin implements Listener {

    // Anti-recursion set to prevent infinite loop triggers during programmatic block breaks
    private final Set<Block> activeBreaks = new HashSet<>();

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Block startBlock = event.getBlock();

        // Prevent recursive re-triggering
        if (activeBreaks.contains(startBlock)) {
            return;
        }

        // Must sneak to activate
        if (!player.isSneaking()) {
            return;
        }

        ItemStack tool = player.getInventory().getItemInMainHand();
        Material blockType = startBlock.getType();

        boolean isTree = isLog(blockType) && isAxe(tool.getType());
        boolean isOre = isOre(blockType) && isPickaxe(tool.getType());

        if (!isTree && !isOre) {
            return;
        }

        // Find all connected blocks using Breadth-First Search (BFS)
        Set<Block> veinBlocks = findConnectedVein(startBlock, isTree);

        // Break all connected blocks
        for (Block b : veinBlocks) {
            if (b.equals(startBlock)) continue;

            activeBreaks.add(b);
            try {
                // Naturally breaks blocks so Fortune, Silk Touch, and durability apply correctly
                b.breakNaturally(tool);
            } finally {
                activeBreaks.remove(b);
            }
        }
    }

    private Set<Block> findConnectedVein(Block startBlock, boolean isTree) {
        Set<Block> visited = new HashSet<>();
        Queue<Block> queue = new ArrayDeque<>();

        queue.add(startBlock);
        visited.add(startBlock);

        int maxBlocks = 2000; // Cap to allow destroying large trees or massive veins

        while (!queue.isEmpty() && visited.size() < maxBlocks) {
            Block current = queue.poll();

            // 3D 26-neighbor offset loop (-1 to 1 on X, Y, Z)
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue; // Skip current center block

                        Block neighbor = current.getRelative(dx, dy, dz);

                        if (visited.contains(neighbor)) continue;

                        if (isTree) {
                            if (isLog(neighbor.getType()) || isLeaf(neighbor.getType())) {
                                visited.add(neighbor);
                                queue.add(neighbor);
                            }
                        } else {
                            // Match any identical ore type (including player-placed ores)
                            if (neighbor.getType() == startBlock.getType()) {
                                visited.add(neighbor);
                                queue.add(neighbor);
                            }
                        }
                    }
                }
            }
        }

        return visited;
    }

    // --- Helper Methods ---

    private boolean isOre(Material material) {
        String name = material.name();
        return name.endsWith("_ORE") || name.equals("ANCIENT_DEBRIS");
    }

    private boolean isLog(Material material) {
        String name = material.name();
        return name.endsWith("_LOG") || name.endsWith("_WOOD") || name.endsWith("_STEM") || name.endsWith("_HYPHAE");
    }

    private boolean isLeaf(Material material) {
        String name = material.name();
        return name.endsWith("_LEAVES") || name.equals("NETHER_WART_BLOCK") || name.equals("WARPED_WART_BLOCK") || name.equals("SHROOMLIGHT");
    }

    private boolean isAxe(Material material) {
        return material.name().endsWith("_AXE");
    }

    private boolean isPickaxe(Material material) {
        return material.name().endsWith("_PICKAXE");
    }
}