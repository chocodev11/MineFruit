package com.minefruit.fabric.client;

import com.minefruit.client.MineFruitClient;
import com.minefruit.client.fx.FxRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public final class MineFruitFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MineFruitClient.init();
        WorldRenderEvents.LAST.register(ctx ->
                FxRenderer.render(ctx.camera(), ctx.frustum(), ctx.tickCounter().getGameTimeDeltaPartialTick(false)));
    }
}
