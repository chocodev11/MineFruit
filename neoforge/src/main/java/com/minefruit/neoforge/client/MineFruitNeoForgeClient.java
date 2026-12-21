package com.minefruit.neoforge.client;

import com.minefruit.client.MineFruitClient;
import com.minefruit.client.fx.FxRenderer;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class MineFruitNeoForgeClient {
    private MineFruitNeoForgeClient() {
    }

    public static void init() {
        MineFruitClient.init();
        NeoForge.EVENT_BUS.addListener(MineFruitNeoForgeClient::renderLevel);
    }

    private static void renderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            FxRenderer.render(event.getCamera(), event.getFrustum(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
    }
}
