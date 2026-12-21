package com.minefruit.skill;

@FunctionalInterface
public interface SkillPrimitive {
    void cast(CastContext ctx);
}
