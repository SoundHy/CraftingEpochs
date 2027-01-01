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
    final PortalLinks portals=new PortalLinks(this::setDirty);
    final Parties parties=new Parties(this::setDirty);
    static final class Team {
        private final List<ItemStack> relics=new ArrayList<>();
        int relicCount(){return relics.size();}
        int known,guideMarks;
        boolean machined, tested, fromDrawing, honeyRecipe;
        int catalogue(){return known|(honeyRecipe?Plans.HONEY_KNOWN:0);}
        BlockPos gate; // The first successful overworld ignition also unlocks T1.

        int job = -1, waiting = -1;
        boolean speed, queue, instant;
        int duration(int id){return Plans.SECONDS[id]*(speed?10:20);}
        int upgrades(){return (speed?1:0)|(queue?2:0);}
        long due;

        boolean learned(int tech) { return (known & (1 << tech)) != 0; }
        boolean ready(int tech) { return Plans.ready(known,tech) && (tech!=Plans.STRUCTURE || machined)
                && (tech!=Plans.GATE || (machined && tested)); }
    }

    void mark(Team team,int action){
        if((team.guideMarks&action)==action)return;
        team.guideMarks|=action;
        setDirty();
    }

    static Research of(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "craftingepochs_research");
    }

    Team get(UUID owner, long tick) {
        Team t = teams.computeIfAbsent(parties.leader(owner), k -> new Team());
        while (t.job >= 0 && tick >= t.due) {
            t.known |= 1 << t.job;
            t.job = t.waiting;
            t.waiting = -1;
            // Carry unused elapsed time into the prepaid job even if every desk unloaded.
            t.due = t.job<0 ? 0 : t.due+t.duration(t.job);
            setDirty();
        }
        return t;
    }

    boolean submit(net.minecraft.world.entity.player.Player p,long tick,int id){
        if(id<0 || id>=Plans.COUNT)return false;
        var t=get(p.getUUID(),tick);
        if(!p.isCreative() && !t.instant)
            return start(p.getUUID(),tick,id,()->MaterialOrder.pay(p.getInventory(),Plans.STUDY[id]));
        if(t.learned(id) || !t.ready(id) || t.job==id || t.waiting==id)return false;
        if(!p.isCreative() && !MaterialOrder.pay(p.getInventory(),Plans.STUDY[id]))return false;
        t.known|=1<<id;
        setDirty();
        return true;
    }

    void unlock(Team t,long now,int id){
        t.known |= 1<<id;
        if(t.waiting==id)t.waiting=-1;
        if(t.job==id){
            t.job=t.waiting;
            t.waiting=-1;
            t.due=t.job<0?0:now+t.duration(t.job);
        }
        setDirty();
    }

    boolean start(UUID owner, long tick, int id, java.util.function.BooleanSupplier pay) {
        Team t = get(owner, tick);
        if (id < 0 || id >= Plans.COUNT || id==t.job || t.waiting>=0 || (t.job>=0 && !t.queue)
            || t.learned(id) || !t.ready(id) || !pay.getAsBoolean())return false;
        if(t.job>=0)t.waiting=id;
        else {
            t.job=id;
            t.due=tick+t.duration(id);
        }
        setDirty();
        return true;
    }

    String install(UUID player,long now,ItemStack module){
        if(!parties.owns(player))return "请队长安装团队模块";
        Team t=get(player,now);
        if(!t.learned(Plans.RESEARCH))return "请先研究工坊管理";
        boolean speed=module.is(Epochs.SPEED_KIT.get());
        if(!speed && !module.is(Epochs.QUEUE_KIT.get()))return "需要研发模块";
        if(speed?t.speed:t.queue)return "团队已安装，模块保留";
        if(speed){
            t.speed=true;
            if(t.job>=0)t.due=now+(t.due-now+1)/2;
        }else t.queue=true;
        module.shrink(1);
        setDirty();
        return speed?"团队研究加速至两倍 · 当前剩余时间已折半":"团队可预付一个候补项目";
    }

    String recordDrawing(UUID player,long now,Container bag){
        Team team=get(player,now);
        if(team.learned(Plans.MACHINING))return "已掌握机械加工，图纸保留";
        if(team.job==Plans.MACHINING || team.waiting==Plans.MACHINING)return "正在研究机械加工，图纸保留";
        if(!Plans.pay(bag,new Plans.Cost[]{Plans.c(Epochs.DRAWING,1,"精密坯件工艺图纸")}))
            return "需要精密坯件工艺图纸";
        team.known|=1<<Plans.MACHINING;
        team.fromDrawing=true;
        setDirty();
        return Plans.ready(team.known,Plans.MACHINING)?"机械加工已掌握":"已录入机械加工，补齐水力或风力后可用";
    }

    String deposit(UUID player,long now,Container source){
        Team team=get(player,now);
        if(team.relicCount()>=64)return "遗物库已满";
        for(int i=0;i<Math.min(36,source.getContainerSize());i++){
            if(!source.getItem(i).is(Epochs.RELIC.get()))continue;
            mark(team,GuideBook.RELIC_STORED);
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
        tag.putInt("schemaVersion", 3);
        portals.save(tag);
        tag.put("members",parties.save());
        ListTag list = new ListTag();
        teams.forEach((uuid,t) -> {
            CompoundTag n = new CompoundTag();
            n.putUUID("owner", uuid);
            n.putBoolean("honeyRecipe",t.honeyRecipe);
            n.putBoolean("fromDrawing",t.fromDrawing);
            n.putInt("guideMarks",t.guideMarks);
            n.putInt("known", t.known);
            n.putBoolean("machined",t.machined);
            n.putBoolean("tested",t.tested);
            if (t.gate != null) n.putLong("gate",t.gate.asLong());
            n.putInt("job", t.job);
            n.putLong("due", t.due);
            n.putInt("waiting",t.waiting);
            n.putBoolean("speed",t.speed);
            n.putBoolean("queue",t.queue);
            n.putBoolean("instant",t.instant);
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
        if (schema<1 || schema>3) throw new IllegalArgumentException("Unsupported T0 research schema");
        data.portals.load(tag,registries);
        data.parties.load(tag.getList("members",Tag.TAG_COMPOUND));
        for (Tag raw : tag.getList("teams", Tag.TAG_COMPOUND)) {
            CompoundTag n = (CompoundTag) raw;
            Team t = new Team();
            t.honeyRecipe=n.getBoolean("honeyRecipe");
            t.fromDrawing=n.getBoolean("fromDrawing");
            t.guideMarks=n.getInt("guideMarks");
            t.known = n.getInt("known");
            t.machined = n.getBoolean("machined");
            t.tested = n.getBoolean("tested");
            if (n.contains("gate",Tag.TAG_LONG)) t.gate=BlockPos.of(n.getLong("gate"));
            t.job = n.getInt("job");
            t.due = n.getLong("due");
            t.waiting=n.contains("waiting",Tag.TAG_INT)?n.getInt("waiting"):-1;
            t.speed=n.getBoolean("speed");
            t.queue=n.getBoolean("queue");
            t.instant=n.getBoolean("instant");
            for(Tag entry:n.getList("relics",Tag.TAG_COMPOUND)){
                ItemStack stack=ItemStack.parse(registries,entry).orElseThrow();
                if(!stack.is(Epochs.RELIC.get()) || stack.getCount()!=1)throw new IllegalArgumentException("Invalid relic");
                t.relics.add(stack);
            }
            if(!tag.contains("doors") && t.gate!=null)data.portals.inherit(n.getUUID("owner"));
            data.teams.put(n.getUUID("owner"), t);
        }
        return data;
    }
}
