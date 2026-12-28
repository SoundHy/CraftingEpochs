package dev.craftingepochs;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.BlockHitResult;

/** The overworld holds one inventory per archive. Field stations have no inventory or ports. */
final class Cargo extends SavedData {
    private static final Factory<Cargo> FACTORY = new Factory<>(Cargo::new,Cargo::load);
    static final TagKey<Item> RAW = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath(Epochs.ID,"dispatchable"));
    static Cargo of(ServerLevel level){
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,"craftingepochs_cargo");
    }

    private final Map<UUID,Vault> vaults = new HashMap<>();
    private final Map<BlockPos,UUID> anchors = new HashMap<>();
    final class Vault extends SimpleContainer {
        final UUID owner;
        BlockPos anchor;
        Vault(UUID id){
            super(27);
            owner=id;
            addListener(c->Cargo.this.setDirty());
        }
        @Override public boolean stillValid(Player p){
            return anchor!=null && p.isAlive() && !p.isSpectator() && p.level() instanceof ServerLevel level
                && level.dimension()==Level.OVERWORLD && p.canInteractWithBlock(anchor,4)
                && level.getBlockState(anchor).is(Epochs.DEPOT.get())
                && owner.equals(Research.of(level).parties.leader(p.getUUID()));
        }

        // Cheap live preview for the dispatch screen. The actual transfer still checks atomically.
        boolean canFit(ItemStack held){
            int remaining=held.getCount();
            if(held.isEmpty() || remaining>held.getMaxStackSize())return false;
            for(var stack:getItems()){
                if(stack.isEmpty())return true;
                if(ItemStack.isSameItemSameComponents(stack,held)){
                    remaining-=Math.max(0,stack.getMaxStackSize()-stack.getCount());
                    if(remaining<=0)return true;
                }
            }
            return false;
        }

        // Simulate against a copy before committing a whole stack. Never partially accept a consignment.
        boolean insert(ItemStack held){
            if(held.isEmpty() || held.getCount()>held.getMaxStackSize())return false;
            SimpleContainer trial=new SimpleContainer(getContainerSize());
            for(int i=0;i<getContainerSize();i++)trial.setItem(i,getItem(i).copy());
            if(!trial.addItem(held).isEmpty())return false;
            for(int i=0;i<getContainerSize();i++)getItems().set(i,trial.getItem(i));
            held.shrink(held.getCount());
            setChanged();
            return true;
        }
    }
    Vault active(UUID id){
        Vault v=vaults.get(id);
        return v!=null && v.anchor!=null?v:null;
    }
    boolean bind(UUID id,BlockPos pos){
        if(active(id)!=null || anchors.containsKey(pos))return false;
        var vault=vaults.computeIfAbsent(id,Vault::new);
        vault.anchor=pos.immutable();
        anchors.put(vault.anchor,id);
        setDirty();
        return true;
    }
    void detach(BlockPos pos){
        UUID id=anchors.remove(pos);
        if(id==null)return;
        vaults.get(id).anchor=null;
        setDirty();
    }
    static boolean allowed(ItemStack stack){
        return stack.is(RAW) && stack.getComponentsPatch().isEmpty() && stack.getMaxStackSize()>1;
    }
    static String send(ServerLevel level,Player p,BlockPos pos){
        return send(level,p,pos,p.getMainHandItem());
    }
    static String send(ServerLevel level,Player p,BlockPos pos,ItemStack held){
        if(level.dimension()==Level.OVERWORLD || p.level()!=level || !p.isAlive() || p.isSpectator()
            || !p.canInteractWithBlock(pos,1) || !level.getBlockState(pos).is(Epochs.DISPATCH.get()))
            return "只能在外地投送站操作";
        var owner=Research.of(level).parties.leader(p.getUUID());
        var vault=of(level).active(owner);
        if(vault==null)return "请队长先在主世界放置材料仓库";
        var home=level.getServer().overworld();
        if(home.hasChunkAt(vault.anchor) && !home.getBlockState(vault.anchor).is(Epochs.DEPOT.get()))
            return "主世界仓库已失效，请检查仓库";
        if(held.isEmpty())return "主手持材料或食材右键 · 整组送回本队仓库";
        if(!allowed(held))return "仅收普通材料或食品原料，不收装备、机器与改名物品";
        int count=held.getCount();
        String label=held.getHoverName().getString();
        if(!vault.insert(held))return "仓库余量不足，整组保留";
        p.getInventory().setChanged();
        GuideBook.mark(p,GuideBook.DEPOT_PLACED|GuideBook.SENT);
        return "已送至本队仓库 · "+label+" × "+count;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider reg){
        ListTag list=new ListTag();
        vaults.forEach((id,v)->{
            CompoundTag n=new CompoundTag();
            n.putUUID("owner",id);
            if(v.anchor!=null)n.putLong("anchor",v.anchor.asLong());
            ContainerHelper.saveAllItems(n,v.getItems(),reg);
            list.add(n);
        });
        tag.put("vaults",list);
        return tag;
    }
    static Cargo load(CompoundTag tag,HolderLookup.Provider reg){
        var data=new Cargo();
        for(Tag entry:tag.getList("vaults",Tag.TAG_COMPOUND)){
            var n=(CompoundTag)entry;
            var owner=n.getUUID("owner");
            var v=data.new Vault(owner);
            if(data.vaults.putIfAbsent(owner,v)!=null)throw new IllegalArgumentException("Duplicate cargo owner");
            ContainerHelper.loadAllItems(n,v.getItems(),reg);
            if(n.contains("anchor",Tag.TAG_LONG)){
                v.anchor=BlockPos.of(n.getLong("anchor"));
                if(data.anchors.putIfAbsent(v.anchor,owner)!=null)throw new IllegalArgumentException("Duplicate warehouse");
            }
        }
        return data;
    }

    static final class Station extends Block {
        final boolean depot;
        Station(boolean depot){
            super(Properties.of().strength(2.5f).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK));
            this.depot=depot;
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){
            if(c.getLevel() instanceof ServerLevel level){
                Player p=c.getPlayer();
                if(p==null)return null;
                String problem=null;
                if(depot!=(level.dimension()==Level.OVERWORLD))problem=depot?"仓库只能放在主世界":"请去其他维度设置投送站";
                else if(depot && !Research.of(level).parties.owns(p.getUUID()))problem="仅队长可以放置仓库";
                else if(depot && of(level).active(p.getUUID())!=null)problem="本队已有仓库，请先拆除旧仓库";
                if(problem!=null){
                    p.displayClientMessage(Component.literal(problem),true);
                    return null;
                }
            }
            return super.getStateForPlacement(c);
        }
        @Override public void setPlacedBy(Level l,BlockPos pos,BlockState s,LivingEntity placer,ItemStack stack){
            if(depot && l instanceof ServerLevel level && level.dimension()==Level.OVERWORLD
                && placer instanceof Player p && Research.of(level).parties.owns(p.getUUID()))
                if(of(level).bind(p.getUUID(),pos))GuideBook.mark(p,GuideBook.DEPOT_PLACED);
        }
        @Override protected void onRemove(BlockState s,Level l,BlockPos pos,BlockState next,boolean moved){
            if(depot && !next.is(this) && l instanceof ServerLevel level && level.dimension()==Level.OVERWORLD)
                of(level).detach(pos);
            super.onRemove(s,l,pos,next,moved);
        }
        @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos pos,Player p,BlockHitResult hit){
            if(l instanceof ServerLevel level && !p.isSpectator()){
                if(!depot && p.getMainHandItem().isEmpty())PlantMenu.open(p,pos,PlantMenu.Kind.DISPATCH,null);
                else if(!depot)p.displayClientMessage(Component.literal(send(level,p,pos)),true);
                else {
                    var v=of(level).active(Research.of(level).parties.leader(p.getUUID()));
                    if(v==null || !pos.equals(v.anchor) || !v.stillValid(p))
                        p.displayClientMessage(Component.literal("请到本队主世界仓库操作"),true);
                    else PlantMenu.open(p,pos,PlantMenu.Kind.DEPOT,v);
                }
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
    }
}
