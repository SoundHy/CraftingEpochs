package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import static dev.craftingepochs.Epochs.*;

/** One physical pipe per test. The empty rig becomes the lintel of the gate. */
final class SteamRig extends Block {
    static final BooleanProperty TESTED=BooleanProperty.create("tested");
    static final int DONE=11;
    static final IntegerProperty STEP=IntegerProperty.create("step",0,DONE);

    SteamRig(){
        super(Properties.of().strength(2.5f).sound(SoundType.METAL).noOcclusion()
            .pushReaction(PushReaction.BLOCK).lightLevel(s->s.getValue(STEP)==DONE?10:0));
        registerDefaultState(stateDefinition.any().setValue(STEP,0).setValue(TESTED,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(STEP,TESTED);}

    @Override public void appendHoverText(ItemStack stack,net.minecraft.world.item.Item.TooltipContext ctx,
            java.util.List<Component> lines,net.minecraft.world.item.TooltipFlag flag){
        boolean rated=Boolean.TRUE.equals(stack.getOrDefault(DataComponents.BLOCK_STATE,BlockItemStateProperties.EMPTY).get(TESTED));
        lines.add(Component.literal(rated?"§a已试压 · 可安装在百工之门":"§6未试压 · 不能用来点火"));
        lines.add(Component.literal("下方点燃普通熔炉 · 侧面紧贴水源"));
        lines.add(Component.literal("铜管右键试压 10 秒 · 亮灯取件"));
        lines.add(Component.literal("完成后拆下空锅炉，装在门楼顶中央"));
    }
    static boolean hot(ServerLevel level,BlockPos pos){
        BlockState below=level.getBlockState(pos.below());
        return below.is(Blocks.FURNACE) && below.getValue(AbstractFurnaceBlock.LIT);
    }
    static boolean water(ServerLevel level,BlockPos pos){
        for(Direction d:Direction.Plane.HORIZONTAL){
            var neighbour=pos.relative(d);
            if(!level.hasChunkAt(neighbour))continue;
            var fluid=level.getFluidState(neighbour);
            if(fluid.is(FluidTags.WATER)&&fluid.isSource())return true;
        }
        return false;
    }
    private static String missing(ServerLevel level,BlockPos pos){
        if(!hot(level,pos))return "锅炉下方需要正在烧炼的普通熔炉";
        return water(level,pos)?"":"锅炉同高度侧面需要紧贴一格水源";
    }

    static String use(ServerLevel level,BlockPos pos,Player player){
        return use(level,pos,player,player.getMainHandItem());
    }
    static String use(ServerLevel level,BlockPos pos,Player player,ItemStack stack){
        var state=level.getBlockState(pos);
        if(!state.is(RIG.get()) || player.isSpectator())return "无法操作";
        if(Research.of(level).portals.ownerAt(level,pos)!=null)return "传送门正在运行，先用扳手拆下锅炉";
        int stage=state.getValue(STEP);
        var data=Research.of(level);
        var team=data.get(player.getUUID(),level.getGameTime());
        if(!team.learned(Plans.STEAM))return "请先研究蒸汽原理";
        if(stage==DONE){
            if(!level.setBlockAndUpdate(pos,state.setValue(STEP,0)))return "无法取出，请重试";
            player.getInventory().placeItemBackInInventory(new ItemStack(RATED.get()));
            team.tested=true;
            data.setDirty();
            return "取得耐压铜管 · 团队已通过蒸汽试验";
        }
        String issue=missing(level,pos);
        if(!issue.isEmpty())return issue+(stage>0?" · 试验已暂停":"");
        if(stage!=0)return "试压中 · 还需 "+(DONE-stage)+" 秒";
        if(!stack.is(PIPE.get()))return "主手持铜管右键装入 · 试压需 10 秒";
        if(!level.setBlockAndUpdate(pos,state.setValue(STEP,1)))return "装管失败";
        stack.shrink(1);
        level.scheduleTick(pos,RIG.get(),20);
        return "已装入铜管 · 保持供热供水，亮灯后右键取出";
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player player,BlockHitResult hit){
        if(l instanceof ServerLevel level){
            if(player.getMainHandItem().isEmpty() && (s.getValue(STEP)!=DONE || player.isShiftKeyDown()))
                PlantMenu.open(player,pos,PlantMenu.Kind.BOILER,null);
            else player.displayClientMessage(Component.literal(use(level,pos,player)),true);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        int stage=state.getValue(STEP);
        if(stage==0 || stage==DONE)return;
        if(missing(level,pos).isEmpty()){
            stage++;
            if(stage==DONE)state=state.setValue(TESTED,true);
            level.setBlockAndUpdate(pos,state.setValue(STEP,stage));
            level.sendParticles(ParticleTypes.CLOUD,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,3,.1,.08,.1,.025);
            if(stage==DONE)level.playSound(null,pos,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.55f,1.7f);
        }
        if(stage<DONE)level.scheduleTick(pos,this,20);
    }
    @Override protected void onRemove(BlockState s,Level level,BlockPos pos,BlockState next,boolean moved){
        int step=s.getValue(STEP);
        if(!next.is(this) && !level.isClientSide && step!=0)
            popResource(level,pos,new ItemStack(step==DONE?RATED.get():PIPE.get()));
        super.onRemove(s,level,pos,next,moved);
    }
}
