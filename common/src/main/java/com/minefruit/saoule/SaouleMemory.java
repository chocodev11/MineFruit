package com.minefruit.saoule;

import com.minefruit.data.BloxSavedData;
import com.minefruit.data.MineFruitConfig;
import com.minefruit.data.PlayerData;
import com.minefruit.fruit.ModItems;
import com.minefruit.net.SaouleLinePayload;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The mind of Femme Saoule. There is one for the whole server, so she is the same person in every village: she knows where a guest
 * was last, what they drank there, how far her story got and who else came by. It only runs when somebody talks to her.
 */
public final class SaouleMemory extends SavedData {
    private static final String NAME = "minefruit_saoule";
    private static final Factory<SaouleMemory> FACTORY = new Factory<>(SaouleMemory::new, SaouleMemory::load, null);

    private static final int DAY = 24000;
    /** Two taverns are never closer than this. */
    private static final int SAME_TAVERN = 48;

    // Number of lines in the language files for each topic
    private static final int HELLO = 5;
    private static final int AGAIN = 2;
    private static final int MOVED = 3;
    private static final int STORY = 4;
    private static final int HINTS = 7;
    private static final int SOLD = 3;

    private final Map<UUID, Guest> guests = new HashMap<>();
    /** Cups sold in all villages together. */
    private int cups;
    private Visit lastVisit = Visit.NONE;
    private Visit lastCup = Visit.NONE;

    private static final class Guest {
        private long seenAt;
        private BlockPos place = BlockPos.ZERO;
        private int cups;
        private long cupAt = -DAY;
        private int talks;
        private int deaths;
        private int level;
        private transient String lastLine = "";
    }

    /** Something that guests in other villages can hear about. */
    private record Visit(String guest, BlockPos place, long at) {
        private static final Visit NONE = new Visit("", BlockPos.ZERO, 0);

        private boolean isNews(ServerPlayer listener, BlockPos here, long now) {
            return !guest.isEmpty() && !guest.equals(listener.getScoreboardName()) && now - at < DAY && distance(place, here) > SAME_TAVERN;
        }

        private CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("guest", guest);
            tag.putLong("place", place.asLong());
            tag.putLong("at", at);
            return tag;
        }

        private static Visit fromTag(CompoundTag tag) {
            return new Visit(tag.getString("guest"), BlockPos.of(tag.getLong("place")), tag.getLong("at"));
        }
    }

    private record Line(String key, Object... args) {
    }

    public static SaouleMemory get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public void greet(ServerPlayer player, FemmeSaouleEntity npc) {
        long now = player.server.overworld().getGameTime();
        BlockPos here = npc.blockPosition();
        PlayerData data = BloxSavedData.get(player.server).getOrCreate(player.getUUID());
        int deaths = player.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS));
        Guest guest = guests.get(player.getUUID());
        Line line;
        if (guest == null) {
            guest = new Guest();
            guests.put(player.getUUID(), guest);
            line = new Line("first");
        } else {
            line = greeting(player, guest, data, deaths, here, now);
        }
        guest.seenAt = now;
        guest.place = here;
        guest.deaths = deaths;
        guest.lastLine = line.key;
        if (data.survival == null) {             // creative shows the highest level
            guest.level = data.level;
        }
        lastVisit = new Visit(player.getScoreboardName(), here, now);
        setDirty();
        say(player, npc, guest, line, "talk");
    }

    private Line greeting(ServerPlayer player, Guest guest, PlayerData data, int deaths, BlockPos here, long now) {
        ServerLevel level = player.serverLevel();
        long away = now - guest.seenAt;
        int distance = distance(guest.place, here);
        boolean moved = distance > SAME_TAVERN;
        if (moved && away < 1200) {
            return new Line("fast", distance);
        }
        if (!moved && away < 400) {
            return pick(player, "again", AGAIN);
        }
        List<Line> lines = new ArrayList<>();
        if (moved) {
            lines.add(pick(player, "moved", MOVED, distance));
            lines.add(pick(player, "moved", MOVED, distance));
        }
        if (deaths > guest.deaths) {
            lines.add(new Line("died", deaths - guest.deaths));
        }
        if (data.survival == null && data.level >= guest.level + 10) {
            lines.add(new Line("grown", data.level - guest.level));
        }
        if (away >= 3 * DAY) {
            lines.add(new Line("long", away / DAY));
        }
        if (lastCup.isNews(player, here, now)) {
            lines.add(new Line("shared_cup", lastCup.guest, distance(lastCup.place, here)));
        } else if (lastVisit.isNews(player, here, now)) {
            lines.add(new Line("gossip", lastVisit.guest, distance(lastVisit.place, here)));
        }
        if (lines.isEmpty()) {
            lines.add(pick(player, "hello", HELLO));
            lines.add(pick(player, "hello", HELLO));
            if (level.isRaining()) {
                lines.add(new Line("rain"));
            }
            if (level.isNight()) {
                lines.add(new Line("night"));
            }
            if (data.bounty >= MineFruitConfig.get().bountyRanks.getOrDefault("Pirate", 25000L)) {
                lines.add(new Line("wanted", data.rank));
            }
        }
        if (lines.stream().anyMatch(line -> !line.key.equals(guest.lastLine))) {
            lines.removeIf(line -> line.key.equals(guest.lastLine));
        }
        return lines.get(player.getRandom().nextInt(lines.size()));
    }

    /** Her story goes on where it stopped, in whichever village that was; after the end she gives hints about the world. */
    public void talk(ServerPlayer player, FemmeSaouleEntity npc) {
        Guest guest = guests.get(player.getUUID());
        if (guest == null) {
            return;
        }
        Line line = guest.talks < STORY ? new Line("story." + guest.talks) : new Line("hint." + (guest.talks - STORY) % HINTS);
        guest.talks++;
        setDirty();
        say(player, npc, guest, line, "talk");
    }

    public void buy(ServerPlayer player, FemmeSaouleEntity npc) {
        Guest guest = guests.get(player.getUUID());
        if (guest == null) {
            return;
        }
        long now = player.server.overworld().getGameTime();
        if (!player.getAbilities().instabuild) {
            if (now - guest.cupAt < DAY) {
                say(player, npc, guest, new Line("enough"), "talk");
                return;
            }
            int price = price(guest);
            if (player.getInventory().countItem(Items.EMERALD) < price) {
                say(player, npc, guest, new Line("poor", price), "talk");
                return;
            }
            player.getInventory().clearOrCountMatchingItems(stack -> stack.is(Items.EMERALD), price, player.inventoryMenu.getCraftSlots());
            guest.cups++;
            guest.cupAt = now;
            cups++;
            lastCup = new Visit(player.getScoreboardName(), npc.blockPosition(), now);
            setDirty();
        }
        player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.OBLIVION_WINE.get()));
        npc.level().playSound(null, npc.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0f, 0.9f);
        say(player, npc, guest, pick(player, "sold", SOLD, cups), "cheers");
    }

    /** Every cup costs more than the one before, no matter where it was bought. */
    private static int price(Guest guest) {
        return Math.min(64, 16 + 8 * guest.cups);
    }

    private static void say(ServerPlayer player, FemmeSaouleEntity npc, Guest guest, Line line, String clip) {
        npc.play(clip);
        NetworkManager.sendToPlayer(player, new SaouleLinePayload(npc.getId(), Component.translatable("saoule.minefruit." + line.key, line.args), price(guest)));
    }

    private static Line pick(ServerPlayer player, String topic, int count, Object... args) {
        return new Line(topic + "." + player.getRandom().nextInt(count), args);
    }

    private static int distance(BlockPos a, BlockPos b) {
        return (int) Math.sqrt(a.distSqr(b));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag guestsTag = new CompoundTag();
        guests.forEach((id, guest) -> {
            CompoundTag entry = new CompoundTag();
            entry.putLong("seenAt", guest.seenAt);
            entry.putLong("place", guest.place.asLong());
            entry.putInt("cups", guest.cups);
            entry.putLong("cupAt", guest.cupAt);
            entry.putInt("talks", guest.talks);
            entry.putInt("deaths", guest.deaths);
            entry.putInt("level", guest.level);
            guestsTag.put(id.toString(), entry);
        });
        tag.put("guests", guestsTag);
        tag.putInt("cups", cups);
        tag.put("lastVisit", lastVisit.toTag());
        tag.put("lastCup", lastCup.toTag());
        return tag;
    }

    private static SaouleMemory load(CompoundTag tag, HolderLookup.Provider registries) {
        SaouleMemory memory = new SaouleMemory();
        CompoundTag guestsTag = tag.getCompound("guests");
        for (String id : guestsTag.getAllKeys()) {
            CompoundTag entry = guestsTag.getCompound(id);
            Guest guest = new Guest();
            guest.seenAt = entry.getLong("seenAt");
            guest.place = BlockPos.of(entry.getLong("place"));
            guest.cups = entry.getInt("cups");
            guest.cupAt = entry.getLong("cupAt");
            guest.talks = entry.getInt("talks");
            guest.deaths = entry.getInt("deaths");
            guest.level = entry.getInt("level");
            memory.guests.put(UUID.fromString(id), guest);
        }
        memory.cups = tag.getInt("cups");
        memory.lastVisit = Visit.fromTag(tag.getCompound("lastVisit"));
        memory.lastCup = Visit.fromTag(tag.getCompound("lastCup"));
        return memory;
    }
}
