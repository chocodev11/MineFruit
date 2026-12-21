package com.minefruit.spawn;

import com.minefruit.data.MineFruitConfig;
import com.minefruit.fruit.FruitId;
import com.minefruit.fruit.FruitRarity;
import com.minefruit.fruit.ModItems;
import com.minefruit.mixin.ItemEntityAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

public final class NaturalFruitSpawner {
    private static long lastCheckTick = -1L;

    private NaturalFruitSpawner() {
    }

    public static void reset() {
        lastCheckTick = -1L;
    }

    public static void tickServer(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        long now = overworld.getGameTime();
        MineFruitConfig cfg = MineFruitConfig.get();
        long intervalTicks = Math.max(1, cfg.naturalSpawnIntervalMinutes) * 60L * 20L;

        if (lastCheckTick < 0L) {
            lastCheckTick = now;
            return;
        }
        if (now - lastCheckTick < intervalTicks) {
            return;
        }
        lastCheckTick = now;

        SpawnSavedData spawns = SpawnSavedData.get(server);
        if (spawns.pruneAndCount(now, cfg.naturalFruitDespawnTicks) >= cfg.maxActiveNaturalFruits) {
            return;
        }

        List<ServerPlayer> overworldPlayers = server.getPlayerList().getPlayers().stream()
                .filter(p -> p.level().dimension().equals(Level.OVERWORLD))
                .toList();
        if (overworldPlayers.isEmpty()) {
            return;
        }

        RandomSource random = overworld.getRandom();
        ServerPlayer anchor = overworldPlayers.get(random.nextInt(overworldPlayers.size()));
        BlockPos spawnPos = findSpawnPos(overworld, anchor.blockPosition(), random);
        if (spawnPos == null) {
            return;
        }

        FruitId chosen = FruitRarity.pickWeighted(random);
        ItemStack stack = new ItemStack(ModItems.getFruitItem(chosen));
        ItemEntity entity = new ItemEntity(overworld, spawnPos.getX() + 0.5, spawnPos.getY() + 0.25, spawnPos.getZ() + 0.5, stack);
        entity.setGlowingTag(true);
        entity.setCustomName(stack.getHoverName());
        entity.setCustomNameVisible(true);
        entity.setPickUpDelay(40);
        // ItemEntity despawns at age 6000; offset negative age so it lives for naturalFruitDespawnTicks.
        ((ItemEntityAccessor) entity).minefruit$setAge(6000 - Math.max(1200, cfg.naturalFruitDespawnTicks));
        overworld.addFreshEntity(entity);

        spawns.recordSpawn(now);

        Component msg = cfg.announceNaturalSpawnCoords
                ? Component.translatable("message.minefruit.natural_spawn_coords",
                        stack.getHoverName(), spawnPos.getX(), spawnPos.getY(), spawnPos.getZ())
                        .withStyle(ChatFormatting.GOLD)
                : Component.translatable("message.minefruit.natural_spawn", stack.getHoverName())
                        .withStyle(ChatFormatting.GOLD);
        server.getPlayerList().broadcastSystemMessage(msg, false);
    }

    private static BlockPos findSpawnPos(ServerLevel level, BlockPos origin, RandomSource random) {
        BlockPos fallback = null;
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int dist = 64 + random.nextInt(193);
            int x = origin.getX() + (int) Math.round(Math.cos(angle) * dist);
            int z = origin.getZ() + (int) Math.round(Math.sin(angle) * dist);
            // Never force-load chunks.
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int topY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (topY <= level.getMinBuildHeight() + 1) {
                continue;
            }
            BlockPos pos = new BlockPos(x, topY, z);
            BlockState below = level.getBlockState(pos.below());
            if (below.is(BlockTags.LEAVES)) {
                // Scan down through canopy to place the fruit on the ground under leaves.
                for (int y = topY - 1; y > level.getMinBuildHeight() + 1 && y >= topY - 12; y--) {
                    BlockPos candidate = new BlockPos(x, y, z);
                    BlockState ground = level.getBlockState(candidate.below());
                    if (!ground.is(BlockTags.LEAVES) && !ground.isAir() && ground.getFluidState().isEmpty()
                            && level.getBlockState(candidate).isAir()) {
                        return candidate;
                    }
                }
                continue;
            }
            if (!below.isAir() && below.getFluidState().isEmpty() && level.getBlockState(pos).isAir()) {
                if (fallback == null) {
                    fallback = pos;
                }
            }
        }
        return fallback;
    }
}
