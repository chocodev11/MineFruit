package com.minefruit.neoforge;

import com.minefruit.MineFruit;
import com.minefruit.neoforge.client.MineFruitNeoForgeClient;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.neoforged.fml.common.Mod;

@Mod(MineFruit.MOD_ID)
public final class MineFruitNeoForge {
    public MineFruitNeoForge() {
        MineFruit.init();
        EnvExecutor.runInEnv(Env.CLIENT, () -> MineFruitNeoForgeClient::init);
    }
}
