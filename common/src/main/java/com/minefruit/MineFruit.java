package com.minefruit;

import com.minefruit.block.ModBlocks;
import com.minefruit.boss.ModEntities;
import com.minefruit.boss.StructureBossSpawner;
import com.minefruit.bounty.BountyCommands;
import com.minefruit.bounty.BountyManager;
import com.minefruit.data.BloxSavedData;
import com.minefruit.data.CreativeProgress;
import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.MineFruitConfig;
import com.minefruit.data.ModComponents;
import com.minefruit.form.FormManager;
import com.minefruit.fruit.FruitTrait;
import com.minefruit.fruit.ModItems;
import com.minefruit.fruit.SeaCurse;
import com.minefruit.fx.FxParticles;
import com.minefruit.haki.HakiManager;
import com.minefruit.net.ModNetworking;
import com.minefruit.pvp.ModEffects;
import com.minefruit.pvp.PvpManager;
import com.minefruit.pvp.SafeZoneCommands;
import com.minefruit.skill.SkillEngine;
import com.minefruit.spawn.FruitLootInjector;
import com.minefruit.spawn.NaturalFruitSpawner;
import com.minefruit.trade.ModTrades;
import dev.architectury.event.EventResult;
import dev.architectury.event.events.common.EntityEvent;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MineFruit {
    public static final String MOD_ID = "minefruit";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private MineFruit() {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static void init() {
        MineFruitConfig.load();
        ModComponents.init();
        ModBlocks.init();
        ModItems.init();
        ModEffects.init();
        ModEntities.init();
        FxParticles.init();
        DefinitionRegistry.init();
        ModNetworking.initCommon();
        FruitLootInjector.init();
        ModTrades.init();
        BountyCommands.init();
        SafeZoneCommands.init();
        registerEvents();
        LOGGER.info("MineFruit initialized");
    }

    private static void registerEvents() {
        PlayerEvent.PLAYER_JOIN.register(player -> {
            var server = player.getServer();
            if (server != null) {
                var data = BloxSavedData.get(server).getOrCreate(player.getUUID());
                BountyManager.syncScoreboard(player, data.bounty);
                ModNetworking.syncPlayerData(player, data);
                SkillEngine.sendCooldowns(player);
                FormManager.restoreOnJoin(player);
                FormManager.syncAllTo(player);
                HakiManager.syncLooksTo(player);
                HakiManager.syncDodges(player, false);
            }
        });

        PlayerEvent.PLAYER_RESPAWN.register((player, conqueredEnd, removalReason) -> {
            var server = player.getServer();
            if (server != null) {
                FormManager.clear(player);
                ModNetworking.syncPlayerData(player, BloxSavedData.get(server).getOrCreate(player.getUUID()));
                FormManager.syncAllTo(player);
            }
        });

        PlayerEvent.CHANGE_DIMENSION.register((player, oldLevel, newLevel) -> {
            SkillEngine.stopFlight(player.getUUID());
            var server = player.getServer();
            if (server != null) {
                ModNetworking.syncPlayerData(player, BloxSavedData.get(server).getOrCreate(player.getUUID()));
                FormManager.syncAllTo(player);
                String formId = FormManager.getFormId(player.getUUID());
                if (!formId.isEmpty()) {
                    ModNetworking.broadcastForm(player, formId);
                }
            }
        });

        PlayerEvent.PLAYER_QUIT.register(player -> {
            PvpManager.handleQuit(player);
            SkillEngine.clearPlayer(player);
            HakiManager.forgetLook(player.getUUID());
        });

        EntityEvent.LIVING_HURT.register((entity, source, amount) -> {
            if (!entity.level().isClientSide()) {
                // a beast that brushes a ceiling with its head does not choke
                if (source.is(DamageTypes.IN_WALL) && FormManager.isTransformed(entity.getUUID())) {
                    return EventResult.interruptFalse();
                }
                if (source.is(DamageTypeTags.IS_FALL) && entity instanceof Player player && FruitTrait.has(player, FruitTrait.SOFT_LANDING)) {
                    return EventResult.interruptFalse();
                }
                if (entity instanceof ServerPlayer victim && HakiManager.tryObservationDodge(victim, source, amount)) {
                    return EventResult.interruptFalse();
                }
                if (SkillEngine.shouldCancelLogiaMelee(entity, source)) {
                    if (entity.level() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(
                                ParticleTypes.SMOKE,
                                entity.getX(), entity.getY() + 1.0, entity.getZ(),
                                6, 0.35, 0.5, 0.35, 0.02
                        );
                    }
                    return EventResult.interruptFalse();
                }
            }
            return EventResult.pass();
        });

        EntityEvent.LIVING_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer victim) {
                PvpManager.handleDeath(victim, source.getEntity());
            }
            return EventResult.pass();
        });

        TickEvent.SERVER_POST.register(server -> {
            SkillEngine.tickServer(server);
            FormManager.tickServer(server);
            PvpManager.tickServer(server);
            FruitTrait.tickServer(server);
            SeaCurse.tickServer(server);
            NaturalFruitSpawner.tickServer(server);
            StructureBossSpawner.tickServer(server);
            CreativeProgress.tickServer(server);
            ModNetworking.flushDirty(server);
        });

        LifecycleEvent.SERVER_STARTING.register(server -> {
            NaturalFruitSpawner.reset();
            SkillEngine.reset();
        });
        LifecycleEvent.SERVER_STARTED.register(BountyManager::ensureObjective);
    }
}
