package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/** Optional agricultural wonder. One non-stacking harvest bonus shared by farmers on site. */
final class Terrace extends Block {
    Terrace(){super(Properties.of().strength(2).sound(SoundType.WOOD).lightLevel(s->8));}
    static String problem(ServerLevel level,BlockPos pos){
        if(!level.hasChunksAt(pos.offset(-1,-1,-1),pos.offset(1,0,1)))return "等待台基区块加载";
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var part=pos.offset(x,-1,z);
            var state=level.getBlockState(part);
            if(x==0 && z==0){
                if(!state.is(Blocks.WATER) || !state.getFluidState().isSource())return part.toShortString()+" 中央需静水";
            }else if(x*z!=0){
                if(!state.is(Blocks.HAY_BLOCK))return part.toShortString()+" 四角需干草捆";
            }else if(!state.is(Epochs.TILES.get()))return part.toShortString()+" 四边中点需赤陶瓦";
        }
        return "";
    }
    static boolean bless(BlockPos pos,Player p){
        if(!p.isAlive() || p.isSpectator() || p.distanceToSqr(pos.getCenter())>16*16)return false;
        return p.addEffect(new MobEffectInstance(TrailMeal.HARVEST,140,0,true,false,true));
    }
    @Override protected void onPlace(BlockState s,Level l,BlockPos pos,BlockState old,boolean moved){
        if(!l.isClientSide && !old.is(this))l.scheduleTick(pos,this,1);
    }
    @Override protected void tick(BlockState state,ServerLevel l,BlockPos pos,RandomSource rng){
        if(problem(l,pos).isEmpty()){
            for(var p:l.getEntitiesOfClass(Player.class,new AABB(pos).inflate(16)))bless(pos,p);
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER,pos.getX()+.5,pos.getY()+1.1,pos.getZ()+.5,8,.4,.15,.4,0);
        }
        l.scheduleTick(pos,this,100);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
        if(l instanceof ServerLevel server){
            var issue=problem(server,pos);
            if(issue.isEmpty())bless(pos,p);
            p.displayClientMessage(Component.literal(issue.isEmpty()?"万谷梯田 · 16 格内手套收获额外产出 1 份":"台下 3×3 · "+issue),false);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
