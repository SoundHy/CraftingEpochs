package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import static dev.craftingepochs.Epochs.*;

/** Four visible servings of a single kind. Only plain meal items fit the compact block state. */
final class MealTable extends Block {
    static final IntegerProperty TRAY=IntegerProperty.create("tray",0,16);
    private static final VoxelShape TABLE=Shapes.or(box(0,10,0,16,12,16),box(5,0,5,11,10,11),box(2,0,2,14,2,14));
    MealTable(){
        super(Properties.of().strength(1.5f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(TRAY,0));
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos pos,CollisionContext ctx){return TABLE;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(TRAY);}
    static Item kind(int n){
        return switch((n-1)/4){
            case 0 -> RATION.get();
            case 1 -> STEW.get();
            case 2 -> TEA.get();
            default -> JUICE.get();
        };
    }
    static int count(int n){return n==0?0:1+(n-1)%4;}
    static String serve(ServerLevel l,BlockPos pos,Player p){
        var s=l.getBlockState(pos);
        if(!s.is(TABLE_BLOCK.get()) || p.isSpectator() || !l.mayInteract(p,pos))return "无法操作";
        int n=s.getValue(TRAY);
        var stack=p.getMainHandItem();
        if(stack.isEmpty()){
            if(n==0)return "手持一种主餐或饮品摆盘 · 空手取一份";
            int slot=p.getInventory().getFreeSlot();
            if(slot<0)return "请先腾出一格";
            if(!l.setBlockAndUpdate(pos,s.setValue(TRAY,count(n)==1?0:n-1)))return "请重试";
            p.getInventory().setItem(slot,new ItemStack(kind(n)));
            p.getInventory().setChanged();
            return "已取一份 · 余 "+(count(n)-1);
        }
        if(count(n)==4)return "餐桌已满 · 空手取一份";
        int first=1;
        while(first<=16 && !stack.is(kind(first)))first+=4;
        if(first>16 || !stack.getComponentsPatch().isEmpty())return "请摆放未改名的主餐或饮品";
        if(n>0 && !stack.is(kind(n)))return "请先取完桌上餐点";
        if(!l.setBlockAndUpdate(pos,s.setValue(TRAY,n==0?first:n+1)))return "请重试";
        stack.consume(1,p);
        return "已摆放 "+(count(n)+1)+"/4 · 空手取一份";
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
        if(l instanceof ServerLevel server)p.displayClientMessage(Component.literal(serve(server,pos,p)),true);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected void onRemove(BlockState s,Level l,BlockPos pos,BlockState next,boolean moving){
        if(!next.is(this) && !l.isClientSide){
            int n=s.getValue(TRAY);
            for(int i=0;i<count(n);i++)popResource(l,pos,new ItemStack(kind(n)));
        }
        super.onRemove(s,l,pos,next,moving);
    }
}
