package dev.craftingepochs;

import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.*;

final class TrailMeal extends Item {
    static final DeferredRegister<MobEffect> EFFECTS=DeferredRegister.create(Registries.MOB_EFFECT,Epochs.ID);
    static final DeferredHolder<MobEffect,MobEffect> HARVEST=EFFECTS.register("harvest",()->
        new MobEffect(MobEffectCategory.BENEFICIAL,0xb4cf4b){});
    static final DeferredHolder<MobEffect,MobEffect> MINER=EFFECTS.register("miners_lunch",()->
        new MobEffect(MobEffectCategory.BENEFICIAL,0xd09c47){});
    static final DeferredHolder<MobEffect,MobEffect> HONEY=EFFECTS.register("honey_rest",()->
        new MobEffect(MobEffectCategory.BENEFICIAL,0xf2a539){
            @Override public boolean shouldApplyEffectTickThisTick(int duration,int amplifier){return duration%100==1;}
            @Override public boolean applyEffectTick(LivingEntity eater,int amplifier){
                if(!eater.level().isClientSide && eater.getHealth()<eater.getMaxHealth())eater.heal(1);
                return true;
            }
        });
    static final DeferredHolder<MobEffect,MobEffect> BERRY=EFFECTS.register("berry_swim",()->
        new MobEffect(MobEffectCategory.BENEFICIAL,0xd75b74){}.addAttributeModifier(
            net.neoforged.neoforge.common.NeoForgeMod.SWIM_SPEED,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Epochs.ID,"berry_swim"),0.25,
            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    private static final String DISTANCE="craftingepochs_last_sprint_cm";
    static final DeferredHolder<MobEffect,MobEffect> TRAIL=EFFECTS.register("trail_lunch",()->
        new MobEffect(MobEffectCategory.BENEFICIAL,0x67a578){
            @Override public boolean shouldApplyEffectTickThisTick(int duration,int amplifier){return true;}
            @Override public boolean applyEffectTick(LivingEntity entity,int amplifier){
                if(entity instanceof ServerPlayer p && !p.getAbilities().invulnerable){
                    int current=p.getStats().getValue(Stats.CUSTOM,Stats.SPRINT_ONE_CM);
                    int previous=p.getPersistentData().getInt(DISTANCE);
                    if(current!=previous){
                        refund(p,current-previous);
                        p.getPersistentData().putInt(DISTANCE,current);
                    }
                }
                return true;
            }
        });
    static void refund(Player p,int cm){
        // Vanilla charges 0.1 exhaustion per metre. Bound discontinuities after a stats reset.
        if(cm<=0 || cm>1000)return;
        var food=p.getFoodData();
        food.setExhaustion(Math.max(0,food.getExhaustionLevel()-cm*0.0005f));
    }
    static void onMining(PlayerEvent.BreakSpeed event){
        if(event.getState().is(BlockTags.MINEABLE_WITH_PICKAXE) && event.getEntity().hasEffect(MINER))
            event.setNewSpeed(event.getNewSpeed()*1.25f);
    }
    private final boolean stew;
    TrailMeal(Properties props,boolean stew){
        super(props.stacksTo(stew?1:32).food(new FoodProperties.Builder().nutrition(stew?10:6)
            .saturationModifier(stew?0.8f:0.6f).build()));
        this.stew=stew;
    }
    @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity eater){
        ItemStack result=super.finishUsingItem(stack,level,eater);
        if(!level.isClientSide){
            eater.removeEffect(stew?TRAIL:MINER);
            if(!stew && eater instanceof ServerPlayer p)
                p.getPersistentData().putInt(DISTANCE,p.getStats().getValue(Stats.CUSTOM,Stats.SPRINT_ONE_CM));
            eater.addEffect(new MobEffectInstance(stew?MINER:TRAIL,20*180,0,false,false,true));
        }
        return stew && result.isEmpty()?new ItemStack(Epochs.POT.get()):result;
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal(stew?"镐类方块挖掘速度 +25% · 吃完返还陶锅":"地面疾跑消耗约减半"));
        lines.add(Component.literal("主餐 · 3 分钟 · 替换上一份主餐效果"));
    }
}
