package com.minefruit.client;

import com.minefruit.MineFruit;
import com.minefruit.boss.ModEntities;
import com.minefruit.client.fx.FxAssets;
import com.minefruit.client.fx.FxRenderer;
import com.minefruit.client.fx.VfxShapes;
import com.minefruit.client.render.BloxBossRenderer;
import com.minefruit.client.render.CastPose;
import com.minefruit.client.render.ClientFormCache;
import com.minefruit.client.render.FemmeSaouleRenderer;
import com.minefruit.client.render.HakiLooks;
import com.minefruit.client.render.HakiShaders;
import com.minefruit.client.render.Senses;
import com.minefruit.client.render.SwingPose;
import com.minefruit.net.BountyTopPayload;
import com.minefruit.net.DodgePayload;
import com.minefruit.net.FormPayload;
import com.minefruit.net.FxPayload;
import com.minefruit.net.FxStopPayload;
import com.minefruit.net.HakiLookPayload;
import com.minefruit.net.PlayAnimPayload;
import com.minefruit.net.SaouleLinePayload;
import com.minefruit.net.SyncCooldownPayload;
import com.minefruit.net.SyncPlayerDataPayload;
import com.minefruit.net.VfxPayload;
import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.event.events.client.ClientTooltipEvent;
import dev.architectury.networking.NetworkManager;
import dev.architectury.registry.ReloadListenerRegistry;
import dev.architectury.registry.client.level.entity.EntityRendererRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.entity.player.Player;

public final class MineFruitClient {
    private MineFruitClient() {
    }

    public static void init() {
        EntityRendererRegistry.register(ModEntities.BLOX_BOSS, BloxBossRenderer::new);
        EntityRendererRegistry.register(ModEntities.FEMME_SAOULE, FemmeSaouleRenderer::new);
        ReloadListenerRegistry.register(PackType.CLIENT_RESOURCES, new FxAssets(), MineFruit.id("fx"));
        FxParticle.init();
        HakiShaders.init();
        ModKeybinds.init();
        MineFruitHud.init();

        NetworkManager.registerReceiver(NetworkManager.Side.S2C, SyncPlayerDataPayload.TYPE, SyncPlayerDataPayload.CODEC,
                (payload, context) -> context.queue(() -> ClientState.applyPlayerData(payload)));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, SyncCooldownPayload.TYPE, SyncCooldownPayload.CODEC,
                (payload, context) -> context.queue(() -> ClientState.applyCooldown(payload)));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, BountyTopPayload.TYPE, BountyTopPayload.CODEC,
                (payload, context) -> context.queue(() -> ClientState.bountyTop = payload.entries()));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, FormPayload.TYPE, FormPayload.CODEC,
                (payload, context) -> context.queue(() -> ClientFormCache.setForm(payload.playerId(), payload.formId())));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, HakiLookPayload.TYPE, HakiLookPayload.CODEC,
                (payload, context) -> context.queue(() -> HakiLooks.set(payload)));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, DodgePayload.TYPE, DodgePayload.CODEC,
                (payload, context) -> context.queue(() -> Senses.dodge(payload)));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, PlayAnimPayload.TYPE, PlayAnimPayload.CODEC,
                (payload, context) -> context.queue(() -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.level != null) {
                        Player p = mc.level.getPlayerByUUID(payload.playerId());
                        if (p instanceof AbstractClientPlayer acp) {
                            if (ClientFormCache.hasForm(acp.getUUID())) {
                                ClientFormCache.triggerAnim(acp, payload.animName());
                            } else if (payload.ticks() > 0) {
                                SwingPose.start(acp, payload.animName(), payload.ticks());
                            } else {
                                CastPose.start(acp, payload.animName());
                            }
                        }
                    }
                }));

        NetworkManager.registerReceiver(NetworkManager.Side.S2C, FxPayload.TYPE, FxPayload.CODEC,
                (payload, context) -> context.queue(() -> FxRenderer.spawn(payload)));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, FxStopPayload.TYPE, FxStopPayload.CODEC,
                (payload, context) -> context.queue(() -> FxRenderer.stop(payload)));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, VfxPayload.TYPE, VfxPayload.CODEC,
                (payload, context) -> context.queue(() -> VfxShapes.play(payload)));
        NetworkManager.registerReceiver(NetworkManager.Side.S2C, SaouleLinePayload.TYPE, SaouleLinePayload.CODEC,
                (payload, context) -> context.queue(() -> SaouleScreen.show(payload)));

        ClientTooltipEvent.ITEM.register((stack, lines, context, flag) -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (id.getNamespace().equals(MineFruit.MOD_ID)) {
                lines.add(Component.translatable("tooltip.minefruit.source", Component.translatable("source.minefruit." + id.getPath()))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        });
        ClientTickEvent.CLIENT_POST.register(FxRenderer::tick);
        ClientTickEvent.CLIENT_POST.register(HakiLooks::tick);
        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> {
            ClientState.reset();
            FxRenderer.clear();
            CastPose.clear();
            SwingPose.clear();
        });
        MineFruit.LOGGER.info("MineFruit client initialized");
    }
}
