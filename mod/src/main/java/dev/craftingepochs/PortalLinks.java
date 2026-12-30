package dev.craftingepochs;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.level.BlockEvent;
import static dev.craftingepochs.Epochs.*;

/** Personal doors live outside the party archive. Keep the paid link when a player moves house. */
final class PortalLinks {
    record Door(BlockPos base,boolean sideways){
        BlockPos at(int x,int y){return base.offset(sideways?0:x,y,sideways?x:0);}
        boolean contains(BlockPos p){
            return p.getY()>=base.getY() && p.getY()<=base.getY()+4 &&
                Math.abs(p.getX()-base.getX())<=(sideways?0:2) && Math.abs(p.getZ()-base.getZ())<=(sideways?2:0);
        }
        boolean interior(BlockPos p){return contains(p)&&p.getY()>base.getY()&&p.getY()<base.getY()+4
            && Math.abs(p.getX()-base.getX())<2 && Math.abs(p.getZ()-base.getZ())<2;}
        BlockPos exit(int side){return base.above().relative(sideways?Direction.EAST:Direction.SOUTH,side);}
    }
    private static final class Link {
        Door home,valley;

        final Map<BlockPos,BlockState> originals=new HashMap<>();
    }
    private final Map<UUID,Link> links=new HashMap<>();
    private final Map<BlockPos,UUID> homes=new HashMap<>(),valleys=new HashMap<>();
    private final Runnable dirty;
    long revision;
    PortalLinks(Runnable dirty){this.dirty=dirty;}
    private void changed(){revision++;dirty.run();}
    void inherit(UUID id){
        links.computeIfAbsent(id,k->new Link());
    }
    boolean paid(UUID id){return links.containsKey(id);}
    Door door(UUID id,boolean back){
        var l=links.get(id);
        return l==null?null:back?l.valley:l.home;
    }
    UUID ownerAt(ServerLevel level,BlockPos pos){
        return level.dimension()==Level.OVERWORLD?homes.get(pos):level.dimension()==Expedition.VALLEY?valleys.get(pos):null;
    }
    boolean canDetach(ServerLevel level,UUID id,BlockPos pos){
        Door door=door(id,false);
        return level.dimension()==Level.OVERWORLD && door!=null && door.base.above(4).equals(pos);
    }
    static BlockEvent.BreakEvent authorizedBreak;
    static void broken(BlockEvent.BreakEvent event){
        if(event==authorizedBreak || !(event.getLevel() instanceof ServerLevel level))return;
        if(Research.of(level).portals.ownerAt(level,event.getPos())!=null){
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.literal(level.dimension()==Expedition.VALLEY?
                "河谷传送门不能拆除":"请门主用扳手潜行右键两次，拆下门顶锅炉"),true);
        }
    }
    private static void index(Map<BlockPos,UUID> entries,Door door,UUID id){
        if(door!=null)for(int x=-2;x<=2;x++)for(int y=0;y<5;y++)entries.put(door.at(x,y),id);
    }
    boolean available(ServerLevel level,Door door){
        for(int x=-2;x<=2;x++)for(int y=0;y<5;y++){
            var pos=door.at(x,y);
            if(homes.containsKey(pos)||!level.getWorldBorder().isWithinBounds(pos)||PumpProtection.center(level,pos)!=null
               ||level.getBlockEntity(pos)!=null)return false;
        }
        return true;
    }
    // Sealed posts cannot burn or be stripped. Save exact states, including log axes, for dismantling.
    private void build(ServerLevel level,Door door,Link l,boolean valley){
        for(int x=-2;x<=2;x++)for(int y=0;y<5;y++){
            var pos=door.at(x,y);
            if(!valley && y==4 && x==0)continue;
            boolean inside=door.interior(pos);
            if(!valley && !inside)l.originals.put(pos,level.getBlockState(pos));
            var state=inside?PORTAL.get().defaultBlockState().setValue(PortalBlock.SIDE,door.sideways):
                FRAME_BLOCK.get().defaultBlockState().setValue(PortalBlock.Frame.MATERIAL,y==0?0:y==4?2:1);
            level.setBlockAndUpdate(pos,state);
        }
    }
    void ignite(ServerLevel level,UUID owner,Door d){
        Link l=links.computeIfAbsent(owner,id->new Link());
        l.home=d;
        index(homes,d,owner);
        build(level,d,l,false);
        changed();
        Expedition.prepare(level,owner,d.base);
    }
    void detach(ServerLevel level,UUID owner){
        var link=links.get(owner);
        var door=link.home;
        for(int x=-2;x<=2;x++)for(int y=0;y<5;y++){
            var pos=door.at(x,y);
            homes.remove(pos);
            var s=level.getBlockState(pos);
            if(s.is(PORTAL.get()))level.removeBlock(pos,false);
            else if(s.is(FRAME_BLOCK.get()) && link.originals.containsKey(pos))level.setBlockAndUpdate(pos,link.originals.get(pos));
        }
        link.home=null;link.originals.clear();changed();
    }
    boolean spaced(ChunkPos c){
        for(var l:links.values())if(l.valley!=null){
            var other=new ChunkPos(l.valley.base);
            if(Math.abs(c.x-other.x)<2 && Math.abs(c.z-other.z)<2)return false;
        }
        return true;
    }
    // Called only after a ticket has loaded the entire destination chunk. Never replace terrain or builds.
    boolean placeValley(ServerLevel valley,UUID id,ChunkPos c){
        Link l=links.get(id);
        if(l==null||l.valley!=null||!spaced(c))return false;
        var chunk=valley.getChunkSource().getChunkNow(c.x,c.z);
        if(chunk==null)return false;
        int high=valley.getMinBuildHeight(),low=valley.getMaxBuildHeight();
        for(int x=6;x<=10;x++)for(int z=6;z<=10;z++){
            int h=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
            high=Math.max(high,h);low=Math.min(low,h);
        }
        if(high-low>3||high+5>=valley.getMaxBuildHeight()||low<=valley.getMinBuildHeight())return false;
        Door d=new Door(new BlockPos(c.getMiddleBlockX(),high+1,c.getMiddleBlockZ()),false);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=0;y<5;y++){
            var p=d.base.offset(x,y,z);
            if(!valley.getWorldBorder().isWithinBounds(p)||!valley.isEmptyBlock(p)||PumpProtection.center(valley,p)!=null)return false;
        }
        l.valley=d;
        index(valleys,d,id);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)if(z!=0)
            valley.setBlockAndUpdate(d.base.offset(x,0,z),Blocks.STONE_BRICKS.defaultBlockState());
        build(valley,d,l,true);
        changed();
        return true;
    }
    void save(CompoundTag root){
        var list=new ListTag();
        links.forEach((id,l)->{
            var n=new CompoundTag();n.putUUID("owner",id);
            if(l.home!=null){
                n.putLong("home",l.home.base.asLong());n.putBoolean("side",l.home.sideways);
                var parts=new ListTag();
                l.originals.forEach((pos,state)->{
                    var entry=new CompoundTag();entry.putLong("p",pos.asLong());entry.put("s",NbtUtils.writeBlockState(state));parts.add(entry);
                });
                n.put("parts",parts);
            }
            if(l.valley!=null)n.putLong("valley",l.valley.base.asLong());
            list.add(n);
        });
        root.put("doors",list);
    }
    void load(CompoundTag root,HolderLookup.Provider provider){
        for(var tag:root.getList("doors",Tag.TAG_COMPOUND)){
            var n=(CompoundTag)tag;
            var id=n.getUUID("owner");var l=new Link();
            if(n.contains("home")){
                l.home=new Door(BlockPos.of(n.getLong("home")),n.getBoolean("side"));
                for(var raw:n.getList("parts",Tag.TAG_COMPOUND)){
                    var e=(CompoundTag)raw;
                    l.originals.put(BlockPos.of(e.getLong("p")),NbtUtils.readBlockState(provider.lookupOrThrow(Registries.BLOCK),e.getCompound("s")));
                }
                index(homes,l.home,id);
            }
            if(n.contains("valley")){
                l.valley=new Door(BlockPos.of(n.getLong("valley")),false);
                index(valleys,l.valley,id);
            }
            links.put(id,l);
        }
    }
}
