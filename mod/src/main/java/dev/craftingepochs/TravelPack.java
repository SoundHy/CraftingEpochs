package dev.craftingepochs;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.*;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.*;

/** Sewing a pack increases personal capacity once per tier. No inventory lives in the kit. */
final class TravelPack extends Item {
    static final DeferredRegister<AttachmentType<?>> TYPES=DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES,Epochs.ID);
    static final Supplier<AttachmentType<Integer>> SIZE=TYPES.register("pack_size",()->
        AttachmentType.builder(()->0).serialize(Codec.intRange(0,54)).copyOnDeath()
            .sync((owner,viewer)->owner==viewer,ByteBufCodecs.VAR_INT).build());
    static final Supplier<AttachmentType<ItemContainerContents>> CONTENTS=TYPES.register("pack_contents",()->
        AttachmentType.builder(()->ItemContainerContents.EMPTY).serialize(ItemContainerContents.CODEC).copyOnDeath()
            .sync((owner,viewer)->owner==viewer,ItemContainerContents.STREAM_CODEC.map(value->value,TravelPack::materialSummary)).build());

    // Recipe previews only need item types and counts. Never send nested inventories or book data here.
    static ItemContainerContents materialSummary(ItemContainerContents contents){
        var summary=new java.util.ArrayList<ItemStack>();
        for(var stack:contents.nonEmptyItems()){
            if(!Plans.Cost.plainIngredient(stack))continue;
            summary.add(new ItemStack(stack.getItem(),stack.getCount()));
        }
        return ItemContainerContents.fromItems(summary);
    }
    static ItemContainerContents materials(Player p){
        if(!p.hasData(CONTENTS) || !p.hasData(SIZE))return ItemContainerContents.EMPTY;
        int size=p.getData(SIZE);
        return size==27 || size==54?p.getData(CONTENTS):ItemContainerContents.EMPTY;
    }

    TravelPack(Properties props){super(props);}
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        lines.add(Component.literal("潜行右键安装 · T0 27 格 / T1 54 格"));
        lines.add(Component.literal("制作、研究和维修可直接使用行囊材料"));
    }
    static String install(Player p,ItemStack kit){
        int size=p.getData(SIZE);
        if(!kit.is(Epochs.PACK.get()) || p.isSpectator() || !(p.level() instanceof ServerLevel level))return "无法安装";
        if(size>=54)return "个人行囊已满级";
        var team=Research.of(level).get(p.getUUID(),level.getServer().overworld().getGameTime());
        if(size==27 && team.gate==null)return "已有 27 格，进入 T1 后可再扩容一次";
        kit.consume(1,p);
        p.setData(SIZE,size+27);
        return "已扩至 "+(size+27)+" 格 · 用便携终端打开个人行囊";
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        ItemStack kit=p.getItemInHand(hand);
        if(!level.isClientSide){
            if(p.isShiftKeyDown())p.displayClientMessage(Component.literal(install(p,kit)),false);
            else open(p);
        }
        return InteractionResultHolder.sidedSuccess(kit,level.isClientSide);
    }
    static SimpleContainer storage(Player p){
        var pack=new SimpleContainer(p.getData(SIZE)){
            @Override public boolean canPlaceItem(int index,ItemStack stack){return !stack.is(Epochs.TERMINAL.get());}
            @Override public boolean stillValid(Player viewer){
                return viewer==p && p.isAlive() && !p.isSpectator() && p.getData(SIZE)==getContainerSize();
            }
        };
        p.getData(CONTENTS).copyInto(pack.getItems());
        pack.addListener(c->{
            if(pack.stillValid(p))p.setData(CONTENTS,ItemContainerContents.fromItems(pack.getItems()));
        });
        return pack;
    }
    static void open(Player p){
        int size=p.getData(SIZE);
        if(size!=27 && size!=54){
            p.closeContainer();
            p.displayClientMessage(Component.literal("先研究皮革缝制，在手工装配台制作旅行背包，潜行右键安装"),false);
            return;
        }
        p.openMenu(new SimpleMenuProvider((id,inv,player)->new PackMenu(id,inv,storage(player)),
            Component.literal("个人行囊 · "+size+" 格")),buf->buf.writeBoolean(size==54));
    }
    // Pre-0.19 saves can have their only terminal trapped in the pack.
    static boolean stranded(Player p){
        return p.hasData(CONTENTS) && p.getData(CONTENTS).stream().anyMatch(stack->stack.is(Epochs.TERMINAL.get()));
    }
    static void onDrops(LivingDropsEvent event){
        if(!(event.getEntity() instanceof Player p) || p.isSpectator() || p.level().isClientSide
            || p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY) || !p.hasData(CONTENTS))return;
        var contents=p.getData(CONTENTS);
        p.setData(CONTENTS,ItemContainerContents.EMPTY);
        for(var stack:contents.nonEmptyItemsCopy()){
            if(EnchantmentHelper.has(stack,EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP))continue;
            var drop=new ItemEntity(p.level(),p.getX(),p.getY()+0.5,p.getZ(),stack);
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
        }
    }
}
