package com.minefruit.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** One textured mesh layer of a skill ("mesh" in the skill JSON). Numbers live in a fixed table so the packet stays small. */
public record MeshStep(VfxStep.When when, FxKind kind, String tex, int c1, int c2, boolean glow, float[] num) {
    public static final int SIZE = 0, LEN = 1, LIFE = 2, DELAY = 3, Y = 4, FWD = 5, SIDE = 6, TILT = 7, SPIN = 8, N = 9,
            FLARE = 10, WIDTH = 11, RISE = 12, GROW = 13, ALPHA = 14, PITCH = 15,
            RATE = 16, PLIFE = 17, DRAG = 18, STRETCH = 19, FLOW = 20, INK = 21, FOLLOW = 22;
    private static final List<String> KEYS = List.of("size", "len", "life", "delay", "y", "fwd", "side", "tilt", "spin", "n",
            "flare", "width", "rise", "grow", "alpha", "pitch", "rate", "plife", "drag", "stretch", "flow", "ink", "follow");

    public float num(int key, float fallback) {
        return Float.isNaN(num[key]) ? fallback : num[key];
    }

    /** Scales every distance; arc lengths are angles and RISE is only a height for arcs. */
    public MeshStep grown(float f) {
        float[] big = num.clone();
        for (int key : new int[]{SIZE, WIDTH, Y, FWD, SIDE}) {
            big[key] *= f;
        }
        big[kind == FxKind.ARCS ? RISE : LEN] *= kind == FxKind.SLASH ? 1 : f;
        return new MeshStep(when, kind, tex, c1, c2, glow, big);
    }

    public static MeshStep fromJson(JsonObject obj) {
        float[] num = new float[KEYS.size()];
        Arrays.fill(num, Float.NaN);
        for (int i = 0; i < num.length; i++) {
            JsonElement v = obj.get(KEYS.get(i));
            if (v != null) {
                num[i] = v.getAsFloat();
            }
        }
        return new MeshStep(
                VfxStep.When.valueOf(obj.get("when").getAsString().toUpperCase(Locale.ROOT)),
                FxKind.valueOf(obj.get("kind").getAsString().toUpperCase(Locale.ROOT)),
                obj.has("tex") ? obj.get("tex").getAsString() : "",
                Integer.parseInt(obj.get("c1").getAsString(), 16),
                Integer.parseInt(obj.get("c2").getAsString(), 16),
                obj.has("glow") && obj.get("glow").getAsInt() > 0,
                num);
    }

    public static List<MeshStep> parseAll(JsonArray arr) {
        List<MeshStep> steps = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            steps.add(fromJson(el.getAsJsonObject()));
        }
        return steps;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeByte(kind.ordinal());
        buf.writeUtf(tex, 48);
        buf.writeMedium(c1);
        buf.writeMedium(c2);
        buf.writeBoolean(glow);
        int mask = 0;
        for (int i = 0; i < num.length; i++) {
            if (!Float.isNaN(num[i])) {
                mask |= 1 << i;
            }
        }
        buf.writeVarInt(mask);
        for (float f : num) {
            if (!Float.isNaN(f)) {
                buf.writeFloat(f);
            }
        }
    }

    public static MeshStep read(FriendlyByteBuf buf) {
        FxKind kind = FxKind.values()[buf.readByte()];
        String tex = buf.readUtf(48);
        int c1 = buf.readUnsignedMedium();
        int c2 = buf.readUnsignedMedium();
        boolean glow = buf.readBoolean();
        int mask = buf.readVarInt();
        float[] num = new float[KEYS.size()];
        for (int i = 0; i < num.length; i++) {
            num[i] = (mask & 1 << i) != 0 ? buf.readFloat() : Float.NaN;
        }
        return new MeshStep(VfxStep.When.CAST, kind, tex, c1, c2, glow, num);
    }
}
