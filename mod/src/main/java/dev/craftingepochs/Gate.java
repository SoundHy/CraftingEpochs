package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Compact M3 gate. Coordinates refer to the bottom centre, two blocks behind the desk. */
final class Gate {
    enum Part {
        STONE("石砖"), POST("原木"), OPEN("空气"), BEAM("木板"), BOILER("熔炉");
        final String label;
        Part(String label){this.label=label;}
        boolean matches(BlockState s) {
            return switch(this) {
                case STONE -> s.is(Blocks.STONE_BRICKS);
                case POST -> s.is(BlockTags.LOGS);
                case OPEN -> s.isAir();
                case BEAM -> s.is(BlockTags.PLANKS);
                case BOILER -> s.is(Blocks.FURNACE);
            };
        }
    }
    static Part part(int x,int y) {
        if(y==0) return Part.STONE;
        if(y==4) return x==0?Part.BOILER:Part.BEAM;
        return Math.abs(x)==2?Part.POST:Part.OPEN;
    }
    record Check(BlockPos centre, int errors, String message) {}

    static Check check(ServerLevel level, Workshop desk, ServerPlayer viewer){
        Direction back=desk.getBlockState().getValue(Machine.FACE).getOpposite();
        BlockPos centre=desk.getBlockPos().relative(back,2);
        int errors=0;
        String first="";
        for(int y=0;y<5;y++) for(int x=-2;x<=2;x++) {
            BlockPos pos=centre.relative(back.getClockWise(),x).above(y);
            if(level.isOutsideBuildHeight(pos))return new Check(centre,-1,"门楼超出建造高度");
            if(!level.hasChunkAt(pos))return new Check(centre,-1,"区块未加载，请靠近门楼再试");
            Part target=part(x,y);
            boolean correct=target.matches(level.getBlockState(pos));
            if(!correct && ++errors==1)
                first="第"+(y+1)+"层 "+pos.toShortString()+" 需"+target.label;
            if(viewer!=null && (!correct || target!=Part.OPEN))
                level.sendParticles(viewer,correct?ParticleTypes.HAPPY_VILLAGER:ParticleTypes.FLAME,
                    false,pos.getX()+.5,pos.getY()+.55,pos.getZ()+.5,12,.31,.31,.31,0);
        }
        return new Check(centre,errors,errors==0?"门楼结构完整":first+" · 共 "+errors+" 处");
    }

    static String inspect(ServerLevel level, Workshop desk, Player player, boolean ignite) {
        if(level.dimension()!=Level.OVERWORLD) return "请在主世界建造百工之门";
        Research data=Research.of(level);
        Research.Team team=data.get(player.getUUID(),level.getGameTime());
        if(!team.learned(Plans.GATE) || !team.machined) return "请先完成精密加工并研究百工之门";
        Check result=check(level,desk,player instanceof ServerPlayer sp?sp:null);
        if(result.errors()!=0) return result.message();
        if(team.gate!=null)
            return team.gate.equals(result.centre())?"T1 · 百工之门正常，无需再次缴费":"T1 已解锁 · 原门楼 "+team.gate.toShortString();
        if(!ignite) return "门楼结构完整 · 研究蒸汽核心并携带模块点火";
        if(!data.parties.owns(player.getUUID()))return "请由队长装入核心点火";
        if(!team.learned(Plans.MODULE))return "请先研究蒸汽核心";
        if(!Plans.pay(player.getInventory(),new Plans.Cost[]{Plans.c(Epochs.CORE,1,"蒸汽核心")}))
            return "背包中需要 1 个蒸汽工业核心模块";
        team.gate=result.centre();
        data.setDirty();
        BlockPos p=team.gate.above(2);
        level.sendParticles(ParticleTypes.FIREWORK,p.getX()+.5,p.getY(),p.getZ()+.5,64,.65,1,.65,.1);
        return "百工之门点火成功 · 进入 T1 蒸汽时代";
    }
}
