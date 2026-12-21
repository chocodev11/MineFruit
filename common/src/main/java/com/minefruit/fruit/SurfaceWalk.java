package com.minefruit.fruit;

import com.minefruit.block.MagmaCrustBlock;
import com.minefruit.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FrostedIceBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Ice freezes water and magma crusts over water and lava below the feet; both turn back on their own. Sneaking lets the player sink. */
final class SurfaceWalk {
    private static final int RADIUS = 2;
    private static final float DIVE = 3.0f;             // falling further than this ends in the liquid, not on a hard floor
    private static final double LEAD_TICKS = 4.0;       // a runner or dasher needs the path before getting there

    private SurfaceWalk() {
    }

    static void tick(ServerPlayer player, boolean magma) {
        if (player.isShiftKeyDown() || player.getAbilities().flying || player.isPassenger() || player.isFallFlying() || player.fallDistance > DIVE) {
            return;
        }
        ServerLevel level = player.serverLevel();
        int layer = surface(level, player.blockPosition(), magma);
        cover(level, player, player.getX(), layer, player.getZ(), magma);
        Vec3 way = player.getKnownMovement();
        if (way.horizontalDistanceSqr() > 0.02) {
            cover(level, player, player.getX() + way.x * LEAD_TICKS, layer, player.getZ() + way.z * LEAD_TICKS, magma);
        }
    }

    /** Height of the liquid's top block from the chest of a swimmer down to two blocks below the feet, else the floor. */
    private static int surface(ServerLevel level, BlockPos feet, boolean magma) {
        for (int y = 1; y >= -2; y--) {
            BlockPos pos = feet.above(y);
            if (liquid(level.getBlockState(pos), magma) && level.getBlockState(pos.above()).isAir()) {
                return pos.getY();
            }
        }
        return feet.getY() - 1;
    }

    private static boolean liquid(BlockState state, boolean magma) {
        return state.getBlock() instanceof LiquidBlock && state.getFluidState().isSource()
                && (state.getFluidState().is(FluidTags.WATER) || magma && state.getFluidState().is(FluidTags.LAVA));
    }

    private static void cover(ServerLevel level, ServerPlayer player, double x, int y, double z, boolean magma) {
        BlockPos center = BlockPos.containing(x, y, z);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, 0, -RADIUS), center.offset(RADIUS, 0, RADIUS))) {
            BlockState state = level.getBlockState(pos);
            if (!magma && state.is(Blocks.FROSTED_ICE)) {
                if (state.getValue(FrostedIceBlock.AGE) > 0) {
                    level.setBlock(pos, state.setValue(FrostedIceBlock.AGE, 0), 2);
                }
                continue;
            }
            if (!liquid(state, magma) || pos.distToCenterSqr(x, y + 0.5, z) > (RADIUS + 0.5) * (RADIUS + 0.5) || !level.getBlockState(pos.above()).isAir()) {
                continue;
            }
            BlockState solid = magma ? ModBlocks.MAGMA_CRUST.get().defaultBlockState().setValue(MagmaCrustBlock.LAVA, state.getFluidState().is(FluidTags.LAVA))
                    : Blocks.FROSTED_ICE.defaultBlockState();
            if (level.isUnobstructed(solid, pos, CollisionContext.empty()) && level.mayInteract(player, pos)) {
                level.setBlockAndUpdate(pos, solid);
                level.scheduleTick(pos.immutable(), solid.getBlock(), Mth.nextInt(level.getRandom(), 60, 120));
            }
        }
    }
}
