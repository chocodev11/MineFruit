package com.minefruit.fabric.client;

import com.minefruit.client.MineFruitClient;
import net.fabricmc.api.ClientModInitializer;

public final class MineFruitFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MineFruitClient.init();
    }
}
