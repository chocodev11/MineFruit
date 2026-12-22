package com.minefruit.client.fx;

import com.minefruit.MineFruit;
import com.minefruit.client.render.HakiLooks;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Reads the effect sheets and models in the background while resources load, so no cast has to wait for the disk. */
public final class FxAssets extends SimplePreparableReloadListener<FxAssets.Loaded> {
    record Loaded(Map<String, FxTextures.Sheet> sheets, Map<String, FxModels.Model> models) {
    }

    private interface Decoder<T> {
        T decode(Resource resource) throws IOException;
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        return new Loaded(read(manager, "textures/fx", ".png", FxTextures::decode), read(manager, "fx_models", ".bin", FxModels::decode));
    }

    private static <T> Map<String, T> read(ResourceManager manager, String folder, String ending, Decoder<T> decoder) {
        Map<String, T> out = new ConcurrentHashMap<>();
        Map<ResourceLocation, Resource> files = manager.listResources(folder, id -> id.getNamespace().equals(MineFruit.MOD_ID) && id.getPath().endsWith(ending));
        files.entrySet().parallelStream().forEach(file -> {
            String path = file.getKey().getPath();
            try {
                out.put(path.substring(folder.length() + 1, path.length() - ending.length()), decoder.decode(file.getValue()));
            } catch (IOException e) {
                MineFruit.LOGGER.warn("Could not read effect asset {}", file.getKey(), e);
            }
        });
        return out;
    }

    @Override
    protected void apply(Loaded loaded, ResourceManager manager, ProfilerFiller profiler) {
        FxTextures.use(loaded.sheets);
        FxModels.use(loaded.models);
        HakiLooks.reload();
    }
}
