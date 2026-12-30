package dev.craftingepochs;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

final class HarvestGlove extends Item {
    HarvestGlove(Properties props){super(props);}
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal("右键成熟的小麦、胡萝卜、马铃薯或甜菜"));
        lines.add(Component.literal("收获并留一粒补种，每株消耗 1 耐久"));
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        var pos=ctx.getClickedPos();
        var level=ctx.getLevel();
        var state=level.getBlockState(pos);
        Player p=ctx.getPlayer();
        if(p==null || p.isSpectator() || !p.mayBuild() || !level.mayInteract(p,pos)
            || !(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state))return InteractionResult.PASS;
        Item seed=state.is(Blocks.WHEAT)?Items.WHEAT_SEEDS:state.is(Blocks.CARROTS)?Items.CARROT:
            state.is(Blocks.POTATOES)?Items.POTATO:state.is(Blocks.BEETROOTS)?Items.BEETROOT_SEEDS:null;
        if(seed==null)return InteractionResult.PASS;
        if(!(level instanceof ServerLevel server))return InteractionResult.SUCCESS;
        if(NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level,pos,state,p)).isCanceled()
            || level.getBlockState(pos)!=state)return InteractionResult.FAIL;
        var drops=Block.getDrops(state,server,pos,null,p,ctx.getItemInHand());
        var reserved=drops.stream().filter(s->s.is(seed)).findFirst();
        if(reserved.isEmpty()){
            p.displayClientMessage(Component.literal("本次掉落没有可留的种子，作物保留"),true);
            return InteractionResult.FAIL;
        }
        if(!level.setBlockAndUpdate(pos,crop.getStateForAge(0)))return InteractionResult.FAIL;
        reserved.get().shrink(1);
        for(var drop:drops)if(!drop.isEmpty())p.getInventory().placeItemBackInInventory(drop);
        if(p.hasEffect(TrailMeal.HARVEST)){
            Item cropItem=state.is(Blocks.WHEAT)?Items.WHEAT:state.is(Blocks.BEETROOTS)?Items.BEETROOT:seed;
            p.getInventory().placeItemBackInInventory(new ItemStack(cropItem));
        }
        ctx.getItemInHand().hurtAndBreak(1,p,ctx.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND?EquipmentSlot.MAINHAND:EquipmentSlot.OFFHAND);
        level.levelEvent(2001,pos,Block.getId(state));
        return InteractionResult.CONSUME;
    }
}
