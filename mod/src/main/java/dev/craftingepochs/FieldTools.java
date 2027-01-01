package dev.craftingepochs;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import static dev.craftingepochs.Epochs.*;
import static dev.craftingepochs.Plans.*;

/** Explicit portable recipes. Packet indices can never address the full machine catalogue. */
final class FieldTools {
    record Entry(Product plan,Cost patch,int points){}
    static final List<Entry> LIST=java.util.Arrays.stream(MAKE).map(FieldTools::entry)
        .filter(java.util.Objects::nonNull).toList();
    private static Entry entry(Product plan){
        var i=plan.result();
        if(plan.category()==Category.VANILLA){
            var item=i.asItem();
            if(item instanceof TieredItem tool){
                var material=plan.smithing()?plan.base()[1]:plan.base()[0];
                return new Entry(plan,new Cost(material.item(),material.tag(),1,material.label()),(tool.getTier().getUses()+2)/3);
            }
            if(i==Items.CARROT_ON_A_STICK || i==Items.WARPED_FUNGUS_ON_A_STICK || i==Items.FISHING_ROD
                    || i==Items.BOW || i==Items.CROSSBOW)return new Entry(plan,thread(1),Math.ceilDiv(item.getDefaultInstance().getMaxDamage(),2));
            if(i==Items.SHIELD)return new Entry(plan,unit(plan.base()[0]),112);
            if(i==Items.SHEARS)return new Entry(plan,iron(1),119);
            if(i==Items.BRUSH)return new Entry(plan,copper(1),32);
            return new Entry(plan,iron(1),80);
        }
        if(i==DAGGER || i==HAMMER || i==WRENCH)
            return new Entry(plan,iron(1),84);
        if(i==GLOVE)return new Entry(plan,leather(1),64);
        return null;
    }
    static String craft(Inventory bag,int known,int index,int mode){
        if(index<0 || index>=LIST.size())return "无此工具";
        Product plan=LIST.get(index).plan;
        if(!plan.available(known))return "请先研究"+TECH[plan.tech()];
        if(!plan.craft(bag,known,mode))return "请检查材料、背包空间和待升级工具，未扣料";
        return "已制作"+plan.name();
    }
    record Quote(String info,Cost cost,boolean ok){}
    private static Cost unit(Cost c){return new Cost(c.item(),c.tag(),1,c.label());}
    private static Quote price(ItemStack target,Inventory bag,Cost material,int points,int maxParts){
        int parts=Math.min(maxParts,Math.ceilDiv(target.getDamageValue(),points));
        var cost=new Cost(material.item(),material.tag(),parts,material.label());
        int have=cost.have(bag),max=target.getMaxDamage();
        return new Quote("耐久 "+(max-target.getDamageValue())+"/"+max+" · 修满需"+cost.label()+" ×"+parts+"（有"+have+"）",cost,have>=parts);
    }
    static Quote quote(ItemStack target,Inventory bag,int known){
        if(target.isEmpty())return new Quote("请把要修理的装备放入左侧槽位",null,false);
        if(!target.isDamageableItem())return new Quote("这件物品没有耐久",null,false);
        if(!target.isDamaged())return new Quote("耐久已满",null,false);
        for(var e:LIST)if(target.is(e.plan.result().asItem())){
            if(!e.plan.available(known))return new Quote("请先研究"+TECH[e.plan.tech()],null,false);
            int cap=e.plan.smithing()?1:e.plan.base()[0].count();
            if(e.patch.item()==Items.STRING)cap=2;
            return price(target,bag,e.patch,e.points,cap);
        }
        // Repair-only gear is deliberately excluded from portable manufacturing.
        for(var p:MAKE)if(p.category()==Category.EQUIPMENT && target.is(p.result().asItem())){
            if(!p.available(known))return new Quote("请先研究"+TECH[p.tech()],null,false);
            if(target.getItem() instanceof SwingHook)return price(target,bag,iron(1),64,3);
            var first=p.base()[0];
            return price(target,bag,unit(first),Math.ceilDiv(target.getMaxDamage(),3),Math.max(1,first.count()-1));
        }
        if(target.getItem() instanceof ArmorItem armor &&
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(armor).getNamespace().equals("minecraft")){
            var m=armor.getMaterial();
            Cost c=m.equals(ArmorMaterials.LEATHER)?leather(1):
                m.equals(ArmorMaterials.IRON)||m.equals(ArmorMaterials.CHAIN)?iron(1):
                m.equals(ArmorMaterials.GOLD)?c(Items.GOLD_INGOT,1,"金锭"):
                m.equals(ArmorMaterials.DIAMOND)?c(Items.DIAMOND,1,"钻石"):
                m.equals(ArmorMaterials.NETHERITE)?c(Items.NETHERITE_INGOT,1,"下界合金锭"):
                m.equals(ArmorMaterials.TURTLE)?c(Items.TURTLE_SCUTE,1,"海龟鳞甲"):null;
            if(c!=null)return price(target,bag,c,Math.ceilDiv(target.getMaxDamage(),3),m.equals(ArmorMaterials.NETHERITE)?1:3);
        }
        return new Quote("暂不支持修理这件物品",null,false);
    }
    static String repair(Inventory bag,int known,ItemStack target){
        var q=quote(target,bag,known);
        if(!q.ok())return q.info();
        if(!MaterialOrder.pay(bag,q.cost()))return "材料不足，未修理";
        target.setDamageValue(0);
        bag.setChanged();
        return "已修满"+target.getHoverName().getString();
    }
    static void rotate(Level level,BlockPos pos,BlockState s,Player p){
        if(PumpProtection.center(level,pos)!=null)return;
        if(p.isSpectator() || !p.mayBuild() || !level.mayInteract(p,pos))return;
        if(level.setBlockAndUpdate(pos,s.setValue(Machine.FACE,s.getValue(Machine.FACE).getClockWise()))){
            p.getMainHandItem().hurtAndBreak(1,p,EquipmentSlot.MAINHAND);
            p.displayClientMessage(Component.literal("已顺时针旋转 90°"),true);
        }
    }
    static final class Weapon extends SwordItem {
        final boolean dagger;
        Weapon(Properties props,boolean dagger){
            super(Tiers.IRON,props.attributes(SwordItem.createAttributes(Tiers.IRON,dagger?1:5,dagger?-1.5f:-3.1f)));
            this.dagger=dagger;
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flags){
            lines.add(Component.literal(dagger?"从背后直接命中造成双倍伤害":"直接命中时忽略一半护甲减伤"));
        }
    }
    static boolean behind(Vec3 facing,Vec3 delta){
        Vec3 flat=new Vec3(facing.x,0,facing.z);
        return flat.normalize().dot(new Vec3(delta.x,0,delta.z).normalize())<=-0.5;
    }
    static void onAttack(LivingIncomingDamageEvent event){
        var src=event.getSource();
        if(!src.is(DamageTypes.PLAYER_ATTACK) || !(src.getDirectEntity() instanceof Player p)
                || src.getEntity()!=p || p.level().isClientSide)return;
        var target=event.getEntity();
        var weapon=p.getMainHandItem();
        if(weapon.is(DAGGER.get()) && behind(target.getLookAngle(),p.position().subtract(target.position())))
            event.setAmount(event.getAmount()*2);
        if(weapon.is(HAMMER.get()))
            event.addReductionModifier(DamageContainer.Reduction.ARMOR,(container,reduced)->reduced*0.5f);
    }
}
