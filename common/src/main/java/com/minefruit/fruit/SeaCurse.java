package com.minefruit.fruit;

import com.minefruit.data.MineFruitConfig;
import com.minefruit.form.FormManager;
import com.minefruit.pvp.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

/** The sea takes the strength of everybody with the power of a fruit: they sink and drown at once. Putting the fruit away in the water comes too late. */
public final class SeaCurse {
    private static final int LENGTH = 20;
    private static final int NEARLY_DROWNED = -19;      // vanilla hurts at -20 and starts again from 0
    private static final double WADING = 0.4;           // share of the body that may be under water

    private SeaCurse() {
    }

    public static void tickServer(MinecraftServer server) {
        if (!MineFruitConfig.get().fruitsDrown) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator() || player.isPassenger() || !player.isInWater() || !deep(player)) {
                continue;
            }
            MobEffectInstance curse = player.getEffect(ModEffects.seaCurse());
            if (curse == null && !holdsFruit(player) && !FormManager.isTransformed(player.getUUID())) {
                continue;
            }
            if (curse == null || curse.endsWithin(LENGTH / 2)) {
                player.addEffect(new MobEffectInstance(ModEffects.seaCurse(), LENGTH, 0, true, false, true));     // ambient: its icon does not fade
            }
            if (!MobEffectUtil.hasWaterBreathing(player)) {
                player.setAirSupply(Math.min(player.getAirSupply(), curse == null ? NEARLY_DROWNED : 0));
            }
        }
    }

    private static boolean holdsFruit(ServerPlayer player) {
        return player.getMainHandItem().getItem() instanceof FruitItem || player.getOffhandItem().getItem() instanceof FruitItem;
    }

    /** Still water of at least two blocks that reaches the waist; streams and puddles are harmless. */
    private static boolean deep(ServerPlayer player) {
        Level level = player.level();
        BlockPos feet = player.blockPosition();
        return still(level, feet) && still(level, BlockPos.containing(player.getX(), player.getY() + player.getBbHeight() * WADING, player.getZ()))
                && (still(level, feet.above()) || still(level, feet.below()));
    }

    private static boolean still(Level level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) && fluid.isSource();
    }
}
