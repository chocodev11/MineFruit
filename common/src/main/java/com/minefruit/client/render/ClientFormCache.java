package com.minefruit.client.render;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientFormCache {
    private static final Map<UUID, String> ACTIVE_FORMS = new HashMap<>();
    private static final Map<UUID, BeastFormAnimatable> ANIMATABLES = new HashMap<>();
    private static final Map<UUID, BeastFormRenderer> RENDERERS = new HashMap<>();

    private ClientFormCache() {
    }

    public static void setForm(UUID uuid, String formId) {
        if (formId == null || formId.isEmpty()) {
            ACTIVE_FORMS.remove(uuid);
            ANIMATABLES.remove(uuid);
            RENDERERS.remove(uuid);
        } else {
            String prev = ACTIVE_FORMS.put(uuid, formId);
            if (!formId.equals(prev)) {
                ANIMATABLES.remove(uuid);
                RENDERERS.remove(uuid);
            }
        }
    }

    public static String getForm(UUID uuid) {
        return ACTIVE_FORMS.getOrDefault(uuid, "");
    }

    public static boolean hasForm(UUID uuid) {
        return ACTIVE_FORMS.containsKey(uuid);
    }

    public static void triggerAnim(AbstractClientPlayer player, String animName) {
        BeastFormAnimatable anim = ANIMATABLES.get(player.getUUID());
        if (anim != null) {
            anim.triggerAnim(player, "action", animName);
        }
    }

    public static BeastFormRenderer getOrCreateRenderer(UUID uuid, EntityRendererProvider.Context ctx) {
        String formId = ACTIVE_FORMS.get(uuid);
        if (formId == null || formId.isEmpty()) {
            return null;
        }
        BeastFormAnimatable anim = ANIMATABLES.computeIfAbsent(uuid, k -> new BeastFormAnimatable(formId));
        anim.setFormId(formId);
        return RENDERERS.computeIfAbsent(uuid, k -> new BeastFormRenderer(ctx, anim));
    }

    public static void clear() {
        ACTIVE_FORMS.clear();
        ANIMATABLES.clear();
        RENDERERS.clear();
    }
}
