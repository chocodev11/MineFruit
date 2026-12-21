package com.minefruit.net;

import com.minefruit.MineFruit;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

public record BountyTopPayload(List<Entry> entries) implements CustomPacketPayload {
    public record Entry(String name, long bounty, String rank) {
    }

    public static final Type<BountyTopPayload> TYPE = new Type<>(MineFruit.id("bounty_top"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BountyTopPayload> CODEC =
            StreamCodec.of(BountyTopPayload::encode, BountyTopPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, BountyTopPayload p) {
        buf.writeVarInt(p.entries.size());
        for (Entry e : p.entries) {
            buf.writeUtf(e.name, 64);
            buf.writeVarLong(e.bounty);
            buf.writeUtf(e.rank, 64);
        }
    }

    private static BountyTopPayload decode(RegistryFriendlyByteBuf buf) {
        int n = Math.min(32, buf.readVarInt());
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new Entry(buf.readUtf(64), buf.readVarLong(), buf.readUtf(64)));
        }
        return new BountyTopPayload(list);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
