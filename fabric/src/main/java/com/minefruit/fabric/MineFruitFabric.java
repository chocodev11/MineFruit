package com.minefruit.fabric;

import com.minefruit.MineFruit;
import net.fabricmc.api.ModInitializer;

public final class MineFruitFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        MineFruit.init();
    }
}
