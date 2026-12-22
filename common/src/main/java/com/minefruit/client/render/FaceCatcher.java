package com.minefruit.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Takes down the faces that entities draw, sorted by texture. Only faces that would also get the outline of the game count as part of the body. */
final class FaceCatcher {
    /** Faces of one texture, given by its number in OpenGL. The mesh is used up by drawing or uploading it. */
    record Faces(int texture, MeshData mesh) {
    }

    private static final class Batch {
        private final ByteBufferBuilder memory = new ByteBufferBuilder(1 << 14);
        private BufferBuilder faces;
    }

    private final Map<RenderType, Batch> batches = new HashMap<>();

    /** Everything drawn into the result is taken down in one colour, and goes on to the other buffers as if nothing had happened if there are any. */
    MultiBufferSource around(@Nullable MultiBufferSource drawn, int color) {
        return type -> {
            // an invisible body that glows is drawn as an outline and nothing else
            RenderType outline = type.isOutline() ? type : type.outline().orElse(null);
            VertexConsumer onward = drawn == null || type.isOutline() ? null : drawn.getBuffer(type);
            if (outline == null || type.mode() != VertexFormat.Mode.QUADS) {
                return onward != null ? onward : new Copy(null, null, 0);
            }
            Batch batch = batches.computeIfAbsent(outline, key -> new Batch());
            if (batch.faces == null) {
                batch.faces = new BufferBuilder(batch.memory, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            }
            return new Copy(batch.faces, onward, color);
        };
    }

    /** Hands over what has been taken down and starts again. */
    List<Faces> take() {
        List<Faces> out = new ArrayList<>(batches.size());
        batches.entrySet().removeIf(entry -> {
            Batch batch = entry.getValue();
            if (batch.faces == null) {
                batch.memory.close();
                return true;
            }
            MeshData mesh = batch.faces.build();
            batch.faces = null;
            if (mesh != null) {
                entry.getKey().setupRenderState();
                out.add(new Faces(RenderSystem.getShaderTexture(0), mesh));
                entry.getKey().clearRenderState();
            }
            return false;
        });
        return out;
    }

    private record Copy(@Nullable BufferBuilder caught, @Nullable VertexConsumer onward, int color) implements VertexConsumer {
        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            if (caught != null) {
                caught.addVertex(x, y, z).setUv(u, v).setColor(this.color);
            }
            if (onward != null) {
                onward.addVertex(x, y, z, color, u, v, overlay, light, nx, ny, nz);
            }
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (caught != null) {
                caught.addVertex(x, y, z).setColor(color);
            }
            if (onward != null) {
                onward.addVertex(x, y, z);
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            if (onward != null) {
                onward.setColor(r, g, b, a);
            }
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            if (caught != null) {
                caught.setUv(u, v);
            }
            if (onward != null) {
                onward.setUv(u, v);
            }
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            if (onward != null) {
                onward.setUv1(u, v);
            }
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            if (onward != null) {
                onward.setUv2(u, v);
            }
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (onward != null) {
                onward.setNormal(x, y, z);
            }
            return this;
        }
    }
}
