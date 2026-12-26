package dev.craftingepochs;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.*;
import static dev.craftingepochs.Epochs.*;

final class Workshop extends BlockEntity implements MenuProvider {
    static final int CYCLE = 80;
    int progress, impulse;
    float angle;
    String recipe = "";
    final ItemStackHandler items = new ItemStackHandler(3) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot,ItemStack stack) {
            return switch (slot) {
                case 0 -> stack.is(SHAFT.get()) || stack.is(Items.RAW_IRON);
                case 1 -> stack.is(FITTING.get());
                default -> false;
            };
        }
    };
    final IItemHandler io = new IItemHandler() {
        public int getSlots(){return 3;}
        public ItemStack getStackInSlot(int i){return items.getStackInSlot(i);}
        public int getSlotLimit(int i){return items.getSlotLimit(i);}
        public boolean isItemValid(int i, ItemStack s){return items.isItemValid(i,s);}
        public ItemStack insertItem(int i, ItemStack s, boolean sim){
            return isItemValid(i,s) ? items.insertItem(i,s,sim) : s;
        }
        public ItemStack extractItem(int i,int n,boolean sim){
            return i==2 ? items.extractItem(2,n,sim) : ItemStack.EMPTY;
        }
    };
    Workshop(BlockPos p,BlockState s){super(TYPE.get(),p,s);}
    IItemHandler port(Direction face){return getBlockState().is(MILL.get()) ? io : null;}
    @Override public Component getDisplayName(){return getBlockState().getBlock().getName();}
    @Override public BenchMenu createMenu(int id,Inventory inv,Player p){return new BenchMenu(id,inv,this);}
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider p){
        super.saveAdditional(tag,p);
        tag.put("items",items.serializeNBT(p));
        tag.putInt("work",progress);
        tag.putString("recipe",recipe);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider p){
        super.loadAdditional(tag,p);
        if(tag.contains("items")) items.deserializeNBT(p,tag.getCompound("items"));
        progress=Math.clamp(tag.getInt("work"),0,CYCLE-1);
        recipe=tag.getString("recipe");
    }
    private boolean flowing(){
        var water=level.getFluidState(worldPosition.below());
        return water.is(FluidTags.WATER) && !water.isSource();
    }
    private BlockPos driven(){
        for(Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p=worldPosition.relative(d);
            if(level.hasChunkAt(p) && level.getBlockState(p).is(MILL.get())) return p;
        }
        return null;
    }
    boolean powered(){
        for(Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p=worldPosition.relative(d);
            if(level.hasChunkAt(p) && level.getBlockState(p).is(WHEEL.get()) &&
                level.getBlockEntity(p) instanceof Workshop wheel && wheel.flowing() &&
                worldPosition.equals(wheel.driven())) return true;
        }
        return false;
    }
    String wheelInfo(){
        if(!flowing())return "在水车正下方引入流动水，静止水源无效";
        var p=driven();
        return p==null ? "水车转动中 · 同高度紧贴一台加工机" : "正在驱动加工机 · "+p.toShortString();
    }
    boolean grinding(){return items.getStackInSlot(0).is(Items.RAW_IRON);}
    ItemStack product(){return grinding()?new ItemStack(Items.IRON_NUGGET,10):new ItemStack(GEAR.get());}
    int issue(){
        if(items.getStackInSlot(0).isEmpty() || (!grinding() && items.getStackInSlot(1).isEmpty())) return 1;
        ItemStack out=items.getStackInSlot(2), r=product();
        if(!out.isEmpty() && (!ItemStack.isSameItemSameComponents(out,r)||out.getCount()+r.getCount()>out.getMaxStackSize())) return 2;
        return 0;
    }
    void crank(Player p){
        String hint=switch(issue()){
            case 1 -> "右键侧面放料 · 木轴 + 铁件制齿，或单放粗铁研磨";
            case 2 -> "请先取出成品";
            default -> {
                if(powered()) yield "水力直驱中";
                if(impulse==0){
                    impulse=20;
                    level.playSound(null,worldPosition,SoundEvents.WOODEN_TRAPDOOR_OPEN,SoundSource.BLOCKS,.45f,.8f);
                }
                yield "手摇加工 "+progress*100/CYCLE+"% · 按住右键持续驱动";
            }
        };
        p.displayClientMessage(Component.literal(hint),true);
    }
    void tick(Level l,BlockState s){
        if(l.isClientSide){
            if(s.getValue(Machine.MOVING)) angle=(angle+speed())%360;
            return;
        }
        if(s.is(WHEEL.get())){
            moving(s,flowing());
            return;
        }
        boolean active=issue()==0 && (impulse>0 || powered());
        if(impulse>0) impulse--;
        moving(s,active);
        if(!active)return;
        String next=grinding()?"grind":"gear";
        if(!recipe.equals(next)){recipe=next;progress=0;}
        setChanged();
        if(++progress<CYCLE)return;
        progress=0;
        ItemStack r=product();
        if(!grinding()) items.extractItem(1,1,false);
        items.extractItem(0,1,false);
        r.grow(items.getStackInSlot(2).getCount());
        items.setStackInSlot(2,r);
        l.playSound(null,worldPosition,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.32f,1.4f);
    }
    float speed(){return getBlockState().is(WHEEL.get())?3f:12f;}
    private void moving(BlockState s,boolean active){
        if(s.getValue(Machine.MOVING)!=active)
            level.setBlock(worldPosition,s.setValue(Machine.MOVING,active),2);
    }
}
