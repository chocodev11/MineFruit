package com.minefruit.pvp;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.minefruit.data.BloxSavedData;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class SafeZoneCommands {
    private SafeZoneCommands() {
    }

    public static void init() {
        CommandRegistrationEvent.EVENT.register((dispatcher, registry, selection) ->
                dispatcher.register(Commands.literal("safezone")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("add")
                                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 10000))
                                        .executes(ctx -> {
                                            CommandSourceStack src = ctx.getSource();
                                            SafeZone zone = SafeZone.at(dimension(src), BlockPos.containing(src.getPosition()),
                                                    IntegerArgumentType.getInteger(ctx, "radius"));
                                            BloxSavedData saved = BloxSavedData.get(src.getServer());
                                            saved.safeZones().add(zone);
                                            saved.markChanged();
                                            src.sendSuccess(() -> Component.literal("Added safe zone " + describe(zone)), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("remove").executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            BloxSavedData saved = BloxSavedData.get(src.getServer());
                            int before = saved.safeZones().size();
                            saved.safeZones().removeIf(zone -> zone.contains(dimension(src), src.getPosition().x, src.getPosition().z));
                            int removed = before - saved.safeZones().size();
                            if (removed == 0) {
                                src.sendFailure(Component.literal("There is no safe zone here"));
                                return 0;
                            }
                            saved.markChanged();
                            src.sendSuccess(() -> Component.literal("Removed " + removed + " safe zone(s)"), true);
                            return removed;
                        }))
                        .then(Commands.literal("list").executes(ctx -> {
                            List<SafeZone> zones = BloxSavedData.get(ctx.getSource().getServer()).safeZones();
                            ctx.getSource().sendSuccess(() -> Component.literal("Safe zones: " + zones.size()), false);
                            for (SafeZone zone : zones) {
                                ctx.getSource().sendSuccess(() -> Component.literal("- " + describe(zone)), false);
                            }
                            return zones.size();
                        }))
                ));
    }

    private static String dimension(CommandSourceStack src) {
        return src.getLevel().dimension().location().toString();
    }

    private static String describe(SafeZone zone) {
        return zone.dimension() + " " + zone.x() + " " + zone.z() + ", radius " + zone.radius();
    }
}
