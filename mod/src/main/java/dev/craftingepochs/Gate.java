package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
        STONE("石砖"), POST("原木"), OPEN("空气"), BEAM("木板"), BOILER("已试压的空锅炉");
        final String label;
        Part(String label){this.label=label;}
        boolean matches(BlockState s) {
            return switch(this) {
                case STONE -> s.is(Blocks.STONE_BRICKS);
                case POST -> s.is(BlockTags.LOGS);
                case OPEN -> s.isAir() || s.is(Epochs.PORTAL.get());
                case BEAM -> s.is(BlockTags.PLANKS);
                case BOILER -> s.is(Epochs.RIG.get()) && s.getValue(SteamRig.STEP)==0 && s.getValue(SteamRig.TESTED);
            };
        }
    }
    static Part part(int x,int y) {
        if(y==0) return Part.STONE;
        if(y==4) return x==0?Part.BOILER:Part.BEAM;
        return Math.abs(x)==2?Part.POST:Part.OPEN;
    }
    record Check(BlockPos centre, int errors, int mismatch, String message) {}

    static Check check(ServerLevel level, Workshop desk){
        Direction back=desk.getBlockState().getValue(Machine.FACE).getOpposite();
        BlockPos centre=desk.getBlockPos().relative(back,2);
        int errors=0, mismatch=0;
        String first="";
        for(int y=0;y<5;y++) for(int x=-2;x<=2;x++) {
            BlockPos pos=centre.relative(back.getClockWise(),x).above(y);
            if(level.isOutsideBuildHeight(pos))return new Check(centre,-1,-1,"门楼超出建造高度");
            if(!level.hasChunkAt(pos))return new Check(centre,-1,-1,"区块未加载，请靠近门楼再试");
            Part target=part(x,y);
            var state=level.getBlockState(pos);
            boolean correct=target.matches(state) || state.is(Epochs.FRAME_BLOCK.get()) &&
                state.getValue(PortalBlock.Frame.MATERIAL)==switch(target){case STONE->0;case POST->1;case BEAM->2;default->-1;};
            if(!correct)mismatch|=1<<(5*y+x+2);
            if(!correct && ++errors==1)
                first="第"+(y+1)+"层 "+pos.toShortString()+" 需"+target.label;
        }
        return new Check(centre,errors,mismatch,errors==0?"门楼结构完整":first+" · 共 "+errors+" 处");
    }

    static boolean active(ServerLevel level,PortalLinks.Door door){
        if(door==null)return false;
        for(int x=-2;x<=2;x++)for(int y=0;y<5;y++){
            var pos=door.at(x,y);
            if(!level.hasChunkAt(pos))return false;
            var s=level.getBlockState(pos);
            if(y==4&&x==0 && level.dimension()==Level.OVERWORLD){
                if(!Part.BOILER.matches(s))return false;
            }else if(!s.is(door.interior(pos)?Epochs.PORTAL.get():Epochs.FRAME_BLOCK.get()))return false;
        }
        return true;
    }
    static boolean grant(ServerLevel level,Player p){
        if(level.dimension()!=Level.OVERWORLD || p.isSpectator() || !p.isAlive())return false;
        var data=Research.of(level);
        boolean nearby=false;
        for(var id:data.parties.roster(p.getUUID())){
            var d=data.portals.door(id,false);
            if(d!=null && p.distanceToSqr(d.base().getCenter())<=32*32 && active(level,d)){nearby=true;break;}
        }
        if(!nearby)return false;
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
        var id=player.getUUID();
        var links=data.portals;
        var door=links.door(id,false);
        Check result=check(level,desk);
        if(!ignite)return result.errors()!=0?result.message():"门楼已搭好";
        if(door!=null)return door.base().equals(result.centre())?"这里已经点过火了":"请先用扳手拆下旧门的锅炉 "+door.base().above(4).toShortString();
        if(result.errors()!=0)return result.message();
        if(!links.paid(id) && (!team.learned(Plans.GATE)||!team.learned(Plans.MODULE)||!team.machined||
            !team.tested||!team.learned(Plans.STEAM)))return "先完成右侧的研究和试压";
        var d=new PortalLinks.Door(result.centre(),desk.getBlockState().getValue(Machine.FACE).getAxis()==Direction.Axis.X);
        if(!links.available(level,d))return "门楼与其他设施重叠，请换个位置";
        if(!destinationReady.getAsBoolean())return "暂时无法进入蒸汽河谷，已保留核心";
        if(!links.paid(id)&&!Plans.pay(player.getInventory(),new Plans.Cost[]{Plans.c(Epochs.CORE,1,"蒸汽核心")}))
            return "请带上 1 个蒸汽核心";
        links.ignite(level,id,d);
        team.gate=result.centre();
        data.setDirty();
        BlockPos p=team.gate.above(2);
        level.sendParticles(ParticleTypes.FIREWORK,p.getX()+.5,p.getY(),p.getZ()+.5,64,.65,1,.65,.1);
        return "门开了！走进门洞，前往蒸汽河谷";
    }
}
