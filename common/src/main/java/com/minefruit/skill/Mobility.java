package com.minefruit.skill;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.PlayerData;
import com.minefruit.data.SkillDef;
import com.minefruit.fx.FxMesh;
import com.minefruit.fx.VfxStep;
import com.minefruit.level.StatMath;
import com.minefruit.net.ModNetworking;
import com.minefruit.pvp.PvpManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Dash and sky jump. The client moves itself; the hunger bar is the energy that pays for it. */
public final class Mobility {
    public static final int DASH_COOLDOWN_TICKS = 20;
    public static final int DASH_POSE_TICKS = 8;
    public static final int JUMP_POSE_TICKS = 9;
    // vanilla exhaustion, 4 of it is one point (half a drumstick): a sprint jump costs 0.2, six sprinted blocks 0.6
    private static final float DASH_COST = 1.0f;
    private static final float JUMP_COST = 1.2f;
    private static final float NEXT_JUMP_COST = 0.4f;
    private static final int HUNGRY = 6;                // the same line below which vanilla stops sprinting

    private Mobility() {
    }

    /** Every manual adds a jump in the air, the first one gives two. */
    public static int airJumps(int tier) {
        return tier > 0 ? tier + 1 : 0;
    }

    public static boolean hasEnergy(Player player) {
        return player.getAbilities().instabuild || player.getFoodData().getFoodLevel() > HUNGRY;
    }

    static float cost(int jump) {
        return jump == 0 ? DASH_COST : JUMP_COST + NEXT_JUMP_COST * (jump - 1);
    }

    public static void handle(ServerPlayer player, int jump, float course) {
        MinecraftServer server = player.getServer();
        if (server == null || !player.isAlive() || player.isSpectator() || PvpManager.isStunned(player) || !hasEnergy(player)) {
            return;
        }
        PlayerData data = BloxSavedData.get(server).getOrCreate(player.getUUID());
        if (jump < 0 || jump > airJumps(data.skyTier)) {
            return;
        }
        player.causeFoodExhaustion((float) (cost(jump) * StatMath.energyUse(data.getStat(PlayerData.STAT_MELEE))));
        if (jump > 0) {
            SkillEngine.carried(player);
        }
        String move = jump > 0 ? "skyjump" : "dash";
        ModNetworking.broadcastPlayAnim(player, jump > 0 ? "hop" : "dash", jump > 0 ? JUMP_POSE_TICKS : DASH_POSE_TICKS);
        SkillDef look = DefinitionRegistry.getMove(move);
        if (look != null) {
            FxMesh.play(player.serverLevel(), look, VfxStep.When.CAST, player.position().add(0, player.getBbHeight() * 0.5, 0),
                    Vec3.directionFromRotation(0, course), FxMesh.Motion.cast(player));
        }
        player.serverLevel().playSound(null, player.blockPosition(), jump > 0 ? SoundEvents.WIND_CHARGE_BURST.value() : SoundEvents.PHANTOM_FLAP,
                SoundSource.PLAYERS, jump > 0 ? 0.3f : 0.6f, 1.6f + jump * 0.08f);
    }
}
