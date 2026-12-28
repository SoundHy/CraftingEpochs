package dev.craftingepochs;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static dev.craftingepochs.Epochs.*;

/** One shared encounter and one physical rotor per generated pump station, scoped by dimension. */
final class PumpRoom extends SavedData {
    static final String ORIGIN="craftingepochs_pump";
    static final Factory<PumpRoom> FACTORY=new Factory<>(PumpRoom::new,PumpRoom::load);
    static PumpRoom of(ServerLevel l){
        return l.getDataStorage().computeIfAbsent(FACTORY,"craftingepochs_pumps");
    }
    private final Map<BlockPos,Run> rooms=new HashMap<>();
    static final class Run {
        BlockPos door;
        boolean active,defeated,looted,claimed;
        int valves;
        UUID elite;
        final Set<UUID> guards=new HashSet<>();
        final Map<UUID,Long> ready=new HashMap<>();
        boolean complete(){return active && valves==2 && defeated;}
        String status(){
            return "进水 → 排水 "+valves+"/2 · 精英 "+(defeated?1:0)+"/1 · "+
                (complete()?claimed?"点机芯开启归返":"点机芯取回澜轮":"清理守卫后检查深处机芯");
        }
        void reset(){
            active=defeated=looted=false;
            valves=0;
            elite=null;
            guards.clear();
            ready.clear();
        }
    }
    Run room(BlockPos center){return rooms.computeIfAbsent(center.immutable(),k->new Run());}
    static AABB bounds(BlockPos center){
        return AABB.encapsulatingFullBlocks(center.offset(-8,-2,-8),center.offset(8,7,8));
    }
    static final class Console extends Block {
        Console(){
            super(Properties.of().strength(-1,3600000).pushReaction(PushReaction.BLOCK)
                .lightLevel(s->10).sound(SoundType.COPPER));
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(l instanceof ServerLevel level && !p.isSpectator()){
                var center=PumpProtection.center(level,pos);
                String msg=center==null?"未检测到旧泵站":of(level).use(level,p,center,pos);
                p.displayClientMessage(Component.literal(msg),false);
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
    }

    private static final String BRIEF="旧泵站 · 无需钥匙或工具，建议带盾和铁剑。青色进水阀 → 铜色排水阀，击败 1 名精英，深处取核心。中央箱每轮一次，回澜轮全站仅一件。归返需场内全员确认，将重置守卫和补给。潜行右键铭牌开始。";
    String use(ServerLevel level,Player p,BlockPos center,BlockPos pos){
        var state=level.getBlockState(pos);
        var run=room(center);
        if(state.is(ENTRANCE.get())){
            if(!run.active && !p.isShiftKeyDown())return BRIEF;
            if(level.getDifficulty()==Difficulty.PEACEFUL && !run.defeated)return "精英挑战需要非和平难度 · "+BRIEF;
            if(!level.hasChunksAt(center.offset(-8,0,-8),center.offset(8,0,8)))return "等待泵站区块加载";
            if(!run.active){
                run.door=pos.immutable();
                if(!spawn(level,center,run,true,center.offset(0,0,-3)))return "守卫生成失败，请重试";
                run.active=true;
                spawn(level,center,run,false,center.east(3));
                spawn(level,center,run,false,center.west(3));
                setDirty();
            }else if(!run.defeated && level.getEntity(run.elite)==null && p.isShiftKeyDown()){
                // A switch to peaceful or a discarded mob must not make the room unwinnable.
                if(spawn(level,center,run,true,center.north(3)))setDirty();
            }
            return run.status()+" · 潜行再点可补回消失的精英";
        }
        if(!run.active)return "先到门口查看铭牌 · "+BRIEF;
        if(state.is(INLET.get())){
            if(run.valves==0){run.valves=1;setDirty();}
            return run.status();
        }
        if(state.is(OUTLET.get())){
            if(run.valves==0)return "管内无水 · 先开启青色进水阀";
            run.valves=2;
            setDirty();
            return run.status();
        }
        if(state.is(CACHE.get())){
            if(run.looted)return "本轮补给已取走";
            if(run.valves<2)return "补给箱缺压 · "+run.status();
            if(!deliver(p,new ItemStack(RATION.get(),2)))return "背包需要 1 个空格";
            run.looted=true;
            setDirty();
            return "泵站补给 · 远行干粮 ×2";
        }
        if(!run.complete())return run.status();
        if(state.is(PUMP_CORE.get())){
            boolean first=!run.claimed;
            if(first && !deliver(p,new ItemStack(RELIC.get())))return "背包需要 1 个空格，核心仍在";
            GuideBook.mark(p,GuideBook.PUMP_CLEARED);
            run.claimed=true;
            setDirty();
            level.setBlockAndUpdate(pos,RETURN.get().defaultBlockState());
            return (first?"已取得唯一回澜轮":"本座回澜轮已取走")+" · 点击归返按钮，场内全员确认后重置";
        }
        if(state.is(RETURN.get()) && run.claimed && p instanceof ServerPlayer sp)
            return confirm(level,center,pos,run,sp,level.players());
        return run.status();
    }
    private static boolean deliver(Player p,ItemStack stack){
        int slot=p.getInventory().getFreeSlot();
        if(slot<0)return false;
        p.getInventory().setItem(slot,stack);
        p.getInventory().setChanged();
        return true;
    }
    private static boolean spawn(ServerLevel level,BlockPos center,Run run,boolean elite,BlockPos point){
        var mob=elite?EntityType.HUSK.create(level):EntityType.ZOMBIE.create(level);
        if(mob==null)return false;
        mob.moveTo(point.getBottomCenter());
        mob.setPersistenceRequired();
        mob.setCanPickUpLoot(false);
        mob.setCustomName(Component.literal(elite?"旧泵站 · 精英司阀者":"泵站守卫"));
        mob.setCustomNameVisible(true);
        mob.getPersistentData().putLong(ORIGIN,center.asLong());
        if(elite){
            mob.setItemSlot(EquipmentSlot.HEAD,new ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
            mob.setDropChance(EquipmentSlot.HEAD,0);
            mob.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(net.minecraft.world.item.Items.IRON_AXE));
            mob.setDropChance(EquipmentSlot.MAINHAND,0);
        }
        if(!level.addFreshEntity(mob))return false;
        if(elite)run.elite=mob.getUUID();
        run.guards.add(mob.getUUID());
        return true;
    }
    static void death(LivingDeathEvent event){
        var mob=event.getEntity();
        if(!mob.getPersistentData().contains(ORIGIN) || !(mob.level() instanceof ServerLevel l))return;
        var data=of(l);
        var run=data.rooms.get(BlockPos.of(mob.getPersistentData().getLong(ORIGIN)));
        if(run==null || !run.guards.remove(mob.getUUID()))return;
        if(mob.getUUID().equals(run.elite))run.defeated=true;
        data.setDirty();
    }
    static void guard(EntityTickEvent.Post event){
        var mob=event.getEntity();
        if(!(mob instanceof net.minecraft.world.entity.monster.Zombie) || mob.tickCount%20!=0
            || !(mob.level() instanceof ServerLevel l) || !mob.getPersistentData().contains(ORIGIN) || !mob.isAlive())return;
        var center=BlockPos.of(mob.getPersistentData().getLong(ORIGIN));
        var run=of(l).rooms.get(center);
        if(run==null || !run.active || !run.guards.contains(mob.getUUID()))mob.discard();
        else if(!bounds(center).contains(mob.position()))mob.teleportTo(center.getX()+.5,center.getY(),center.getZ()+2.5);
    }

    String confirm(ServerLevel level,BlockPos center,BlockPos button,Run run,Player sp,
                   Collection<? extends Player> roster){
        if(!run.complete() || !run.claimed || !level.getBlockState(button).is(RETURN.get()))return run.status();
        var area=bounds(center);
        var players=roster.stream().filter(p->!p.isSpectator() && p.isAlive() && area.contains(p.position())).toList();
        if(!players.contains(sp))return "请进入泵站确认";
        long now=level.getGameTime();
        run.ready.values().removeIf(expiry->expiry<=now);
        run.ready.put(sp.getUUID(),now+600);
        long count=players.stream().filter(p->run.ready.getOrDefault(p.getUUID(),0L)>now).count();
        if(count<players.size()){
            for(var player:players)player.displayClientMessage(Component.literal("30 秒内到深处点击按钮确认归返 · "+count+"/"+players.size()),true);
            return "等待其他玩家确认";
        }
        int x=Integer.signum(run.door.getX()-center.getX()),z=Integer.signum(run.door.getZ()-center.getZ());
        BlockPos exit=center.offset(Math.abs(run.door.getX()-center.getX())==7?x*7:0,0,
            Math.abs(run.door.getZ()-center.getZ())==7?z*7:0);
        if(!Expedition.safe(level,exit))return "入口被堵，未重置";
        for(var player:players)if(player.isPassenger()||player.isVehicle()||player.isSleeping())return "请先离开载具并站稳";
        for(var player:players){
            player.teleportTo(exit.getX()+.5,exit.getY(),exit.getZ()+.5);
            player.fallDistance=0;
            player.setDeltaMovement(Vec3.ZERO);
            player.displayClientMessage(Component.literal("已归返 · 再次开启可刷新守卫与补给，回澜轮不会刷新"),false);
        }
        for(var id:run.guards){
            var guard=level.getEntity(id);
            if(guard!=null && guard.getPersistentData().contains(ORIGIN))guard.discard();
        }
        run.reset();
        setDirty();
        level.setBlockAndUpdate(button,PUMP_CORE.get().defaultBlockState());
        return "泵站已重置";
    }

    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider reg){
        var list=new ListTag();
        rooms.forEach((center,run)->{
            if(!run.active && !run.claimed)return;
            var n=new CompoundTag();
            n.putLong("center",center.asLong());
            n.putLong("door",run.door.asLong());
            n.putBoolean("claimed",run.claimed);
            n.putBoolean("active",run.active);
            n.putBoolean("looted",run.looted);
            n.putBoolean("defeated",run.defeated);
            n.putInt("valves",run.valves);
            if(run.elite!=null)n.putUUID("elite",run.elite);
            var ids=new ListTag();
            for(var id:run.guards)ids.add(NbtUtils.createUUID(id));
            n.put("guards",ids);
            list.add(n);
        });
        tag.put("rooms",list);
        return tag;
    }
    static PumpRoom load(CompoundTag tag,HolderLookup.Provider reg){
        var data=new PumpRoom();
        for(Tag raw:tag.getList("rooms",Tag.TAG_COMPOUND)){
            var n=(CompoundTag)raw;
            var run=data.room(BlockPos.of(n.getLong("center")));
            run.door=BlockPos.of(n.getLong("door"));
            run.claimed=n.getBoolean("claimed");
            run.active=n.getBoolean("active");
            run.looted=n.getBoolean("looted");
            run.defeated=n.getBoolean("defeated");
            run.valves=n.getInt("valves");
            if(n.hasUUID("elite"))run.elite=n.getUUID("elite");
            for(var item:n.getList("guards",Tag.TAG_INT_ARRAY))run.guards.add(NbtUtils.loadUUID(item));
        }
        return data;
    }
}
