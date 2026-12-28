package dev.craftingepochs;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Dimension-local, independent of loaded chunks. Clients only receive visible pins. */
final class TrailAtlas extends SavedData {
    static final int LIFETIME=20*60*10, LIMIT=32, VISIBLE=64;
    static final Factory<TrailAtlas> FACTORY=new Factory<>(TrailAtlas::new,TrailAtlas::load);
    private record Mark(UUID owner,UUID sharedWith,String name,long end){}
    private final Map<BlockPos,Mark> marks=new HashMap<>();
    long revision;

    static TrailAtlas of(ServerLevel level){
        return level.getDataStorage().computeIfAbsent(FACTORY,"craftingepochs_trails");
    }
    private void changed(){revision++;setDirty();}
    void remove(BlockPos pos){
        if(marks.remove(pos)!=null)changed();
    }
    private void prune(long now){
        if(marks.values().removeIf(m->m.end!=0 && m.end<=now))changed();
    }
    boolean room(UUID owner,long now){
        prune(now);
        return marks.values().stream().filter(m->m.owner.equals(owner)).count()<LIMIT;
    }
    void add(BlockPos pos,UUID owner,String name,long end){
        String clean=name.strip().replaceAll("[\\p{Cntrl}§]","");
        clean=clean.substring(0,clean.offsetByCodePoints(0,Math.min(20,clean.codePointCount(0,clean.length()))));
        marks.put(pos.immutable(),new Mark(owner,null,clean,end));
        changed();
    }
    long remaining(BlockPos pos,long now){
        var m=marks.get(pos);
        return m==null?0:Math.max(0,m.end-now);
    }
    String toggle(BlockPos pos,UUID player,Parties group,long now){
        prune(now);
        Mark m=marks.get(pos);
        if(m==null)return "标记已失效";
        if(!m.owner.equals(player))return "仅放置者能设置共享";
        UUID host=group.leader(player);
        boolean share=!host.equals(m.sharedWith);
        if(share && group.solo(player))return "当前仅自己可见 · 先用终端组队";
        marks.put(pos.immutable(),new Mark(player,share?host:null,m.name,m.end));
        changed();
        return share?"已分享给当前团队":"已改为仅自己可见";
    }

    record Pin(BlockPos pos,String name,long end,boolean mine,boolean shared){
        boolean torch(){return end!=0;}
        String label(){return name.isBlank()?(torch()?"信号火把":"路标旗帜"):name;}
    }
    record Chart(List<Pin> pins,boolean truncated){
        void write(RegistryFriendlyByteBuf b){
            b.writeBoolean(truncated);
            b.writeVarInt(pins.size());
            for(Pin p:pins){
                b.writeBlockPos(p.pos);b.writeUtf(p.name,48);b.writeLong(p.end);
                b.writeBoolean(p.mine);b.writeBoolean(p.shared);
            }
        }
        static Chart read(RegistryFriendlyByteBuf b){
            boolean truncated=b.readBoolean();
            int n=b.readVarInt();
            if(n<0||n>VISIBLE)throw new IllegalArgumentException("Invalid marker count");
            List<Pin> pins=new ArrayList<>();
            for(int i=0;i<n;i++)pins.add(new Pin(b.readBlockPos(),b.readUtf(48),b.readLong(),b.readBoolean(),b.readBoolean()));
            return new Chart(List.copyOf(pins),truncated);
        }
    }
    Chart visible(UUID viewer,BlockPos origin,Parties group,long now){
        prune(now);
        UUID host=group.leader(viewer);
        List<Pin> pins=new ArrayList<>();
        marks.forEach((pos,m)->{
            boolean mine=m.owner.equals(viewer);
            boolean shared=host.equals(m.sharedWith) && host.equals(group.leader(m.owner));
            if(mine || shared)pins.add(new Pin(pos,m.name,m.end,mine,shared));
        });
        pins.sort(Comparator.comparingDouble((Pin pin)->origin.distSqr(pin.pos)).thenComparing(Pin::pos));
        return new Chart(List.copyOf(pins.subList(0,Math.min(VISIBLE,pins.size()))),pins.size()>VISIBLE);
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider reg){
        ListTag list=new ListTag();
        marks.forEach((pos,m)->{
            CompoundTag row=new CompoundTag();
            row.putLong("pos",pos.asLong());row.putUUID("owner",m.owner);
            if(m.sharedWith!=null)row.putUUID("host",m.sharedWith);
            row.putString("name",m.name);row.putLong("end",m.end);
            list.add(row);
        });
        tag.put("marks",list);
        return tag;
    }
    static TrailAtlas load(CompoundTag tag,HolderLookup.Provider reg){
        TrailAtlas atlas=new TrailAtlas();
        for(Tag raw:tag.getList("marks",Tag.TAG_COMPOUND)){
            CompoundTag row=(CompoundTag)raw;
            atlas.marks.put(BlockPos.of(row.getLong("pos")),new Mark(row.getUUID("owner"),
                row.hasUUID("host")?row.getUUID("host"):null,row.getString("name"),row.getLong("end")));
        }
        return atlas;
    }
}
