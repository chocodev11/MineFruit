package com.minefruit.fruit;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** What a fruit gives while it is held in either hand. */
public enum FruitTrait {
    ICE_WALK,
    MAGMA_WALK,
    WALL_CLIMB,
    SOFT_LANDING,
    REGROW,
    FIREPROOF(MobEffects.FIRE_RESISTANCE, 0),
    SWIFT(MobEffects.MOVEMENT_SPEED, 1),
    HIGH_JUMP(MobEffects.JUMP, 1),
    NIGHT_EYES(MobEffects.NIGHT_VISION, 0),
    POISON_PROOF;

    private static final int EFFECT_INTERVAL = 10;
    private static final int REGROW_INTERVAL = 80;
    private static final Map<FruitId, List<FruitTrait>> BY_FRUIT = Map.ofEntries(
            Map.entry(FruitId.ICE, List.of(ICE_WALK)),
            Map.entry(FruitId.BLIZZARD, List.of(ICE_WALK)),
            Map.entry(FruitId.YETI, List.of(ICE_WALK)),
            Map.entry(FruitId.MAGMA, List.of(MAGMA_WALK, FIREPROOF)),
            Map.entry(FruitId.FLAME, List.of(FIREPROOF)),
            Map.entry(FruitId.DRAGON, List.of(FIREPROOF)),
            Map.entry(FruitId.PHOENIX, List.of(FIREPROOF, REGROW)),
            Map.entry(FruitId.LIGHT, List.of(SWIFT)),
            Map.entry(FruitId.LIGHTNING, List.of(SWIFT)),
            Map.entry(FruitId.SPRING, List.of(HIGH_JUMP, SOFT_LANDING)),
            Map.entry(FruitId.RUBBER, List.of(SOFT_LANDING)),
            Map.entry(FruitId.GRAVITY, List.of(SOFT_LANDING)),
            Map.entry(FruitId.EAGLE, List.of(SOFT_LANDING)),
            Map.entry(FruitId.SPIDER, List.of(WALL_CLIMB)),
            Map.entry(FruitId.DARK, List.of(NIGHT_EYES)),
            Map.entry(FruitId.SHADOW, List.of(NIGHT_EYES)),
            Map.entry(FruitId.VENOM, List.of(POISON_PROOF))
    );

    private final Holder<MobEffect> effect;
    private final int amplifier;

    FruitTrait() {
        this(null, 0);
    }

    FruitTrait(Holder<MobEffect> effect, int amplifier) {
        this.effect = effect;
        this.amplifier = amplifier;
    }

    private static List<FruitTrait> of(ItemStack stack) {
        return stack.getItem() instanceof FruitItem fruit ? BY_FRUIT.getOrDefault(fruit.getFruitId(), List.of()) : List.of();
    }

    public static boolean has(Player player, FruitTrait trait) {
        return of(player.getMainHandItem()).contains(trait) || of(player.getOffhandItem()).contains(trait);
    }

    /** Tooltip line of a fruit, null when it has no trait. */
    static Component describe(ItemStack stack) {
        MutableComponent names = null;
        for (FruitTrait trait : of(stack)) {
            Component name = Component.translatable("trait.minefruit." + trait.name().toLowerCase(Locale.ROOT));
            names = names == null ? name.copy() : names.append(", ").append(name);
        }
        return names == null ? null : Component.translatable("tooltip.minefruit.trait", names);
    }

    public static void tickServer(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) {
                continue;
            }
            Set<FruitTrait> active = EnumSet.noneOf(FruitTrait.class);
            active.addAll(of(player.getMainHandItem()));
            active.addAll(of(player.getOffhandItem()));
            for (FruitTrait trait : active) {
                trait.tick(player, now);
            }
        }
    }

    private void tick(ServerPlayer player, long now) {
        if (effect != null) {
            if (now % EFFECT_INTERVAL == 0) {
                int duration = effect == MobEffects.NIGHT_VISION ? 230 : 30;    // night vision flickers in its last ten seconds
                player.addEffect(new MobEffectInstance(effect, duration, amplifier, true, false, false));
            }
        } else if (this == REGROW) {
            if (now % REGROW_INTERVAL == 0 && player.getHealth() < player.getMaxHealth()) {
                player.heal(1.0f);
            }
        } else if (this == WALL_CLIMB) {
            if (player.getKnownMovement().y > -0.2) {
                player.resetFallDistance();             // only the client knows that it is sliding down a wall
            }
        } else if (this == POISON_PROOF) {
            player.removeEffect(MobEffects.POISON);
        } else if (this == ICE_WALK || this == MAGMA_WALK) {
            SurfaceWalk.tick(player, this == MAGMA_WALK);
        }
    }
}
