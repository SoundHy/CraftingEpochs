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

/** Outbound permission belongs to the team. Return coordinates belong to the traveller. */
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
    private static final class Trip {
        final ServerLevel from,to;
        final BlockPos original,anchor;
        final boolean returning;
        ChunkPos ticket;
        int age,index;
        Trip(ServerPlayer p,ServerLevel to,boolean back){
            this.from=p.serverLevel();
            this.to=to;
            this.original=p.blockPosition();
            this.returning=back;
            this.anchor=back?homeAnchor(to,p):original;
        }
        void release(ServerPlayer p){
            if(ticket!=null)to.getChunkSource().removeRegionTicket(TRANSIT,ticket,1,p.getUUID());
            ticket=null;
        }
        boolean advance(ServerPlayer p){
            if(p.isRemoved() || p.serverLevel()!=from || !p.isAlive() || p.hasDisconnected())return true;
            if(++age>600 || incompatible(p) || !p.containerMenu.getCarried().isEmpty()){
                deny(p,"远征已取消或等待超时，请重新出发");
                return true;
            }
            if(!returning && !original.equals(p.blockPosition())){
                deny(p,"已离开门洞，取消传送");
                return true;
            }
            if(index>=SEARCH.length*(returning?2:1)){
                deny(p,"未找到安全落点，未传送。请清理目的地后重试");
                return true;
            }
            int[] offset=SEARCH[index%SEARCH.length];
            BlockPos base=index<SEARCH.length?anchor:to.getSharedSpawnPos();
            BlockPos target=base.offset(offset[0],0,offset[1]);
            if(!to.getWorldBorder().isWithinBounds(target)){release(p);index++;return false;}
            if(ticket==null){
                ticket=new ChunkPos(target);
                to.getChunkSource().addRegionTicket(TRANSIT,ticket,1,p.getUUID());
                return false;
            }
            var landing=landing(to,target,returning && index==0);
            if(landing==null){
                if(to.getChunkSource().getChunkNow(ticket.x,ticket.z)!=null){release(p);index++;}
                return false;
            }
            if(!returning && !canDepart(from,original,Research.of(from).get(p.getUUID(),from.getGameTime()))){
                deny(p,"门楼或团队已变更，取消传送");
                return true;
            }
            cross(p,to,landing,original,returning);
            return true;
        }
    }
    static void tick(ServerTickEvent.Post event){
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
    static boolean canDepart(ServerLevel level,BlockPos feet,Research.Team team){
        return team.gate!=null && team.gate.above().equals(feet) && Gate.active(level,team);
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
            var team=Research.of(from).get(p.getUUID(),from.getGameTime());
            if(!canDepart(from,original,team))return deny(p,"请检查门楼，并站在本队门洞底层中央");
        }
        ServerLevel to=back?from.getServer().overworld():from.getServer().getLevel(VALLEY);
        if(to==null)return deny(p,"蒸汽河谷未加载，请检查维度数据后重试");
        pending.put(p,new Trip(p,to,back));
        p.closeContainer();
        p.displayClientMessage(Component.literal(back?"正在寻找主世界落点":"正在寻找河谷落点 · 请留在门洞内"),true);
        return true;
    }
    private static boolean cross(ServerPlayer p,ServerLevel to,BlockPos target,BlockPos original,boolean back){
        p.closeContainer();
        var transition=new DimensionTransition(to,target.getBottomCenter(),Vec3.ZERO,p.getYRot(),0,
            DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET));
        if(p.changeDimension(transition)==null || p.level()!=to)return deny(p,"传送被取消，请重试");
        p.fallDistance=0;
        p.setDeltaMovement(Vec3.ZERO);
        if(back)p.getPersistentData().remove(HOME);
        else p.getPersistentData().putLong(HOME,original.asLong());
        p.displayClientMessage(Component.literal(back?"已回主世界 · "+target.toShortString():
            "蒸汽河谷 · 用便携终端返回，遗失终端可输入 /ce_return"),false);
        return true;
    }
}
