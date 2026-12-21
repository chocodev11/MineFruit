package com.minefruit.mixin;

import com.minefruit.client.MineFruitHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    /** In small windows chat lines wrap before they reach the skill panel. */
    @Inject(method = "getWidth()I", at = @At("RETURN"), cancellable = true)
    private void minefruit$besidePanel(CallbackInfoReturnable<Integer> cir) {
        int room = minecraft.getWindow().getGuiScaledWidth() - MineFruitHud.PANEL - 16;
        if (cir.getReturnValueI() > room) {
            cir.setReturnValue(room);
        }
    }
}
