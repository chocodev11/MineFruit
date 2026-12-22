package com.minefruit.saoule;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Femme Saoule behind her counter. She never moves, so this is no mob: nothing ticks and nothing is saved here.
 * What she knows is in {@link SaouleMemory}, which all of her share.
 */
public final class FemmeSaouleEntity extends Entity implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation TAIL = RawAnimation.begin().thenLoop("tail");

    /** Counter and barkeeper as one box, seen from where she stands. */
    private static final double FRONT = 1.2;
    private static final double BACK = 0.35;
    private static final double SIDE = 1.05;
    private static final double HEIGHT = 2.1;

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    /** Where her head is turned right now, only used by the renderer. */
    public float headYaw;
    public float headPitch;

    public FemmeSaouleEntity(EntityType<? extends FemmeSaouleEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer guest) {
            SaouleMemory.get(guest.server).greet(guest, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    public void play(String clip) {
        triggerAnim("body", clip);
    }

    @Override
    public void tick() {
    }

    @Override
    protected AABB makeBoundingBox() {
        Direction facing = getDirection();
        int x = facing.getStepX();
        int z = facing.getStepZ();
        return new AABB(position(), position())
                .expandTowards(x * FRONT, HEIGHT, z * FRONT)
                .expandTowards(-x * BACK, 0, -z * BACK)
                .inflate(SIDE * Mth.abs(z), 0, SIDE * Mth.abs(x));
    }

    /** The packet sets the position before the direction, and the box needs both. */
    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        reapplyPosition();
    }

    /** Horns and tail reach out of the box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(0.7);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return true;
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt lightning) {
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 5, state -> state.setAndContinue(IDLE))
                .triggerableAnim("talk", RawAnimation.begin().thenPlay("talk"))
                .triggerableAnim("cheers", RawAnimation.begin().thenPlay("cheers")));
        controllers.add(new AnimationController<>(this, "tail", 0, state -> state.setAndContinue(TAIL)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animCache;
    }
}
