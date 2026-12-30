package dev.craftingepochs;

import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class TrailMarker extends Block {
    private static final VoxelShape FLAG=Shapes.or(box(4,0,6,8,16,10),box(8,7,7,15,15,9));
    private static final VoxelShape FLAME=box(5,0,5,11,14,11);
    private final boolean torch;

    TrailMarker(boolean torch){
        super(Properties.of().strength(0.3f).sound(SoundType.WOOD).noCollission().noOcclusion()
            .pushReaction(PushReaction.DESTROY).lightLevel(s->torch?14:0));
        this.torch=torch;
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){
        return torch?FLAME:FLAG;
    }
    @Override protected boolean canSurvive(BlockState s,LevelReader l,BlockPos p){
        return canSupportCenter(l,p.below(),Direction.UP);
    }
    @Override protected BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor l,BlockPos p,BlockPos q){
        return d==Direction.DOWN && !s.canSurvive(l,p)?Blocks.AIR.defaultBlockState():s;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        if(c.getLevel() instanceof ServerLevel level && c.getPlayer()!=null
                && !TrailAtlas.of(level).room(c.getPlayer().getUUID(),level.getGameTime())){
            c.getPlayer().displayClientMessage(Component.literal("本维度路标已满 32 个 · 请先拆除旧标记"),true);
            return null;
        }
        return super.getStateForPlacement(c);
    }
    @Override public void setPlacedBy(Level l,BlockPos pos,BlockState s,LivingEntity placer,ItemStack stack){
        if(!(l instanceof ServerLevel level) || !(placer instanceof Player player))return;
        Component name=stack.get(DataComponents.CUSTOM_NAME);
        TrailAtlas.of(level).add(pos,player.getUUID(),name==null?"":name.getString(),
            torch?level.getGameTime()+TrailAtlas.LIFETIME:0);
        player.displayClientMessage(Component.literal((torch?"信号持续 10 分钟":"路标已登记")+(torch?" · 空手右键共享":" · 右键设置旗帜")),true);
    }
    @Override protected void onPlace(BlockState s,Level l,BlockPos p,BlockState old,boolean moved){
        if(torch && !l.isClientSide && !old.is(this))l.scheduleTick(p,this,20);
    }
    // After chunk unload the scheduled delay may pause. Always compare against absolute world time.
    @Override protected void tick(BlockState s,ServerLevel level,BlockPos pos,RandomSource random){
        if(!torch)return;
        long left=TrailAtlas.of(level).remaining(pos,level.getGameTime());
        if(left<=0)level.removeBlock(pos,false);
        else level.scheduleTick(pos,this,(int)Math.min(left,20));
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
        if(p.isSpectator())return InteractionResult.PASS;
        if(!torch){
            if(p instanceof net.minecraft.server.level.ServerPlayer sp){
                var server=sp.serverLevel();
                var pin=TrailAtlas.of(server).visible(p.getUUID(),pos,Research.of(server).parties,server.getGameTime())
                    .pins().stream().filter(v->v.mine()&&v.pos().equals(pos)).findFirst();
                if(pin.isPresent())FieldNetwork.Edit.open(sp,pin.get());
                else p.displayClientMessage(Component.literal("只能设置自己的旗帜"),true);
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        if(!p.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if(l instanceof ServerLevel level)
            p.displayClientMessage(Component.literal(TrailAtlas.of(level).toggle(pos,p.getUUID(),Research.of(level).parties,level.getGameTime())),true);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected void onRemove(BlockState s,Level l,BlockPos p,BlockState next,boolean moved){
        if(!next.is(this) && l instanceof ServerLevel level)TrailAtlas.of(level).remove(p);
        super.onRemove(s,l,p,next,moved);
    }
}
