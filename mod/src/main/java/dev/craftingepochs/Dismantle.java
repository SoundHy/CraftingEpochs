package dev.craftingepochs;

import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

final class Dismantle {
    private record Request(BlockPos pos,BlockState state,net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,long until){}
    private static final WeakHashMap<Player,Request> requests=new WeakHashMap<>();
    static InteractionResult use(UseOnContext ctx){
        Player p=ctx.getPlayer();
        var level=ctx.getLevel();
        var pos=ctx.getClickedPos();
        var state=level.getBlockState(pos);
        if(p==null || ctx.getHand()!=InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
            || !(state.getBlock() instanceof Machine || state.getBlock() instanceof CraftStation || state.getBlock() instanceof SteamRig || state.getBlock() instanceof Cargo.Station))
            return InteractionResult.PASS;
        if(level instanceof ServerLevel server)attempt(server,pos,p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    static boolean attempt(ServerLevel level,BlockPos pos,Player p){
        var state=level.getBlockState(pos);
        var previous=requests.remove(p);
        if(!p.isShiftKeyDown() || !p.getMainHandItem().is(Epochs.WRENCH.get()) || p.level()!=level || p.isSpectator()
            || !p.mayBuild() || !p.canInteractWithBlock(pos,1) || !level.mayInteract(p,pos) || PumpProtection.center(level,pos)!=null
            || !(state.getBlock() instanceof Machine || state.getBlock() instanceof CraftStation || state.getBlock() instanceof SteamRig || state.getBlock() instanceof Cargo.Station))return false;
        var links=Research.of(level).portals;
        var owner=links.ownerAt(level,pos);
        if(owner!=null && !links.canDetach(level,p.getUUID(),pos)){
            p.displayClientMessage(Component.literal("只有门主能拆下门顶的锅炉"),true);
            return false;
        }
        if(previous==null || previous.dimension!=level.dimension() || !previous.pos.equals(pos)
            || previous.state.getBlock()!=state.getBlock() || previous.until<level.getGameTime()){
            requests.put(p,new Request(pos.immutable(),state,level.dimension(),level.getGameTime()+80));
            p.displayClientMessage(Component.literal("4 秒内再按一次 Shift + 右键，拆下这台设备"),true);
            return false;
        }
        // Honour other mods' break protection without bypassing our gate lock for ordinary mining.
        var event=new BlockEvent.BreakEvent(level,pos,state,p);
        PortalLinks.authorizedBreak=event;
        try{if(NeoForge.EVENT_BUS.post(event).isCanceled())return false;}
        finally{PortalLinks.authorizedBreak=null;}
        if(level.getBlockState(pos)!=state || !level.destroyBlock(pos,true,p))return false;
        if(owner!=null)links.detach(level,owner);
        p.getMainHandItem().hurtAndBreak(1,p,EquipmentSlot.MAINHAND);
        p.displayClientMessage(Component.literal(owner==null?"设备已拆下":"已关闭传送门，换个位置点火不用再交核心"),true);
        return true;
    }
}
