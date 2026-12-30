package dev.craftingepochs;

import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Each player owns a persistent pair. Charge tickets only while generating or travelling. */
final class Expedition {
    static final ResourceKey<Level> VALLEY=ResourceKey.create(Registries.DIMENSION,
        ResourceLocation.fromNamespaceAndPath(Epochs.ID,"steam_valley"));
    private static final String HOME="craftingepochs_return";
    private static final int[][] SEARCH={{0,0},{128,0},{0,128},{-128,0},{0,-128}};
    static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("ce_return").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            if(p.level().dimension()!=VALLEY){
                p.displayClientMessage(Component.literal("仅在蒸汽河谷可用"),false);
                return 0;
            }
            return travel(p)?1:0;
        }));
    }
    static boolean safe(ServerLevel level,BlockPos feet){
        if(level.isOutsideBuildHeight(feet.below())||level.isOutsideBuildHeight(feet.above())
            ||!level.getWorldBorder().isWithinBounds(feet))return false;
        var floor=level.getBlockState(feet.below());
        if(!floor.isCollisionShapeFullBlock(level,feet.below()) || !floor.getFluidState().isEmpty()
            ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.POWDER_SNOW)||floor.is(BlockTags.LEAVES)
            ||floor.is(Blocks.CACTUS)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE))return false;
        return level.isEmptyBlock(feet)&&level.isEmptyBlock(feet.above());
    }

    // A short ticket queues generation. Never synchronously generate terrain in a menu handler.
    private static final TicketType<UUID> TRANSIT=TicketType.create("craftingepochs_transit",UUID::compareTo,620);
    private static final Map<ServerPlayer,Trip> pending=new HashMap<>();
    private static final Map<UUID,Preparation> preparing=new HashMap<>();
    private static final class Preparation {
        final ServerLevel target;
        final ChunkPos origin;
        final UUID id;
        ChunkPos ticket;
        int index,age;
        Preparation(ServerLevel target,UUID id,BlockPos base){this.target=target;this.id=id;origin=new ChunkPos(base);}
        void release(){
            if(ticket!=null)target.getChunkSource().removeRegionTicket(TRANSIT,ticket,1,id);
            ticket=null;
        }
        boolean tick(){
            var links=Research.of(target).portals;
            if(++age>=600 || links.door(id,true)!=null || links.door(id,false)==null)return true;
            if(ticket!=null){
                if(target.getChunkSource().getChunkNow(ticket.x,ticket.z)==null)return false;
                if(links.placeValley(target,id,ticket))return true;
                release();
            }
            // Search successive square rings, leaving a whole chunk between stations.
            while(index<289){
                int n=index++,r=(int)Math.ceil((Math.sqrt(n+1)-1)/2);
                int k=n-(2*r-1)*(2*r-1);
                int x=r==0?0:k<2*r?k-r:k<4*r?r:k<6*r?5*r-k:-r;
                int z=r==0?0:k<2*r?-r:k<4*r?k-3*r:k<6*r?r:7*r-k;
                var next=new ChunkPos(origin.x+x*2,origin.z+z*2);
                if(!links.spaced(next)||!target.getWorldBorder().isWithinBounds(next.getMiddleBlockPosition(64)))continue;
                ticket=next;
                target.getChunkSource().addRegionTicket(TRANSIT,ticket,1,id);
                return false;
            }
            return true;
        }
    }
    static void prepare(ServerLevel level,UUID id,BlockPos base){
        ServerLevel target=level.getServer().getLevel(VALLEY);
        if(target!=null && Research.of(level).portals.door(id,true)==null)
            preparing.computeIfAbsent(id,key->new Preparation(target,id,base));
    }
    static void enter(ServerPlayer p,BlockPos pos){
        if(pending.containsKey(p))return;
        var level=p.serverLevel();
        if(!p.getUUID().equals(Research.of(level).portals.ownerAt(level,pos))){
            p.displayClientMessage(Component.literal("这是别人的传送门"),true);
            p.setPortalCooldown(30);return;
        }
        travel(p);
    }
    private static final class Trip {
        final ServerLevel from,to;
        final BlockPos original;
        final boolean returning,emergency;
        ChunkPos ticket;
        int age,index;
        Trip(ServerPlayer p,ServerLevel to,boolean back){
            this.from=p.serverLevel();this.to=to;this.original=p.blockPosition();this.returning=back;
            emergency=back && !p.getUUID().equals(Research.of(from).portals.ownerAt(from,original));
        }
        void release(ServerPlayer p){
            if(ticket!=null)to.getChunkSource().removeRegionTicket(TRANSIT,ticket,2,p.getUUID());
            ticket=null;
        }
        boolean advance(ServerPlayer p){
            if(p.isRemoved()||p.serverLevel()!=from||!p.isAlive()||p.hasDisconnected())return true;
            var links=Research.of(from).portals;
            var source=links.door(p.getUUID(),returning);
            if(++age>600||incompatible(p)||!p.containerMenu.getCarried().isEmpty()||
                !emergency && (source==null||!source.interior(original)||original.distSqr(p.blockPosition())>16||!Gate.active(from,source))){
                deny(p,"传送取消，请在门里停留片刻");return true;
            }
            var dest=links.door(p.getUUID(),!returning);
            if(!returning && dest==null){
                if(preparing.containsKey(p.getUUID()))return false;
                deny(p,"没能建好河谷出口，请稍后再试");return true;
            }
            // /ce_return remains a rescue route for legacy saves and obstructed exits.
            boolean fallback=returning && (dest==null || emergency);
            if(index>=SEARCH.length*2){deny(p,"出口被堵住了，请先清理门前的方块");return true;}
            BlockPos target=fallback?(index<SEARCH.length?homeAnchor(to,p):to.getSharedSpawnPos()):dest.base();
            if(fallback){var delta=SEARCH[index%SEARCH.length];target=target.offset(delta[0],0,delta[1]);}
            if(!to.getWorldBorder().isWithinBounds(target)){release(p);index++;return false;}
            if(ticket==null){
                ticket=new ChunkPos(target);
                to.getChunkSource().addRegionTicket(TRANSIT,ticket,2,p.getUUID());
                return false;
            }
            if(to.getChunkSource().getChunkNow(ticket.x,ticket.z)==null)return false;
            BlockPos feet=null;
            if(fallback){
                feet=landing(to,target,index==0);
                if(feet==null){release(p);index++;return false;}
            }else{
                if(!Gate.active(to,dest))return false;
                for(int side:new int[]{1,-1,2,-2}){
                    var exit=dest.exit(side);
                    if(!to.hasChunkAt(exit))continue;
                    if(safe(to,exit)){feet=exit;break;}
                    if(safe(to,exit.below())){feet=exit.below();break;}
                }
                if(feet==null){
                    deny(p,"出口被堵住了，请清理门前的方块");
                    p.setPortalCooldown(40);
                    return true;
                }
            }
            cross(p,to,feet,original,returning);
            return true;
        }
    }
    static void tick(ServerTickEvent.Post event){
        for(var task:List.copyOf(preparing.values()))if(task.target.getServer()==event.getServer() && task.tick()){
            task.release();preparing.remove(task.id);
        }
        if(pending.isEmpty())return;
        for(var p:List.copyOf(pending.keySet())){

            Trip trip=pending.get(p);
            if(trip.from.getServer()!=event.getServer())continue;
            if(trip.advance(p)){
                trip.release(p);
                pending.remove(p);
            }
        }
    }
    static void stopped(ServerStoppedEvent event){
        preparing.values().removeIf(task->task.target.getServer()==event.getServer());
        pending.entrySet().removeIf(entry->entry.getValue().from.getServer()==event.getServer());
    }
    static BlockPos landing(ServerLevel level,BlockPos target,boolean exact){
        var chunk=level.getChunkSource().getChunkNow(target.getX()>>4,target.getZ()>>4);
        if(chunk==null)return null;
        if(exact && safe(level,target))return target;
        int x0=target.getX()&~15,z0=target.getZ()&~15;
        BlockPos best=null;
        double distance=Double.MAX_VALUE;
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x&15,z&15)+1;
            var feet=new BlockPos(x,y,z);
            double d=feet.distSqr(target);
            if(d<distance && safe(level,feet)){
                best=feet;
                distance=d;
            }
        }
        return best;
    }
    static BlockPos homeAnchor(ServerLevel home,Player p){
        var tags=p.getPersistentData();
        return tags.contains(HOME,net.minecraft.nbt.Tag.TAG_LONG)?
            BlockPos.of(tags.getLong(HOME)):home.getSharedSpawnPos();
    }
    static boolean canDepart(ServerLevel level,BlockPos feet,UUID owner){
        var home=Research.of(level).portals.door(owner,false);
        return level.dimension()==Level.OVERWORLD && home!=null && home.interior(feet) && Gate.active(level,home);
    }
    private static boolean deny(Player p,String msg){
        p.displayClientMessage(Component.literal(msg),false);
        return false;
    }
    private static boolean incompatible(ServerPlayer p){
        return !p.isAlive()||p.isSpectator()||p.isPassenger()||p.isVehicle()||p.isSleeping();
    }
    static boolean travel(ServerPlayer p){
        if(pending.containsKey(p))return deny(p,"正在准备落点，请稍候");
        ServerLevel from=p.serverLevel();
        boolean back=from.dimension()==VALLEY;
        if(!back && from.dimension()!=Level.OVERWORLD)return deny(p,"出发须在主世界百工之门");
        if(incompatible(p))
            return deny(p,"请先离开载具并站稳");
        if(!p.containerMenu.getCarried().isEmpty())return deny(p,"先放下光标上的物品");
        var original=p.blockPosition();
        if(!back){
            var home=Research.of(from).portals.door(p.getUUID(),false);
            if(!canDepart(from,original,p.getUUID()))return deny(p,"请走进自己的百工之门");
            prepare(from,p.getUUID(),home.base());
        }
        ServerLevel to=back?from.getServer().overworld():from.getServer().getLevel(VALLEY);
        if(to==null)return deny(p,"蒸汽河谷未加载，请检查维度数据后重试");
        pending.put(p,new Trip(p,to,back));
        p.closeContainer();
        p.displayClientMessage(Component.literal(back?"正在寻找主世界落点":"正在寻找河谷落点 · 请留在门边"),true);
        return true;
    }
    private static boolean cross(ServerPlayer p,ServerLevel to,BlockPos target,BlockPos original,boolean back){
        p.closeContainer();
        var transition=new DimensionTransition(to,target.getBottomCenter(),Vec3.ZERO,p.getYRot(),0,
            DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET));
        if(p.changeDimension(transition)==null || p.level()!=to)return deny(p,"传送被取消，请重试");
        p.setPortalCooldown(30);
        p.fallDistance=0;
        p.setDeltaMovement(Vec3.ZERO);
        if(back)p.getPersistentData().remove(HOME);
        else p.getPersistentData().putLong(HOME,original.asLong());
        p.displayClientMessage(Component.literal(back?"已回主世界 · "+target.toShortString():
            "蒸汽河谷 · 走进传送门返回，遇险可输入 /ce_return"),false);
        return true;
    }
}
