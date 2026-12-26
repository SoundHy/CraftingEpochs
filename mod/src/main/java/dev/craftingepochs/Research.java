package dev.craftingepochs;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** M1: each solo team is identified by its founder. No chunk tickets or wall-clock timers. */
final class Research extends SavedData {
    static final Factory<Research> FACTORY = new Factory<>(Research::new, Research::load);
    private final Map<UUID, Team> teams = new HashMap<>();
    static final class Team {
        int known;
        boolean machined;
        BlockPos gate; // The first successful overworld ignition also unlocks T1.

        int job = -1;
        long due;

        boolean learned(int tech) { return (known & (1 << tech)) != 0; }
        boolean ready(int tech) { return Plans.ready(known,tech) && (tech != Plans.GATE || machined); }
    }

    static Research of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "craftingepochs_research");
    }

    Team get(UUID owner, long tick) {
        Team t = teams.computeIfAbsent(owner, k -> new Team());
        if (t.job >= 0 && tick >= t.due) {
            t.known |= 1 << t.job;
            t.job = -1;
            t.due = 0;
            setDirty();
        }
        return t;
    }

    boolean start(UUID owner, long tick, int id, java.util.function.BooleanSupplier pay) {
        Team t = get(owner, tick);
        if (id < 0 || id >= Plans.COUNT || t.job >= 0 || t.learned(id) || !t.ready(id) || !pay.getAsBoolean()) return false;
        t.job = id;
        t.due = tick + 20L * Plans.SECONDS[id];
        setDirty();
        return true;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("schemaVersion", 1);
        ListTag list = new ListTag();
        teams.forEach((uuid,t) -> {
            CompoundTag n = new CompoundTag();
            n.putUUID("owner", uuid);
            n.putInt("known", t.known);
            n.putBoolean("machined",t.machined);
            if (t.gate != null) n.putLong("gate",t.gate.asLong());
            n.putInt("job", t.job);
            n.putLong("due", t.due);
            list.add(n);
        });
        tag.put("teams", list);
        return tag;
    }

    static Research load(CompoundTag tag, HolderLookup.Provider registries) {
        Research data = new Research();
        if (tag.getInt("schemaVersion") != 1) throw new IllegalArgumentException("Unsupported T0 research schema");
        for (Tag raw : tag.getList("teams", Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag) raw;
            Team t = new Team();
            t.known = n.getInt("known");
            t.machined = n.getBoolean("machined");
            if (n.contains("gate",Tag.TAG_LONG)) t.gate=BlockPos.of(n.getLong("gate"));
            t.job = n.getInt("job");
            t.due = n.getLong("due");
            data.teams.put(n.getUUID("owner"), t);
        }
        return data;
    }
}
