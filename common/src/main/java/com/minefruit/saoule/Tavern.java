package com.minefruit.saoule;

import com.minefruit.MineFruit;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

import java.util.ArrayList;
import java.util.List;

/** The tavern of Femme Saoule, once in every village. */
public final class Tavern {
    private static final StructurePoolElement ELEMENT =
            StructurePoolElement.single(MineFruit.id("village/tavern").toString()).apply(StructureTemplatePool.Projection.RIGID);

    private Tavern() {
    }

    /** Puts the tavern in front of the houses until the village has one. Also works for villages of other mods that name their pools like vanilla. */
    public static List<StructurePoolElement> offer(List<StructurePoolElement> houses, ResourceLocation pool, List<?> pieces) {
        String path = pool.getPath();
        if (!path.startsWith("village/") || !path.endsWith("/houses")) {
            return houses;
        }
        for (Object piece : pieces) {
            if (piece instanceof PoolElementStructurePiece placed && placed.getElement() == ELEMENT) {
                return houses;
            }
        }
        List<StructurePoolElement> withTavern = new ArrayList<>(houses.size() + 1);
        withTavern.add(ELEMENT);
        withTavern.addAll(houses);
        return withTavern;
    }
}
