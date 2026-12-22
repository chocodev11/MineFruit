package com.minefruit.skill;

import com.minefruit.MineFruit;
import com.minefruit.data.BloxSavedData;
import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.FruitDef;
import com.minefruit.data.MineFruitConfig;
import com.minefruit.data.ModComponents;
import com.minefruit.data.PlayerData;
import com.minefruit.data.SkillDef;
import com.minefruit.data.StyleDef;
import com.minefruit.form.FormManager;
import com.minefruit.fx.FxMesh;
import com.minefruit.fx.Vfx;
import com.minefruit.fx.VfxStep;
import com.minefruit.fruit.FruitItem;
import com.minefruit.haki.HakiManager;
import com.minefruit.level.StatMath;
import com.minefruit.mixin.ServerGamePacketListenerImplAccessor;
import com.minefruit.net.ModNetworking;
import com.minefruit.pvp.PvpManager;
import com.minefruit.sword.BloxSwordItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

public final class SkillEngine {
    public static final int GLOBAL_CAST_LOCK_TICKS = 8;
    public static final int MAX_TASKS_PER_PLAYER = 48;
    /** Between players: armor counts, unlike with the magic that hits everything else. */
    private static final ResourceKey<DamageType> PVP_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, MineFruit.id("skill"));
    private static final double NEXT_HIT_SHARE = 0.2;

    private static final ThreadLocal<Boolean> APPLYING_SKILL_DAMAGE = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static DamageSource piercing;

    private static final CooldownTracker COOLDOWNS = new CooldownTracker();
    private static final Map<UUID, Long> GLOBAL_LOCK_UNTIL = new HashMap<>();
    private static final Map<UUID, List<BooleanSupplier>> ACTIVE_TASKS = new HashMap<>();
    private static final Map<UUID, List<BooleanSupplier>> PENDING_TASKS = new HashMap<>();
    private static boolean tickingTasks = false;
    private static final Map<UUID, FlightState> FLIGHTS = new HashMap<>();

    private record FlightState(ServerLevel level, double speed, int ticksLeft, int age, CastContext ctx, int fx) {
        FlightState decrement() {
            return new FlightState(level, speed, ticksLeft - 1, age + 1, ctx, fx);
        }
    }

    private SkillEngine() {
    }

    public static boolean isApplyingSkillDamage() {
        return APPLYING_SKILL_DAMAGE.get();
    }

    /** Share of the running hit that armor does not reduce: skills between players have one, clicks and everything else do not. */
    public static float armorPierce(DamageSource source) {
        return source == piercing ? (float) MineFruitConfig.get().pvpArmorPierce : 0.0f;
    }

    public static SkillSource resolveSource(ServerPlayer player, PlayerData data) {
        UUID uuid = player.getUUID();
        if (FormManager.isTransformed(uuid)) {
            String formId = FormManager.getFormId(uuid);
            FruitDef formFruit = DefinitionRegistry.getFruitForForm(formId);
            if (formFruit != null) {
                boolean altForm = formFruit.form() != null && !formFruit.form().altModel().isEmpty() && formId.equals(formFruit.form().altModel());
                ItemStack held = player.getMainHandItem();
                boolean awakened = held.getItem() instanceof FruitItem fi && fi.getFruitId().id.equals(formFruit.id()) && FruitItem.isAwakened(held);
                int mastery = held.getItem() instanceof FruitItem fi && fi.getFruitId().id.equals(formFruit.id()) ? FruitItem.getMastery(held) : 100;
                List<SkillDef> resolved = new ArrayList<>(5);
                for (int i = 0; i < 5; i++) {
                    SkillDef s = formFruit.slot(i, awakened, altForm);
                    if (s != null) resolved.add(s);
                }
                return new SkillSource(formFruit.id(), true, awakened, mastery, resolved, held);
            }
        }

        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof FruitItem fruitItem) {
            String id = fruitItem.getFruitId().id;
            FruitDef def = DefinitionRegistry.getFruit(id);
            if (def == null) {
                return null;
            }
            boolean awakened = FruitItem.isAwakened(held);
            List<SkillDef> resolved = new ArrayList<>(5);
            for (int i = 0; i < 5; i++) {
                SkillDef slot = def.slot(i, awakened);
                if (slot != null) {
                    resolved.add(slot);
                }
            }
            return new SkillSource(id, true, awakened, FruitItem.getMastery(held), resolved, held);
        }

        if (held.getItem() instanceof BloxSwordItem swordItem) {
            if (FormManager.isTransformed(uuid) && MineFruitConfig.get().disableBetterCombatInForm) {
                return null;
            }
            String id = swordItem.getSword().id;
            List<SkillDef> swordSkills = DefinitionRegistry.getSwordSkills(id);
            if (swordSkills == null) {
                return null;
            }
            Integer m = held.get(ModComponents.MASTERY.get());
            return new SkillSource(id, false, false, m == null ? 0 : m, swordSkills, held);
        }

        if (held.isEmpty()) {
            StyleDef style = DefinitionRegistry.getStyle(data.activeStyle);
            if (style == null) {
                return null;
            }
            return new SkillSource(style.id(), false, false, data.getStyleMastery(style.id()), style.slots(), held);
        }

        return null;
    }

    public static void handleCast(ServerPlayer player, int slot) {
        if (slot < 0 || slot > 4 || !player.isAlive() || player.isSpectator() || PvpManager.isStunned(player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        long now = server.overworld().getGameTime();
        UUID uuid = player.getUUID();

        if (GLOBAL_LOCK_UNTIL.getOrDefault(uuid, 0L) > now) {
            return;
        }

        BloxSavedData saved = BloxSavedData.get(server);
        PlayerData data = saved.getOrCreate(uuid);
        SkillSource source = resolveSource(player, data);
        if (source == null) {
            return;
        }
        SkillDef skill = source.slot(slot);
        if (skill == null) {
            return;
        }
        boolean creative = player.getAbilities().instabuild;     // every skill is ready and unlocked
        if (!creative && source.mastery() < skill.masteryReq()) {
            player.displayClientMessage(Component.translatable("message.minefruit.mastery_req", skill.masteryReq())
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        int remaining = creative ? 0 : COOLDOWNS.remaining(uuid, source.id(), slot, now);
        if (remaining > 0) {
            ModNetworking.sendCooldown(player, source.id(), slot, remaining, COOLDOWNS.total(uuid, source.id(), slot));
            return;
        }
        SkillPrimitive primitive = SkillPrimitives.REGISTRY.get(skill.primitive());
        if (primitive == null) {
            return;
        }

        CastContext ctx = context(player, source, slot, skill);

        GLOBAL_LOCK_UNTIL.put(uuid, now + GLOBAL_CAST_LOCK_TICKS);
        if (!creative) {
            COOLDOWNS.start(uuid, source.id(), slot, now, skill.cooldownTicks());
            ModNetworking.sendCooldown(player, source.id(), slot, skill.cooldownTicks(), skill.cooldownTicks());
        }

        if (FormManager.isTransformed(uuid)) {
            ModNetworking.broadcastPlayAnim(player, "cast_" + slot, 0);
        } else if (!skill.pose().isEmpty()) {
            player.swing(InteractionHand.MAIN_HAND, true);
            ModNetworking.broadcastPlayAnim(player, skill.pose(), 0);
        }

        Vfx.once(ctx, VfxStep.When.CAST, player.position().add(0, player.getBbHeight() * 0.5, 0), player.getLookAngle());
        primitive.cast(ctx);
    }

    /** The skill with the player's stats, aura and body size worked in. */
    static CastContext context(ServerPlayer player, SkillSource source, int slot, SkillDef skill) {
        UUID uuid = player.getUUID();
        PlayerData data = BloxSavedData.get(player.server).getOrCreate(uuid);
        int statIndex = source.fruit()
                ? PlayerData.STAT_FRUIT
                : (source.stack().getItem() instanceof BloxSwordItem ? PlayerData.STAT_SWORD : PlayerData.STAT_MELEE);
        double statMult = StatMath.damageMult(data.getStat(statIndex))
                * HakiManager.attackMultiplier(player)
                * (FormManager.isTransformed(uuid) ? 1.25 : 1.0);
        // a skill that turns the player into a beast already plays at the size of the beast
        double body = Math.max(FormManager.getScale(uuid), skill.param("scale", 1.0));
        return new CastContext(player, player.serverLevel(), source, slot, body > 1.0 ? skill.grown((float) (1.0 + (body - 1.0) * 0.35)) : skill, statMult);
    }

    /** Returns whether the target was hurt. */
    public static boolean dealSkillDamage(CastContext ctx, LivingEntity target, float baseDamage) {
        if (baseDamage <= 0.0f || !target.isAlive()) {
            return false;
        }
        if (ctx.slot == ClickCombat.SLOT) {
            ClickCombat.openGuard(target);
        }
        MinecraftServer server = ctx.level.getServer();
        boolean pvp = ctx.caster instanceof ServerPlayer && target instanceof ServerPlayer;
        double finalDamage = baseDamage * (pvp ? StatMath.pvpMult(ctx.statMult) : ctx.statMult);
        if (pvp) {
            if (ctx.slot != ClickCombat.SLOT) {
                finalDamage *= MineFruitConfig.get().pvpSkillDamage;
            }
            // the first hit of every skill lands in full, so combos work; a volley adds a little with each of its other hits
            if (!ctx.struck.add(target.getUUID()) && target.invulnerableTime > 10) {
                finalDamage *= NEXT_HIT_SHARE;
            }
            ClickCombat.openGuard(target);
        }
        if (target instanceof ServerPlayer victimPlayer) {
            PlayerData victimData = BloxSavedData.get(server).getOrCreate(victimPlayer.getUUID());
            finalDamage *= (1.0 - StatMath.defenseReduction(victimData.getStat(PlayerData.STAT_DEFENSE)));
        }

        DamageSource src = pvp ? new DamageSource(ctx.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(PVP_DAMAGE), ctx.caster, ctx.caster)
                : ctx.caster instanceof ServerPlayer ? ctx.level.damageSources().indirectMagic(ctx.caster, ctx.caster)
                : ctx.level.damageSources().mobAttack(ctx.caster);
        boolean hurt;
        APPLYING_SKILL_DAMAGE.set(Boolean.TRUE);
        piercing = pvp && ctx.slot != ClickCombat.SLOT ? src : null;
        try {
            hurt = target.hurt(src, (float) Math.max(0.5, finalDamage));
        } finally {
            piercing = null;
            APPLYING_SKILL_DAMAGE.set(Boolean.FALSE);
        }

        if (hurt) {
            float slowSec = (float) ctx.skill.param("slowSeconds", 0.0);
            if (slowSec > 0.0f) {
                int slowAmp = Math.max(0, Math.min(4, ctx.skill.intParam("slowAmplifier", 2)));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) (slowSec * 20), slowAmp, false, false, true));
            }
            float fireSec = (float) ctx.skill.param("fireSeconds", 0.0);
            if (fireSec > 0.0f) {
                target.igniteForSeconds(fireSec);
            }
            applyStatus(ctx, target, "poisonSeconds", MobEffects.POISON);
            applyStatus(ctx, target, "witherSeconds", MobEffects.WITHER);
            applyStatus(ctx, target, "blindSeconds", MobEffects.BLINDNESS);
            applyStatus(ctx, target, "weakSeconds", MobEffects.WEAKNESS);
            applyStatus(ctx, target, "levitateSeconds", MobEffects.LEVITATION);
            applyStatus(ctx, target, "glowSeconds", MobEffects.GLOWING);
            float freezeSec = (float) ctx.skill.param("freezeSeconds", 0.0);
            if (freezeSec > 0.0f) {
                target.setTicksFrozen(target.getTicksRequiredToFreeze() + (int) (freezeSec * 20));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) (freezeSec * 20), 2, false, false, true));
            }
            if (pvp) {
                double stun = ctx.slot == ClickCombat.SLOT ? 0.0 : MineFruitConfig.get().pvpStunSeconds * (freezeSec > 0.0f ? 2.0 : 1.0);
                PvpManager.stun((ServerPlayer) target, ctx.skill.param("stunSeconds", stun));
            }
            double lifesteal = ctx.skill.param("lifesteal", 0.0);
            if (lifesteal > 0.0) {
                ctx.caster.heal((float) (finalDamage * lifesteal));
            }
            if (ctx.caster instanceof ServerPlayer) {
                ctx.level.playSound(null, ctx.caster.blockPosition(),
                        SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.35f, 1.3f);
                train(ctx, finalDamage);
            }
        }
        return hurt;
    }

    /** Mastery for damage dealt. Clicks train slowly, so a single hit often gives nothing. */
    static void train(CastContext ctx, double damage) {
        if (((ServerPlayer) ctx.caster).getAbilities().instabuild) {
            return;                         // trying things out in creative trains nothing
        }
        int masteryGain = ctx.slot == ClickCombat.SLOT
                ? (int) (damage * ctx.skill.param("train", 0.08) + ctx.level.getRandom().nextDouble())
                : Math.max(1, (int) Math.ceil(damage * 0.25));
        if (masteryGain == 0) {
            return;
        }
        if (ctx.source.fruit() && ctx.source.stack().getItem() instanceof FruitItem) {
            FruitItem.addMastery(ctx.source.stack(), masteryGain);
        } else if (ctx.source.stack().getItem() instanceof BloxSwordItem) {
            int cur = ctx.source.stack().getOrDefault(ModComponents.MASTERY.get(), 0);
            ctx.source.stack().set(ModComponents.MASTERY.get(), Math.min(600, cur + masteryGain));
        } else if (!ctx.source.fruit()) {
            BloxSavedData saved = BloxSavedData.get(ctx.level.getServer());
            PlayerData data = saved.getOrCreate(ctx.caster.getUUID());
            data.addStyleMastery(ctx.source.id(), masteryGain);
            saved.markChanged();
        }
    }

    /** Being thrown around by a skill is neither a fall nor flying. */
    public static void carried(LivingEntity caster) {
        caster.resetFallDistance();
        if (caster instanceof ServerPlayer player && player.connection != null) {
            ((ServerGamePacketListenerImplAccessor) player.connection).minefruit$setAboveGroundTickCount(0);
            ((ServerGamePacketListenerImplAccessor) player.connection).minefruit$setClientIsFloating(false);
        }
    }

    private static void applyStatus(CastContext ctx, LivingEntity target, String key, Holder<MobEffect> effect) {
        double seconds = ctx.skill.param(key, 0.0);
        if (seconds > 0.0) {
            target.addEffect(new MobEffectInstance(effect, (int) (seconds * 20), 0, false, false, true));
        }
    }

    public static void scheduleTask(UUID ownerId, BooleanSupplier task) {
        List<BooleanSupplier> existing = ACTIVE_TASKS.get(ownerId);
        List<BooleanSupplier> pending = PENDING_TASKS.get(ownerId);
        int currentCount = (existing == null ? 0 : existing.size()) + (pending == null ? 0 : pending.size());
        if (currentCount >= MAX_TASKS_PER_PLAYER) {
            return;
        }
        Map<UUID, List<BooleanSupplier>> target = tickingTasks ? PENDING_TASKS : ACTIVE_TASKS;
        target.computeIfAbsent(ownerId, ignored -> new ArrayList<>()).add(task);
    }

    public static void startFlight(CastContext ctx, double speed, int durationTicks) {
        int fx = FxMesh.play(ctx.level, ctx.skill, VfxStep.When.PATH, ctx.caster.position(), ctx.caster.getLookAngle(),
                FxMesh.Motion.follow(ctx.caster, durationTicks));
        FLIGHTS.put(ctx.caster.getUUID(), new FlightState(ctx.level, speed, durationTicks, 0, ctx, fx));
    }

    public static boolean stopFlight(UUID playerId) {
        FlightState state = FLIGHTS.remove(playerId);
        if (state == null) {
            return false;
        }
        FxMesh.stop(state.level(), state.fx(), state.ctx().caster.position());
        return true;
    }

    public static boolean shouldCancelLogiaMelee(LivingEntity victim, DamageSource source) {
        if (!(victim.getMainHandItem().getItem() instanceof FruitItem fruitItem)) {
            return false;
        }
        if (!fruitItem.getFruitId().logia) {
            return false;
        }
        if (isApplyingSkillDamage()) {
            return false;
        }
        if (source.getEntity() instanceof ServerPlayer attacker && HakiManager.hasArmament(attacker)) {
            return false;
        }
        return source.getDirectEntity() instanceof LivingEntity && source.getEntity() == source.getDirectEntity();
    }

    public static void tickServer(MinecraftServer server) {
        tickingTasks = true;
        try {
            Iterator<Map.Entry<UUID, List<BooleanSupplier>>> taskIt = ACTIVE_TASKS.entrySet().iterator();
            while (taskIt.hasNext()) {
                List<BooleanSupplier> tasks = taskIt.next().getValue();
                tasks.removeIf(task -> !task.getAsBoolean());
                if (tasks.isEmpty()) {
                    taskIt.remove();
                }
            }
        } finally {
            tickingTasks = false;
        }
        if (!PENDING_TASKS.isEmpty()) {
            for (Map.Entry<UUID, List<BooleanSupplier>> pending : PENDING_TASKS.entrySet()) {
                ACTIVE_TASKS.computeIfAbsent(pending.getKey(), ignored -> new ArrayList<>())
                        .addAll(pending.getValue());
            }
            PENDING_TASKS.clear();
        }

        Iterator<Map.Entry<UUID, FlightState>> flightIt = FLIGHTS.entrySet().iterator();
        while (flightIt.hasNext()) {
            Map.Entry<UUID, FlightState> entry = flightIt.next();
            UUID uuid = entry.getKey();
            FlightState state = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || !player.isAlive() || player.isSpectator()
                    || player.serverLevel() != state.level()
                    || state.ticksLeft() <= 0
                    || !(player.getMainHandItem().getItem() instanceof FruitItem)) {
                flightIt.remove();
                FxMesh.stop(state.level(), state.fx(), state.ctx().caster.position());
                continue;
            }
            Vec3 look = player.getLookAngle().normalize().scale(state.speed());
            player.setDeltaMovement(look);
            player.hurtMarked = true;
            carried(player);
            Vfx.repeat(state.ctx(), VfxStep.When.PATH, player.position().add(0, 0.9, 0), look, state.age());
            entry.setValue(state.decrement());
        }
    }

    public static void sendCooldowns(ServerPlayer player) {
        long now = player.server.overworld().getGameTime();
        COOLDOWNS.of(player.getUUID()).forEach((key, entry) -> {
            int split = key.lastIndexOf('#');
            if (entry.readyTick() > now) {
                ModNetworking.sendCooldown(player, key.substring(0, split), Integer.parseInt(key.substring(split + 1)),
                        (int) (entry.readyTick() - now), entry.totalTicks());
            }
        });
    }

    public static void clearPlayer(ServerPlayer player) {
        UUID playerId = player.getUUID();
        long now = player.server.overworld().getGameTime();
        COOLDOWNS.dropFinished(now);
        GLOBAL_LOCK_UNTIL.remove(playerId);
        ACTIVE_TASKS.remove(playerId);
        PENDING_TASKS.remove(playerId);
        FLIGHTS.remove(playerId);
        ClickCombat.clearPlayer(playerId);
        FormManager.clearOnQuit(player);
        HakiManager.dropFinished(now);
    }

    /** Another world counts its ticks from another start. */
    public static void reset() {
        COOLDOWNS.clear();
        HakiManager.reset();
        PvpManager.reset();
    }
}
