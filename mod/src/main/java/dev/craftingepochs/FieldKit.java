package dev.craftingepochs;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import static dev.craftingepochs.Epochs.*;

final class FieldKit extends Item {
    enum Kind{HOOK,THERMAL,RECALL}
    final Kind kind;
    FieldKit(Properties props,Kind kind,int uses){super(props.durability(uses));this.kind=kind;}
    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal(switch(kind){
            case HOOK -> "瞄准 18 格内实心方块右键牵引 · 留意落差";
            case THERMAL -> "副手持有 · 火焰伤害降低一半，每次消耗 1 耐久";
            case RECALL -> "潜行右键记录脚下 · 右键回到同维度已加载的锚点";
        }));
        var mark=stack.get(DataComponents.LODESTONE_TRACKER);
        if(mark!=null)mark.target().ifPresent(t->lines.add(Component.literal(t.dimension().location()+" · "+t.pos().toShortString())));
    }
    static void insulate(LivingIncomingDamageEvent e){
        if(e.getEntity() instanceof Player p && !p.level().isClientSide && e.getSource().is(DamageTypeTags.IS_FIRE)
            && e.getAmount()>0 && p.getOffhandItem().is(THERMAL.get())){
            e.setAmount(e.getAmount()/2);
            p.getOffhandItem().hurtAndBreak(1,p,EquipmentSlot.OFFHAND);
        }
    }
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player p,InteractionHand hand){
        var stack=p.getItemInHand(hand);
        if(kind==Kind.THERMAL)return InteractionResultHolder.pass(stack);
        if(world instanceof ServerLevel l){
            if(!p.isAlive() || p.isPassenger() || p.isVehicle() || p.isSleeping() || p.isSpectator()
                || p.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(stack);
            String problem=kind==Kind.HOOK?pull(l,p):recall(l,p,stack);
            if(problem!=null)p.displayClientMessage(Component.literal(problem),true);
            else {
                stack.hurtAndBreak(1,p,hand==InteractionHand.MAIN_HAND?EquipmentSlot.MAINHAND:EquipmentSlot.OFFHAND);
                p.getCooldowns().addCooldown(this,kind==Kind.HOOK?35:200);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
    }
    static String pull(ServerLevel l,Player p){
        var start=p.getEyePosition();
        var hit=l.clip(new ClipContext(start,start.add(p.getLookAngle().scale(18)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        var pos=hit.getBlockPos();
        if(hit.getType()!=HitResult.Type.BLOCK || !l.getBlockState(pos).isFaceSturdy(l,pos,hit.getDirection()))
            return "18 格内没有可钩住的实心表面";
        var line=hit.getLocation().subtract(start);
        if(line.length()<2 || line.y<-2)return "目标太近或太低";
        for(int i=1;i<=18;i++){
            var point=start.add(line.scale(i/18.0));
            l.sendParticles(ParticleTypes.CRIT,point.x,point.y,point.z,1,0,0,0,0);
        }
        var direction=line.normalize();
        p.setDeltaMovement(direction.x*1.4,Math.min(1.22,.35+direction.y),direction.z*1.4);
        p.hurtMarked=true;
        return null;
    }
    static String recall(ServerLevel l,Player p,ItemStack stack){
        if(p.isShiftKeyDown()){
            var pos=p.blockPosition();
            if(!p.onGround() || !Expedition.safe(l,pos) || PumpProtection.center(l,pos)!=null)
                return "请站在遗迹外的安全实地";
            stack.set(DataComponents.LODESTONE_TRACKER,new LodestoneTracker(Optional.of(GlobalPos.of(l.dimension(),pos)),false));
            return "已记录回程点 · "+pos.toShortString();
        }
        var mark=stack.get(DataComponents.LODESTONE_TRACKER);
        if(mark==null || mark.target().isEmpty())return "先潜行右键记录当前位置";
        var target=mark.target().get();
        var pos=target.pos();
        if(target.dimension()!=l.dimension() || !l.hasChunkAt(pos) || !Expedition.safe(l,pos)
            || PumpProtection.center(l,pos)!=null)return "锚点异界、未加载或已被阻挡，未消耗耐久";
        if(pos.equals(p.blockPosition()))return "已经到达锚点";
        p.teleportTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        p.fallDistance=0;
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked=true;
        return null;
    }
}
