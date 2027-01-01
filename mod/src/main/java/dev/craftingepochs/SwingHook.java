package dev.craftingepochs;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.attachment.AttachmentType;

/** Transient rope. The server selects the surface and limits speed and winch travel. */
final class SwingHook extends Item {
    static final Supplier<AttachmentType<Rope>> LINE=TravelPack.TYPES.register("grapple",
        ()->AttachmentType.builder(Rope::new).build());
    final boolean reel;
    SwingHook(Properties props,boolean reel){super(props.durability(reel?256:192));this.reel=reel;}

    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal("对准 18 格内实心面按住右键"));
        lines.add(Component.literal("WASD 摆荡，松开右键沿惯性飞出"));
        if(reel)lines.add(Component.literal("滚轮上收下放 · 2 至 18 格"));
    }
    @Override public int getUseDuration(ItemStack stack,LivingEntity entity){return 72000;}
    @Override public UseAnim getUseAnimation(ItemStack stack){return UseAnim.NONE;}
    private static boolean valid(Player p){
        return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.isVehicle() &&
            !p.isSleeping() && !p.isFallFlying() && !p.getAbilities().flying;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand){
        var stack=p.getItemInHand(hand);
        if(!valid(p)||p.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(stack);
        var start=p.getEyePosition();
        var h=l.clip(new ClipContext(start,start.add(p.getLookAngle().scale(18)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(h.getType()!=HitResult.Type.BLOCK || start.distanceTo(h.getLocation())<2 ||
            !l.getBlockState(h.getBlockPos()).isFaceSturdy(l,h.getBlockPos(),h.getDirection())){
            if(!l.isClientSide)p.displayClientMessage(Component.literal("瞄准 2 至 18 格内的实心表面"),true);
            return InteractionResultHolder.fail(stack);
        }
        if(!l.isClientSide){
            stack.hurtAndBreak(1,p,hand==InteractionHand.MAIN_HAND?EquipmentSlot.MAINHAND:EquipmentSlot.OFFHAND);
            if(stack.isEmpty())return InteractionResultHolder.consume(stack);
        }
        var line=new Rope();
        line.dimension=l.dimension();
        line.block=h.getBlockPos().immutable();
        line.face=h.getDirection();
        line.anchor=h.getLocation().relative(h.getDirection(),.02);
        line.length=Math.max(2,start.distanceTo(line.anchor));
        line.previous=start;
        p.setData(LINE,line);
        p.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
    @Override public void onStopUsing(ItemStack stack,LivingEntity e,int left){
        if(e instanceof Player p && p.removeData(LINE)!=null)p.getCooldowns().addCooldown(this,6);
    }
    static final class Rope {
        ResourceKey<Level> dimension;
        BlockPos block;
        Direction face;
        Vec3 anchor,previous;
        double length;
        int forward,strafe;
        long lastInput=-100,lastReel=-100;

        void control(long now,int f,int s,int winding,boolean motor){
            if(f< -1||f>1||s< -1||s>1||winding< -1||winding>1)return;
            lastInput=now;
            forward=f;
            strafe=s;
            if(motor && winding!=0 && now-lastReel>=2){
                length=Math.clamp(length-.75*winding,2,18);
                lastReel=now;
            }
        }
    }
    static void input(Player p,int f,int s,int wind){
        var rope=p.getExistingDataOrNull(LINE);
        if(rope==null || !(p.getUseItem().getItem() instanceof SwingHook hook) || !valid(p))return;
        var now=p.level().getGameTime();
        rope.control(now,f,s,wind,hook.reel);
        if(wind!=0 && hook.reel && now==rope.lastReel)
            p.displayClientMessage(Component.literal("绳长 "+Math.round(rope.length*10)/10.0+" 格"),true);
    }

    // Project only the outward component off a taut rope. A slack rope cannot push.
    static Vec3 swing(Vec3 radial,double length,Vec3 velocity,Vec3 input){
        Vec3 v=velocity.scale(.985).add(0,-.08,0);
        Vec3 n=radial.normalize();
        Vec3 force=input.normalize().scale(.043);
        v=v.add(force.subtract(n.scale(force.dot(n))));
        Vec3 next=radial.add(v);
        double extra=next.length()-length;
        if(extra>0)v=v.subtract(next.normalize().scale(Math.min(extra,Math.max(0,v.dot(n))+.36)));
        return v.length()>1.35?v.normalize().scale(1.35):v;
    }
    @Override public void onUseTick(Level l,LivingEntity entity,ItemStack stack,int left){
        if(!(l instanceof ServerLevel server)||!(entity instanceof Player p))return;
        var rope=p.getExistingDataOrNull(LINE);
        if(rope==null || !valid(p) || rope.dimension!=l.dimension() || !l.hasChunkAt(rope.block)
                || !l.getBlockState(rope.block).isFaceSturdy(l,rope.block,rope.face)){
            p.stopUsingItem();return;
        }
        var eye=p.getEyePosition();
        var radial=eye.subtract(rope.anchor);
        if(radial.length()>21 || l.clip(new ClipContext(eye,rope.anchor,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
                .getType()!=HitResult.Type.MISS){
            p.stopUsingItem();return;
        }
        var input=l.getGameTime()-rope.lastInput>6?Vec3.ZERO:
            new Vec3(rope.strafe,0,rope.forward).yRot(-p.getYRot()*(float)Math.PI/180);
        var v=left==getUseDuration(stack,p)?p.getDeltaMovement():eye.subtract(rope.previous);
        rope.previous=eye;
        var motion=swing(radial,rope.length,v,input);
        if(radial.length()>=rope.length-.1 && radial.y<0 && motion.y>-.3)p.fallDistance=0;
        p.setDeltaMovement(motion);
        p.hurtMarked=true;
        if(left%3==0){
            int steps=(int)Math.ceil(radial.length());
            for(int i=0;i<steps;i++){
                var pt=rope.anchor.lerp(eye.add(0,-.3,0),(double)i/steps);
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK,pt.x,pt.y,pt.z,1,0,0,0,0);
            }
        }
    }
}
