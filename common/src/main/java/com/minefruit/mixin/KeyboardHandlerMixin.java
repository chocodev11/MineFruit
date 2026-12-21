package com.minefruit.mixin;

import com.minefruit.client.ModKeybinds;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applied late, which puts the hook in front of the ones other mods add at the same place. */
@Mixin(value = KeyboardHandler.class, priority = 2000)
public abstract class KeyboardHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void minefruit$takeKey(long window, int keyCode, int scanCode, int action, int modifiers, CallbackInfo ci) {
        if (window == minecraft.getWindow().getWindow() && ModKeybinds.take(minecraft, key -> key.matches(keyCode, scanCode), action)) {
            ci.cancel();
        }
    }
}
