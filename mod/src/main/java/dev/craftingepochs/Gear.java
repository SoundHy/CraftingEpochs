package dev.craftingepochs;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import static dev.craftingepochs.Epochs.*;

/** Matched chest and boots leave the head and leggings slots available for professions. */
final class Gear extends ArmorItem {
    enum Role {
        HUNTER("猎人","吸引牲畜，遇袭时附近牲畜反击近身怪物"),
        RANGER("游侠","弓弩箭矢直接命中伤害 +25%"),
        KNIGHT("骑士","击退减半，持盾格挡时免击退"),
        RUNNER("轻装","移动速度 +12%，减免 4 格摔落距离"),
        MINER("矿工","暗处获得 12 秒夜视，佩戴时自动刷新"),
        BUILDER("建筑","方块交互距离增加 2 格");
        final String name,hint;
        Role(String name,String hint){this.name=name;this.hint=hint;}
    }
    final Role role;
    Gear(Properties props,Role role,Type type){
        super(role==Role.KNIGHT||role==Role.MINER?ArmorMaterials.IRON:ArmorMaterials.LEATHER,type,
              props.durability(type.getDurability(role==Role.KNIGHT||role==Role.MINER?15:9)));
        this.role=role;
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal(role==Role.MINER||role==Role.BUILDER?"职业装备 · 单件生效":role.name+" · 胸甲与靴子同时装备生效"));
        lines.add(Component.literal(role.hint));
    }
    static Role suit(Player p){
        var top=p.getItemBySlot(EquipmentSlot.CHEST).getItem();
        var boots=p.getItemBySlot(EquipmentSlot.FEET).getItem();
        return top instanceof Gear a && boots instanceof Gear b && a.role==b.role?a.role:null;
    }
    private static final ResourceLocation STRIDE=ResourceLocation.fromNamespaceAndPath(ID,"stride");
    private static final ResourceLocation REACH=ResourceLocation.fromNamespaceAndPath(ID,"reach");
    private static final String LAST="craftingepochs_last_defense";
    private static void apply(AttributeInstance attr,ResourceLocation id,boolean enabled,double value,AttributeModifier.Operation op){
        if(attr==null || attr.hasModifier(id)==enabled)return;
        if(enabled)attr.addTransientModifier(new AttributeModifier(id,value,op));
        else attr.removeModifier(id);
    }
    static void tickPlayer(PlayerTickEvent.Post event){
        Player p=event.getEntity();
        if(p.level() instanceof ServerLevel level && p.isAlive())update(p,level);
    }
    static void update(Player p,ServerLevel level){
        Role active=p.isSpectator()?null:suit(p);
        apply(p.getAttribute(Attributes.MOVEMENT_SPEED),STRIDE,active==Role.RUNNER,0.12,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        apply(p.getAttribute(Attributes.BLOCK_INTERACTION_RANGE),REACH,!p.isSpectator() && p.getItemBySlot(EquipmentSlot.LEGS).is(BELT.get()),2,AttributeModifier.Operation.ADD_VALUE);
        if(p.tickCount%20!=0 || p.isSpectator())return;
        if(p.getItemBySlot(EquipmentSlot.HEAD).is(LAMP.get()) && level.getMaxLocalRawBrightness(p.blockPosition())<=7){
            var current=p.getEffect(MobEffects.NIGHT_VISION);
            if(current==null || (!current.isInfiniteDuration() && current.getDuration()<230))
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,240,0,false,false,false));
        }
        if(active==Role.HUNTER && !p.isShiftKeyDown())
            for(var animal:herd(p,8))if(animal.distanceToSqr(p)>6)animal.getNavigation().moveTo(p,1.1);
    }
    private static List<Animal> herd(Player p,int radius){
        return p.level().getEntitiesOfClass(Animal.class,p.getBoundingBox().inflate(radius),
            a->(a instanceof Cow || a instanceof Sheep || a instanceof Pig || a instanceof Chicken)
                && !a.isBaby() && a.isAlive() && !a.isLeashed() && !a.isPassenger() && !a.isVehicle()
                && !a.isNoAi() && a.distanceToSqr(p)<=radius*radius && a.hasLineOfSight(p))
            .stream().sorted(Comparator.comparingDouble(p::distanceToSqr)).limit(3).toList();
    }
    static void defend(LivingDamageEvent.Post event){
        if(event.getNewDamage()<=0 || !(event.getEntity() instanceof Player p) || !(p.level() instanceof ServerLevel level)
            || !(event.getSource().getEntity() instanceof Monster enemy) || !enemy.isAlive()
            || p.distanceToSqr(enemy)>25 || p.isAlliedTo(enemy) || suit(p)!=Role.HUNTER)return;
        long tick=level.getGameTime();
        if(p.getPersistentData().getLong(LAST)>tick)return;
        int hits=0; Animal first=null;
        for(var animal:herd(p,6)){
            if(animal.distanceToSqr(enemy)>16 || !animal.hasLineOfSight(enemy))continue;
            animal.getNavigation().moveTo(enemy,1.4);
            animal.lookAt(enemy,45,45);
            if(first==null)first=animal;
            hits++;
        }
        if(first==null)return;
        p.getPersistentData().putLong(LAST,tick+60);
        // Combine the herd's response so invulnerability frames do not swallow subsequent hits.
        enemy.hurt(p.damageSources().mobAttack(first),hits*2);
    }
    static void arrows(LivingIncomingDamageEvent event){
        var src=event.getSource();
        if(src.getEntity() instanceof Player p && src.getDirectEntity() instanceof AbstractArrow
            && !(src.getDirectEntity() instanceof net.minecraft.world.entity.projectile.ThrownTrident)
            && suit(p)==Role.RANGER)event.setAmount(event.getAmount()*1.25f);
    }
    static void brace(LivingKnockBackEvent event){
        if(event.getEntity() instanceof Player p && suit(p)==Role.KNIGHT)
            event.setStrength(p.isBlocking()?0:event.getStrength()*0.5f);
    }
    static void land(LivingFallEvent event){
        if(event.getEntity() instanceof Player p && suit(p)==Role.RUNNER)
            event.setDistance(Math.max(0,event.getDistance()-4));
    }
}
