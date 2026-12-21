package com.minefruit.form;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.DefinitionRegistry;
import com.minefruit.data.FruitDef;
import com.minefruit.data.PlayerData;
import com.minefruit.net.FormPayload;
import com.minefruit.net.ModNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class FormManager {
    private static final ResourceLocation FORM_SCALE_ID = ResourceLocation.fromNamespaceAndPath("minefruit", "form_scale");
    private static final ResourceLocation FORM_REACH_ID = ResourceLocation.fromNamespaceAndPath("minefruit", "form_reach");
    private static final ResourceLocation FORM_STEP_ID = ResourceLocation.fromNamespaceAndPath("minefruit", "form_step");

    private record ActiveForm(ServerLevel level, String formId, double scaleAdd, double reachBonus, long untilTick) {
    }

    private static final Map<UUID, ActiveForm> ACTIVE = new HashMap<>();

    private FormManager() {
    }

    public static boolean isTransformed(UUID uuid) {
        return ACTIVE.containsKey(uuid);
    }

    public static String getFormId(UUID uuid) {
        ActiveForm f = ACTIVE.get(uuid);
        return f == null ? "" : f.formId();
    }

    /** Size of the player's current form, 1 for a human. */
    public static double getScale(UUID uuid) {
        ActiveForm f = ACTIVE.get(uuid);
        return f == null ? 1.0 : 1.0 + f.scaleAdd();
    }

    public static boolean toggle(ServerPlayer player, String formId, double scaleTarget, double reachBonus, int durationTicks) {
        UUID uuid = player.getUUID();
        ActiveForm existing = ACTIVE.get(uuid);
        if (existing != null && existing.formId().equals(formId)) {
            clear(player);
            return false;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        long until = server.overworld().getGameTime() + Math.max(100, durationTicks);
        double scaleAdd = Math.max(0.0, scaleTarget - 1.0);
        applyAttributes(player, scaleAdd, reachBonus);
        ACTIVE.put(uuid, new ActiveForm(player.serverLevel(), formId, scaleAdd, reachBonus, until));

        PlayerData data = BloxSavedData.get(server).getOrCreate(uuid);
        data.formId = formId;
        data.formUntil = until;
        data.markDirty();
        BloxSavedData.get(server).markChanged();

        ModNetworking.broadcastForm(player, formId);
        return true;
    }

    public static void clear(ServerPlayer player) {
        UUID uuid = player.getUUID();
        ACTIVE.remove(uuid);
        removeAttributes(player);

        MinecraftServer server = player.getServer();
        if (server != null) {
            PlayerData data = BloxSavedData.get(server).getOrCreate(uuid);
            if (!data.formId.isEmpty()) {
                data.formId = "";
                data.formUntil = 0L;
                data.markDirty();
                BloxSavedData.get(server).markChanged();
            }
        }
        ModNetworking.broadcastForm(player, "");
    }

    public static void syncAllTo(ServerPlayer viewer) {
        for (Map.Entry<UUID, ActiveForm> entry : ACTIVE.entrySet()) {
            ModNetworking.sendFormTo(viewer, entry.getKey(), entry.getValue().formId());
        }
    }

    public static void restoreOnJoin(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        PlayerData data = BloxSavedData.get(server).getOrCreate(player.getUUID());
        long now = server.overworld().getGameTime();
        if (!data.formId.isEmpty() && data.formUntil > now) {
            FruitDef def = DefinitionRegistry.getFruitForForm(data.formId);
            double scaleAdd = def != null && def.form() != null ? Math.max(0.0, def.form().scale() - 1.0) : 0.85;
            double reach = def != null && def.form() != null ? def.form().reachBonus() : 2.8;
            applyAttributes(player, scaleAdd, reach);
            ACTIVE.put(player.getUUID(), new ActiveForm(player.serverLevel(), data.formId, scaleAdd, reach, data.formUntil));
            ModNetworking.broadcastForm(player, data.formId);
        } else if (!data.formId.isEmpty()) {
            data.formId = "";
            data.formUntil = 0L;
            removeAttributes(player);
        }
    }

    public static void tickServer(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        Iterator<Map.Entry<UUID, ActiveForm>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveForm> entry = it.next();
            UUID uuid = entry.getKey();
            ActiveForm form = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null || !player.isAlive() || player.isSpectator() || now >= form.untilTick()) {
                it.remove();
                if (player != null) {
                    removeAttributes(player);
                    PlayerData data = BloxSavedData.get(server).getOrCreate(uuid);
                    data.formId = "";
                    data.formUntil = 0L;
                    data.markDirty();
                    BloxSavedData.get(server).markChanged();
                    ModNetworking.broadcastForm(player, "");
                }
                continue;
            }
            if (now % 20 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 35, 1, false, false, false));
            }
        }
    }

    public static void clearOnQuit(ServerPlayer player) {
        ACTIVE.remove(player.getUUID());
        removeAttributes(player);
    }

    private static void applyAttributes(ServerPlayer player, double scaleAdd, double reachBonus) {
        AttributeInstance scale = player.getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.removeModifier(FORM_SCALE_ID);
            scale.addTransientModifier(new AttributeModifier(FORM_SCALE_ID, scaleAdd, AttributeModifier.Operation.ADD_VALUE));
        }
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach != null) {
            reach.removeModifier(FORM_REACH_ID);
            reach.addTransientModifier(new AttributeModifier(FORM_REACH_ID, reachBonus, AttributeModifier.Operation.ADD_VALUE));
        }
        AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            step.removeModifier(FORM_STEP_ID);
            step.addTransientModifier(new AttributeModifier(FORM_STEP_ID, scaleAdd * 0.6, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static void removeAttributes(ServerPlayer player) {
        AttributeInstance scale = player.getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.removeModifier(FORM_SCALE_ID);
        }
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach != null) {
            reach.removeModifier(FORM_REACH_ID);
        }
        AttributeInstance step = player.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null) {
            step.removeModifier(FORM_STEP_ID);
        }
    }
}
