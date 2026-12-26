package dev.craftingepochs;

import java.util.*;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Team archives, shared across all dimensions and desks. */
final class Research extends SavedData {
    static final Factory<Research> FACTORY = new Factory<>(Research::new, Research::load);
    private final Map<UUID, Team> teams = new HashMap<>();
    final Parties parties=new Parties(this::setDirty);
    static final class Team {
        private final List<ItemStack> relics=new ArrayList<>();
        int relicCount(){return relics.size();}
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
        Team t = teams.computeIfAbsent(parties.leader(owner), k -> new Team());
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

    String recordDrawing(UUID player,long now,Container bag){
        Team team=get(player,now);
        if(team.learned(Plans.MACHINING))return "已掌握机械加工，图纸保留";
        if(team.job==Plans.MACHINING)return "正在研究机械加工，图纸保留";
        if(!Plans.pay(bag,new Plans.Cost[]{Plans.c(Epochs.DRAWING,1,"机械加工图纸")}))
            return "需要机械加工图纸";
        team.known|=1<<Plans.MACHINING;
        setDirty();
        return Plans.ready(team.known,Plans.MACHINING)?"机械加工已掌握":"已录入机械加工，补齐水力或风力后可用";
    }

    String deposit(UUID player,long now,Container source){
        Team team=get(player,now);
        if(team.relicCount()>=64)return "遗物库已满";
        for(int i=0;i<Math.min(36,source.getContainerSize());i++){
            if(!source.getItem(i).is(Epochs.RELIC.get()))continue;
            team.relics.add(source.removeItem(i,1));
            source.setChanged();
            setDirty();
            return "已存入团队遗物库 · 仅队长可取回";
        }
        return "需要回澜轮实物";
    }
    String withdraw(UUID player,long now,Inventory target){
        if(!parties.owns(player))return "仅队长可取出遗物";
        Team team=get(player,now);
        if(team.relics.isEmpty())return "没有库存";
        int slot=target.getFreeSlot();
        if(slot<0)return "背包已满，遗物仍在库中";
        target.setItem(slot,team.relics.removeLast());
        target.setChanged();
        setDirty();
        return "已取回一件回澜轮";
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("schemaVersion", 2);
        tag.put("members",parties.save());
        ListTag list = new ListTag();
        teams.forEach((uuid,t) -> {
            CompoundTag n = new CompoundTag();
            n.putUUID("owner", uuid);
            n.putInt("known", t.known);
            n.putBoolean("machined",t.machined);
            if (t.gate != null) n.putLong("gate",t.gate.asLong());
            n.putInt("job", t.job);
            n.putLong("due", t.due);
            ListTag relics=new ListTag();
            for(ItemStack stack:t.relics)relics.add(stack.save(registries));
            n.put("relics",relics);
            list.add(n);
        });
        tag.put("teams", list);
        return tag;
    }

    static Research load(CompoundTag tag, HolderLookup.Provider registries) {
        Research data = new Research();
        int schema=tag.getInt("schemaVersion");
        if (schema!=1 && schema!=2) throw new IllegalArgumentException("Unsupported T0 research schema");
        data.parties.load(tag.getList("members",Tag.TAG_COMPOUND));
        for (Tag raw : tag.getList("teams", Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag) raw;
            Team t = new Team();
            t.known = n.getInt("known");
            t.machined = n.getBoolean("machined");
            if (n.contains("gate",Tag.TAG_LONG)) t.gate=BlockPos.of(n.getLong("gate"));
            t.job = n.getInt("job");
            t.due = n.getLong("due");
            for(Tag entry:n.getList("relics",Tag.TAG_COMPOUND)){
                ItemStack stack=ItemStack.parse(registries,entry).orElseThrow();
                if(!stack.is(Epochs.RELIC.get()) || stack.getCount()!=1)throw new IllegalArgumentException("Invalid relic");
                t.relics.add(stack);
            }
            data.teams.put(n.getUUID("owner"), t);
        }
        return data;
    }
}
