package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Workshop gate. Coordinates refer to the bottom centre, two blocks behind the desk. */
final class Gate {
    enum Part {
        STONE("石砖"), POST("原木"), OPEN("空气"), BEAM("木板"), BOILER("空试验锅炉");
        final String label;
        Part(String label){this.label=label;}
        boolean matches(BlockState s) {
            return switch(this) {
                case STONE -> s.is(Blocks.STONE_BRICKS);
                case POST -> s.is(BlockTags.LOGS);
                case OPEN -> s.isAir();
                case BEAM -> s.is(BlockTags.PLANKS);
                case BOILER -> s.is(Epochs.RIG.get()) && s.getValue(SteamRig.STEP)==0;
            };
        }
    }
    static Part part(int x,int y) {
        if(y==0) return Part.STONE;
        if(y==4) return x==0?Part.BOILER:Part.BEAM;
        return Math.abs(x)==2?Part.POST:Part.OPEN;
    }
    record Check(BlockPos centre, int errors, int mismatch, String message) {}

    static Check check(ServerLevel level, Workshop desk, ServerPlayer viewer){
        return check(level,desk,viewer,false);
    }
    static Check check(ServerLevel level, Workshop desk, ServerPlayer viewer,boolean legacy){
        Direction back=desk.getBlockState().getValue(Machine.FACE).getOpposite();
        BlockPos centre=desk.getBlockPos().relative(back,2);
        return checkAt(level,centre,back,viewer,legacy);
    }
    private static Check checkAt(ServerLevel level,BlockPos centre,Direction back,ServerPlayer viewer,boolean legacy){
        int errors=0, mismatch=0;
        String first="";
        for(int y=0;y<5;y++) for(int x=-2;x<=2;x++) {
            BlockPos pos=centre.relative(back.getClockWise(),x).above(y);
            if(level.isOutsideBuildHeight(pos))return new Check(centre,-1,-1,"门楼超出建造高度");
            if(!level.hasChunkAt(pos))return new Check(centre,-1,-1,"区块未加载，请靠近门楼再试");
            Part target=part(x,y);
            var state=level.getBlockState(pos);
            boolean correct=target.matches(state) || (legacy && target==Part.BOILER && state.is(Blocks.FURNACE));
            if(!correct)mismatch|=1<<(5*y+x+2);
            if(!correct && ++errors==1)
                first="第"+(y+1)+"层 "+pos.toShortString()+" 需"+target.label;
            if(viewer!=null && (!correct || target!=Part.OPEN))
                level.sendParticles(viewer,correct?ParticleTypes.HAPPY_VILLAGER:ParticleTypes.FLAME,
                    false,pos.getX()+.5,pos.getY()+.55,pos.getZ()+.5,12,.31,.31,.31,0);
        }
        return new Check(centre,errors,mismatch,errors==0?"门楼结构完整":first+" · 共 "+errors+" 处");
    }

    static boolean active(ServerLevel level,Research.Team team){
        if(level.dimension()!=Level.OVERWORLD || team.gate==null)return false;
        // The footprint is symmetric. Earlier saves only stored the centre.
        return checkAt(level,team.gate,Direction.NORTH,null,team.legacyGate).errors()==0 ||
            checkAt(level,team.gate,Direction.EAST,null,team.legacyGate).errors()==0;
    }
    static boolean grant(ServerLevel level,Player p){
        if(level.dimension()!=Level.OVERWORLD || p.isSpectator() || !p.isAlive())return false;
        Research.Team team=Research.of(level).get(p.getUUID(),level.getGameTime());
        if(team.gate==null || p.distanceToSqr(team.gate.getCenter())>32*32 || !active(level,team))return false;
        var current=p.getEffect(MobEffects.DIG_SPEED);
        if(current!=null && (current.getAmplifier()>0 || current.isInfiniteDuration() || current.getDuration()>=100))return false;
        return p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED,100,0,true,false,true));
    }
    static void pulse(PlayerTickEvent.Post event){
        Player p=event.getEntity();
        if(p.level() instanceof ServerLevel level && p.tickCount%60==0)grant(level,p);
    }

    static String inspect(ServerLevel level, Workshop desk, Player player, boolean ignite) {
        return inspect(level,desk,player,ignite,()->level.getServer().getLevel(Expedition.VALLEY)!=null);
    }

    static String inspect(ServerLevel level,Workshop desk,Player player,boolean ignite,
                          java.util.function.BooleanSupplier destinationReady){
        if(level.dimension()!=Level.OVERWORLD) return "请在主世界建造百工之门";
        Research data=Research.of(level);
        Research.Team team=data.get(player.getUUID(),level.getGameTime());
        if(!ignite){
            var preview=check(level,desk,player instanceof ServerPlayer sp?sp:null,team.gate!=null && team.legacyGate);
            if(preview.errors()!=0)return preview.message();
            if(team.gate==null)return "结构完整 · 完成晋升清单后由队长点火";
            return team.gate.equals(preview.centre())?"门楼完好 · 32 格内团队急迫 I":"原门楼 "+team.gate.toShortString();
        }
        if(!team.learned(Plans.GATE) || !team.machined) return "请先完成精密加工并研究百工之门";
        if(team.gate==null && (!team.learned(Plans.STEAM)||!team.tested))return "请先研究蒸汽原理并在试验锅炉取出耐压铜管";
        Check result=check(level,desk,player instanceof ServerPlayer sp?sp:null,team.gate!=null && team.legacyGate);
        if(result.errors()!=0) return result.message();
        if(team.gate!=null)
            return team.gate.equals(result.centre())?"T1 · 门楼完好，32 格内团队急迫 I，免缴":"T1 已解锁 · 原门楼 "+team.gate.toShortString();
        if(!data.parties.owns(player.getUUID()))return "请由队长装入核心点火";
        if(!team.learned(Plans.MODULE))return "请先研究蒸汽核心";
        if(!destinationReady.getAsBoolean())return "蒸汽河谷未加载，模块已保留";
        if(!Plans.pay(player.getInventory(),new Plans.Cost[]{Plans.c(Epochs.CORE,1,"蒸汽核心")}))
            return "背包中需要 1 个蒸汽工业核心模块";
        team.gate=result.centre();
        data.setDirty();
        BlockPos p=team.gate.above(2);
        level.sendParticles(ParticleTypes.FIREWORK,p.getX()+.5,p.getY(),p.getZ()+.5,64,.65,1,.65,.1);
        return "百工之门点火成功 · T1 · 站门洞中央打开便携终端出发";
    }
}
