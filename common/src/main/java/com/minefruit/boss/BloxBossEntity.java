package com.minefruit.boss;

import com.minefruit.bounty.BountyManager;
import com.minefruit.data.BossDef;
import com.minefruit.data.DefinitionRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BloxBossEntity extends Monster implements GeoEntity {
    private static final EntityDataAccessor<String> BOSS_ID =
            SynchedEntityData.defineId(BloxBossEntity.class, EntityDataSerializers.STRING);

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("misc.idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("move.walk");
    private static final RawAnimation RUN_ANIM = RawAnimation.begin().thenLoop("move.run");
    private static final int MAX_MOVES = 10;

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.empty(),
            BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.NOTCHED_10
    );
    private final Map<UUID, Double> damageByPlayer = new HashMap<>();
    private double totalDamageTaken = 0.0;
    private boolean initialized = false;
    private int ruinPhase = 0;
    private ArenaRuin ruin;

    public BloxBossEntity(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
        this.xpReward = 150;
        this.lookControl = new LookControl(this) {
            @Override
            protected boolean resetXRotOnTick() {
                return !isAggressive();         // skills that run on for a few ticks keep aiming
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 200.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.29)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.SAFE_FALL_DISTANCE, 24.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BOSS_ID, "gorilla_king");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return super.canUse() && !chasingInWater();
            }
        });
        this.goalSelector.addGoal(1, new BossFightGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public String getBossId() {
        return this.entityData.get(BOSS_ID);
    }

    public void applyBossDef(String bossId, int nearbyPlayers) {
        this.entityData.set(BOSS_ID, bossId);
        BossDef def = DefinitionRegistry.getBoss(bossId);
        if (def == null) {
            return;
        }
        int extraPlayers = Math.max(0, nearbyPlayers - 1);
        double scaledHp = def.health() * (1.0 + 0.5 * extraPlayers);
        setAttr(Attributes.MAX_HEALTH, scaledHp);
        setAttr(Attributes.ARMOR, def.armor());
        setAttr(Attributes.ATTACK_DAMAGE, def.damage());
        setAttr(Attributes.MOVEMENT_SPEED, def.speed());
        setAttr(Attributes.SCALE, def.scale());
        this.setHealth((float) scaledHp);
        this.xpReward = def.xp();
        this.bossEvent.setName(Component.translatable("boss.minefruit." + bossId));
        this.setCustomName(Component.translatable("boss.minefruit." + bossId));
        this.setCustomNameVisible(true);
        this.initialized = true;
    }

    private void setAttr(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, double val) {
        AttributeInstance inst = this.getAttribute(attr);
        if (inst != null) {
            inst.setBaseValue(val);
        }
    }

    public BossDef getBossDef() {
        return DefinitionRegistry.getBoss(getBossId());
    }

    public boolean isEnraged() {
        return bossEvent.getColor() == BossEvent.BossBarColor.PURPLE;
    }

    /** Second phase: faster and with shorter breaks. */
    void enrage() {
        bossEvent.setColor(BossEvent.BossBarColor.PURPLE);
        setAttr(Attributes.MOVEMENT_SPEED, getBossDef().speed() * 1.15);
    }

    int ruinPhase() {
        return ruinPhase;
    }

    /** The hall around the boss begins to fall apart (1) or goes down with everybody in it (2). */
    void breakArena(int phase) {
        if (ruin == null) {
            ruin = ArenaRuin.of(this);
        }
        if (ruin != null) {
            ruinPhase = Math.max(ruinPhase, phase);
            ruin.begin(phase);
        }
    }

    /** Turns the whole body, at most by this many degrees. */
    void lookTowards(Vec3 point, float most) {
        Vec3 way = point.subtract(getEyePosition());
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0f;
        setYRot(Mth.approachDegrees(getYRot(), yaw, most));
        setXRot((float) (-Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() {
        BossDef def = getBossDef();
        if (def != null && !def.lootTable().isEmpty()) {
            ResourceLocation loc = ResourceLocation.tryParse(def.lootTable());
            if (loc != null) {
                return ResourceKey.create(Registries.LOOT_TABLE, loc);
            }
        }
        return super.getDefaultLootTable();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide() && amount > 0.0f && source.getEntity() instanceof ServerPlayer sp) {
            damageByPlayer.merge(sp.getUUID(), (double) amount, Double::sum);
            totalDamageTaken += amount;
        }
        return result;
    }

    @Override
    public void die(DamageSource damageSource) {
        super.die(damageSource);
        if (ruin != null) {
            ruin.stop();
        }
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        BossDef def = getBossDef();
        if (def == null || totalDamageTaken <= 0.0) {
            return;
        }
        LootTable table = serverLevel.getServer().reloadableRegistries().getLootTable(getDefaultLootTable());
        for (Map.Entry<UUID, Double> entry : damageByPlayer.entrySet()) {
            if (entry.getValue() / totalDamageTaken < 0.10) {
                continue;
            }
            ServerPlayer participant = serverLevel.getServer().getPlayerList().getPlayer(entry.getKey());
            if (participant == null) {
                continue;
            }
            BountyManager.addBossBounty(participant, def.bounty());
            LootParams params = new LootParams.Builder(serverLevel)
                    .withParameter(LootContextParams.THIS_ENTITY, this)
                    .withParameter(LootContextParams.ORIGIN, this.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, damageSource)
                    .withParameter(LootContextParams.ATTACKING_ENTITY, participant)
                    .create(LootContextParamSets.ENTITY);
            for (ItemStack drop : table.getRandomItems(params)) {
                if (!participant.getInventory().add(drop)) {
                    participant.drop(drop, false);
                }
            }
        }
    }

    private boolean chasingInWater() {
        return this.isInWater() && this.getTarget() != null && this.getTarget().isInWater();
    }

    @Override
    public void customServerAiStep() {
        super.customServerAiStep();
        if (!initialized) {
            applyBossDef(getBossId(), 1);
        }
        if (ruin == null && ruinPhase > 0 && tickCount % 40 == 0) {
            ruin = ArenaRuin.of(this);
            if (ruin != null) {
                ruin.resume(ruinPhase);
            }
        }
        if (ruin != null) {
            ruin.tick();
        }
        if (chasingInWater()) {
            Vec3 way = this.getTarget().position().subtract(this.position());
            if (way.lengthSqr() > 4.0) {
                this.setDeltaMovement(this.getDeltaMovement().add(way.normalize().scale(0.04)));
            }
        }
        this.bossEvent.setProgress(Math.max(0.0f, Math.min(1.0f, this.getHealth() / Math.max(1.0f, this.getMaxHealth()))));
    }

    @Override
    public void startSeenByPlayer(ServerPlayer serverPlayer) {
        super.startSeenByPlayer(serverPlayer);
        this.bossEvent.addPlayer(serverPlayer);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer serverPlayer) {
        super.stopSeenByPlayer(serverPlayer);
        this.bossEvent.removePlayer(serverPlayer);
    }

    /** Bastions and fortresses are full of lava. */
    @Override
    public boolean fireImmune() {
        return super.fireImmune() || level().dimensionType().ultraWarm();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putString("BossId", getBossId());
        compound.putInt("RuinPhase", ruinPhase);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.ruinPhase = compound.getInt("RuinPhase");
        String id = compound.getString("BossId");
        if (!id.isEmpty()) {
            this.entityData.set(BOSS_ID, id);
            this.bossEvent.setName(Component.translatable("boss.minefruit." + id));
            this.initialized = compound.contains("attributes");     // a summoned boss still needs its stats
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<BloxBossEntity> action = new AnimationController<>(this, "action", 2, state -> PlayState.STOP);
        for (int i = 0; i < MAX_MOVES; i++) {
            action.triggerableAnim("move_" + i, RawAnimation.begin().thenPlay("move_" + i));
        }
        controllers.add(new AnimationController<>(this, "move", 5, state -> {
            if (action.isPlayingTriggeredAnimation()) {
                state.resetCurrentAnimation();      // the loop then blends in from the last pose of the move
            }
            return state.setAndContinue(!state.isMoving() ? IDLE_ANIM : isAggressive() ? RUN_ANIM : WALK_ANIM);
        }));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animCache;
    }
}
