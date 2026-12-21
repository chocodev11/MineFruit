package com.minefruit.skill;

import com.minefruit.data.SkillDef;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public record SkillSource(
        String id,
        boolean fruit,
        boolean awakened,
        int mastery,
        List<SkillDef> slots,
        ItemStack stack
) {
    public SkillDef slot(int index) {
        if (index < 0 || index >= slots.size()) {
            return null;
        }
        return slots.get(index);
    }
}
