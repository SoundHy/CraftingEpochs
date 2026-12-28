package dev.craftingepochs;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

/** A drink shares neither the lunch effect slot nor its duration. */
final class TrailDrink extends Item {
    private final boolean honey;
    TrailDrink(Properties props,boolean honey){
        super(props.stacksTo(16).food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1f).alwaysEdible().build()));
        this.honey=honey;
    }
    @Override public UseAnim getUseAnimation(ItemStack s){return UseAnim.DRINK;}
    @Override public ItemStack finishUsingItem(ItemStack stack,Level l,LivingEntity eater){
        ItemStack result=super.finishUsingItem(stack,l,eater);
        if(!l.isClientSide){
            eater.removeEffect(honey?TrailMeal.BERRY:TrailMeal.HONEY);
            eater.addEffect(new MobEffectInstance(honey?TrailMeal.HONEY:TrailMeal.BERRY,honey?600:1200,0,false,false,true));
        }
        if(eater instanceof Player p && p.hasInfiniteMaterials())return result;
        var empty=new ItemStack(Items.GLASS_BOTTLE);
        if(result.isEmpty())return empty;
        if(!l.isClientSide && eater instanceof Player p)p.getInventory().placeItemBackInInventory(empty);
        return result;
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal(honey?"蜂蜜茶 · 30 秒内每 5 秒恢复半颗心":"浆果饮 · 60 秒内游泳速度提高 25%"));
        lines.add(Component.literal("替换上一种饮品 · 保留主餐 · 饮后返还玻璃瓶"));
    }
}
