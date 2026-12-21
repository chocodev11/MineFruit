package com.minefruit.fabric.mixin;

import com.minefruit.client.ModKeybinds;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Without NeoForge a key belongs to one mapping only. MineFruit reads its keys by itself, so on a shared key (Q drops items and
 * dashes) the other mapping gets the slot and keeps working whenever MineFruit has no use for the key.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Shadow
    @Final
    private static Map<String, KeyMapping> ALL;
    @Shadow
    @Final
    private static Map<InputConstants.Key, KeyMapping> MAP;
    @Shadow
    private InputConstants.Key key;

    @Inject(method = "resetMapping", at = @At("TAIL"))
    private static void minefruit$shareKeys(CallbackInfo ci) {
        for (KeyMapping mapping : ALL.values()) {
            if (!mapping.getCategory().equals(ModKeybinds.CATEGORY)) {
                MAP.put(((KeyMappingMixin) (Object) mapping).key, mapping);
            }
        }
    }
}
