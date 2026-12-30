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
    private record Mark(UUID owner,UUID sharedWith,String name,long end,int color,int shape){}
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
        marks.put(pos.immutable(),new Mark(owner,null,clean,end,0,0));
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
        marks.put(pos.immutable(),new Mark(player,share?host:null,m.name,m.end,m.color,m.shape));
        changed();
        return share?"已分享给当前团队":"已改为仅自己可见";
    }

    static final int[] COLORS={0xff9de4c8,0xffff6458,0xffffb551,0xffffed76,0xff9ee45a,0xff77bcff,0xffce9aff,0xffff98ce};
    static final String[] SHAPES={"圆形","三角形","方形","五角星"};
    String configure(BlockPos pos,UUID owner,String name,int color,int shape,boolean share,Parties group){
        var old=marks.get(pos);
        if(old==null || old.end!=0 || !old.owner.equals(owner))return "只能设置自己的路标旗帜";
        if(color<0 || color>=COLORS.length || shape<0 || shape>=SHAPES.length)return "请选择有效的颜色和图形";
        if(share && group.solo(owner))return "请先组队，再分享旗帜";
        String clean=name.strip().replaceAll("[\\p{C}§]","");
        if(clean.codePointCount(0,clean.length())>20)return "旗帜名称最多 20 字";
        marks.put(pos.immutable(),new Mark(owner,share?group.leader(owner):null,clean,0,color,shape));
        changed();return "已保存旗帜设置";
    }
    record Pin(BlockPos pos,String name,long end,boolean mine,boolean shared,int color,int shape,boolean portal){
        boolean torch(){return end!=0;}
        String label(){return name.isBlank()?(torch()?"信号火把":"路标旗帜"):name;}
    }
    record Chart(List<Pin> pins,boolean truncated){
        void write(RegistryFriendlyByteBuf b){
            b.writeBoolean(truncated);
            b.writeVarInt(pins.size());
            for(Pin p:pins){
                b.writeBlockPos(p.pos);b.writeUtf(p.name,48);b.writeLong(p.end);
                b.writeBoolean(p.mine);b.writeBoolean(p.shared);b.writeByte(p.color);b.writeByte(p.shape);b.writeBoolean(p.portal);
            }
        }
        static Chart read(RegistryFriendlyByteBuf b){
            boolean truncated=b.readBoolean();
            int n=b.readVarInt();
            if(n<0||n>VISIBLE)throw new IllegalArgumentException("Invalid marker count");
            List<Pin> pins=new ArrayList<>();
            for(int i=0;i<n;i++)pins.add(new Pin(b.readBlockPos(),b.readUtf(48),b.readLong(),b.readBoolean(),b.readBoolean(),b.readUnsignedByte(),b.readUnsignedByte(),b.readBoolean()));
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
            if(mine || shared)pins.add(new Pin(pos,m.name,m.end,mine,shared,m.color,m.shape,false));
        });
        pins.sort(Comparator.comparingDouble((Pin pin)->origin.distSqr(pin.pos)).thenComparing(Pin::pos));
        return new Chart(List.copyOf(pins.subList(0,Math.min(VISIBLE,pins.size()))),pins.size()>VISIBLE);
    }
    static Chart map(net.minecraft.world.entity.player.Player p){
        var level=(ServerLevel)p.level();var data=Research.of(level);
        Chart chart=of(level).visible(p.getUUID(),p.blockPosition(),data.parties,level.getGameTime());
        if(level.dimension()!=net.minecraft.world.level.Level.OVERWORLD && level.dimension()!=Expedition.VALLEY)return chart;
        var door=data.portals.door(p.getUUID(),level.dimension()==Expedition.VALLEY);
        if(door==null)return chart;
        var pins=new ArrayList<>(chart.pins);
        pins.addFirst(new Pin(door.base().above(),level.dimension()==Expedition.VALLEY?"返回主世界":"百工之门",0,true,false,2,0,true));
        return new Chart(List.copyOf(pins.subList(0,Math.min(pins.size(),VISIBLE))),chart.truncated || pins.size()>VISIBLE);
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider reg){
        ListTag list=new ListTag();
        marks.forEach((pos,m)->{
            CompoundTag row=new CompoundTag();
            row.putLong("pos",pos.asLong());row.putUUID("owner",m.owner);
            if(m.sharedWith!=null)row.putUUID("host",m.sharedWith);
            row.putInt("color",m.color);row.putInt("shape",m.shape);row.putString("name",m.name);row.putLong("end",m.end);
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
                row.hasUUID("host")?row.getUUID("host"):null,row.getString("name"),row.getLong("end"),Math.clamp(row.getInt("color"),0,COLORS.length-1),Math.clamp(row.getInt("shape"),0,SHAPES.length-1)));
        }
        return atlas;
    }
}
