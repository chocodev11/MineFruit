package com.minefruit.net;

import com.minefruit.MineFruit;
import com.minefruit.fx.FxMesh;
import com.minefruit.fx.MeshStep;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public record FxPayload(int group, Vec3 pos, Vec3 dir, FxMesh.Motion motion, List<MeshStep> steps) implements CustomPacketPayload {
    public static final Type<FxPayload> TYPE = new Type<>(MineFruit.id("fx"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FxPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.group);
                buf.writeVec3(p.pos);
                buf.writeVec3(p.dir);
                buf.writeVec3(p.motion.vel());
                buf.writeFloat(p.motion.gravity());
                buf.writeVarInt(p.motion.life());
                buf.writeFloat(p.motion.len());
                buf.writeVarInt(p.motion.entityId());
                buf.writeVarInt(p.steps.size());
                p.steps.forEach(s -> s.write(buf));
            },
            buf -> new FxPayload(buf.readVarInt(), buf.readVec3(), buf.readVec3(),
                    new FxMesh.Motion(buf.readVec3(), buf.readFloat(), buf.readVarInt(), buf.readFloat(), buf.readVarInt()),
                    buf.readList(b -> MeshStep.read(b)))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
