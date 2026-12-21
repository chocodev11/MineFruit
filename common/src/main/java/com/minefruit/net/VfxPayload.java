package com.minefruit.net;

import com.minefruit.MineFruit;
import com.minefruit.fx.VfxStep;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Particle layers that start at one point; age counts ticks since the skill started. */
public record VfxPayload(Vec3 pos, Vec3 dir, int age, List<VfxStep> steps) implements CustomPacketPayload {
    public static final Type<VfxPayload> TYPE = new Type<>(MineFruit.id("vfx"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VfxPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVec3(p.pos);
                buf.writeVec3(p.dir);
                buf.writeVarInt(p.age);
                buf.writeVarInt(p.steps.size());
                p.steps.forEach(s -> s.write(buf));
            },
            buf -> new VfxPayload(buf.readVec3(), buf.readVec3(), buf.readVarInt(), buf.readList(b -> VfxStep.read(b)))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
