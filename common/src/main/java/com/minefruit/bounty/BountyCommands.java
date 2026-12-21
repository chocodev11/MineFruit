package com.minefruit.bounty;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.minefruit.data.BloxSavedData;
import com.minefruit.data.PlayerData;
import com.minefruit.net.BountyTopPayload;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class BountyCommands {
    private BountyCommands() {
    }

    public static void init() {
        CommandRegistrationEvent.EVENT.register((dispatcher, registry, selection) ->
                dispatcher.register(Commands.literal("bounty")
                        .then(Commands.literal("me").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            PlayerData data = BloxSavedData.get(ctx.getSource().getServer()).getOrCreate(player.getUUID());
                            ctx.getSource().sendSuccess(() -> Component.translatable(
                                    "message.minefruit.bounty_me", data.rank, data.bounty), false);
                            return 1;
                        }))
                        .then(Commands.literal("top").executes(ctx -> {
                            List<BountyTopPayload.Entry> top = BountyManager.topEntries(ctx.getSource().getServer(), 10);
                            ctx.getSource().sendSuccess(() -> Component.literal("=== Bounty Top ===")
                                    .withStyle(ChatFormatting.GOLD), false);
                            for (int i = 0; i < top.size(); i++) {
                                BountyTopPayload.Entry e = top.get(i);
                                final int rankNum = i + 1;
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "#" + rankNum + " " + e.name() + " — " + e.bounty() + " (" + e.rank() + ")"), false);
                            }
                            return 1;
                        }))
                        .then(Commands.literal("set")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .then(Commands.argument("amount", LongArgumentType.longArg(0L))
                                                .executes(ctx -> {
                                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                                    long amount = LongArgumentType.getLong(ctx, "amount");
                                                    BountyManager.setBounty(ctx.getSource().getServer(), target.getUUID(), amount, target);
                                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                                            "Set " + target.getScoreboardName() + " bounty to " + amount), true);
                                                    return 1;
                                                }))))
                        .then(Commands.literal("reset")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                            BountyManager.setBounty(ctx.getSource().getServer(), target.getUUID(), 0L, target);
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "Reset " + target.getScoreboardName() + " bounty"), true);
                                            return 1;
                                        })))
                ));
    }
}
