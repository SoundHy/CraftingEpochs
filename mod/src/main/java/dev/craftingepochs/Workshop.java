package dev.craftingepochs;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import java.util.UUID;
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
    private UUID operator;
    private ItemStack rotor=ItemStack.EMPTY;
    ItemStack rotor(){return rotor;}
    String toggleRotor(Inventory bag,boolean install){
        if(install){
            if(!rotor.isEmpty())return "已安装回澜轮";
            for(int i=0;i<36;i++)if(bag.getItem(i).is(RELIC.get())){
                rotor=bag.removeItem(i,1);
                bag.setChanged();
                setChanged();
                return "已装入回澜轮 · 加工时间减半";
            }
            return "背包需要回澜轮实物";
        }
        if(rotor.isEmpty())return "没有回澜轮";
        int slot=bag.getFreeSlot();
        if(slot<0)return "背包已满";
        bag.setItem(slot,rotor);
        rotor=ItemStack.EMPTY;
        bag.setChanged();
        setChanged();
        return "回澜轮已取回";
    }
    void assign(Player player) {
        if(operator==null && !player.isSpectator()) {
            operator=player.getUUID();
            setChanged();
        }
    }
    float angle;
    String recipe = "";
    final ItemStackHandler items = new ItemStackHandler(3) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot,ItemStack stack) {
            return switch (slot) {
                case 0 -> stack.is(SHAFT.get()) || stack.is(BLANK.get()) || stack.is(Items.RAW_IRON) || stack.is(Items.WHEAT);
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
        if(!rotor.isEmpty()) tag.put("rotor",rotor.save(p));
        tag.putInt("work",progress);
        tag.putString("recipe",recipe);
        if(operator!=null) tag.putUUID("operator",operator);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider p){
        super.loadAdditional(tag,p);
        if(tag.contains("items")) items.deserializeNBT(p,tag.getCompound("items"));
        rotor=ItemStack.parseOptional(p,tag.getCompound("rotor"));
        progress=Math.clamp(tag.getInt("work"),0,CYCLE-1);
        recipe=tag.getString("recipe");
        operator=tag.hasUUID("operator")?tag.getUUID("operator"):null;
    }
    private boolean flowing(){
        var water=level.getFluidState(worldPosition.below());
        return water.is(FluidTags.WATER) && !water.isSource();
    }
    // Three cells wide and two deep, in the plane of the sails. Never request chunks.
    private BlockPos obstruction(){
        Direction face=getBlockState().getValue(Machine.FACE);
        for(int depth=1;depth<=2;depth++) for(int side=-1;side<=1;side++){
            BlockPos p=worldPosition.relative(face,depth).relative(face.getClockWise(),side);
            if(!level.hasChunkAt(p) || !level.isEmptyBlock(p)) return p;
        }
        return null;
    }
    private BlockPos driven(){
        for(Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p=worldPosition.relative(d);
            if(level.hasChunkAt(p) && level.getBlockState(p).is(MILL.get())) return p;
        }
        return null;
    }
    boolean powered(){return drive()!=0;}
    int drive(){
        for(Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p=worldPosition.relative(d);
            if(!level.hasChunkAt(p)) continue;
            BlockState s=level.getBlockState(p);
            boolean wind=s.is(WIND.get());
            if((wind || s.is(WHEEL.get())) && level.getBlockEntity(p) instanceof Workshop wheel &&
                (wind ? wheel.obstruction()==null : wheel.flowing()) &&
                worldPosition.equals(wheel.driven())) return wind ? 2 : 1;
        }
        return 0;
    }
    String wheelInfo(){
        boolean wind=getBlockState().is(WIND.get());
        if(wind) {
            BlockPos blocked=obstruction();
            if(blocked!=null)return "迎风面需宽 3 格、深 2 格净空 · 检查 "+blocked.toShortString();
        } else if(!flowing())return "在水车正下方引入流动水，静止水源无效";
        var p=driven();
        return p==null ? (wind?"风车":"水车")+"转动中 · 同高度紧贴一台加工机" : "正在驱动加工机 · "+p.toShortString();
    }
    boolean fine(){return items.getStackInSlot(0).is(BLANK.get());}
    boolean grinding(){return items.getStackInSlot(0).is(Items.RAW_IRON);}
    boolean milling(){return items.getStackInSlot(0).is(Items.WHEAT);}
    boolean singleInput(){return grinding() || milling();}
    ItemStack product(){return milling()?new ItemStack(FLOUR.get()):fine()?new ItemStack(PRECISION.get()):grinding()?new ItemStack(Items.IRON_NUGGET,10):new ItemStack(GEAR.get());}
    int issue(){
        if(items.getStackInSlot(0).isEmpty() || (!singleInput() && items.getStackInSlot(1).isEmpty())) return 1;
        ItemStack out=items.getStackInSlot(2), r=product();
        if(!out.isEmpty() && (!ItemStack.isSameItemSameComponents(out,r)||out.getCount()+r.getCount()>out.getMaxStackSize())) return 2;
        return fine() && !powered()?3:0;
    }
    void crank(Player p){
        String hint=switch(issue()){
            case 1 -> "右键侧面放料 · 木轴 + 铁件制齿，或单放粗铁、小麦研磨";
            case 2 -> "请先取出成品";
            case 3 -> "精密加工需要水车或风车直驱";
            default -> {
                if(powered()) yield drive()==2?"风力直驱中":"水力直驱中";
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
        if(s.is(WIND.get())){
            moving(s,obstruction()==null);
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
        String next=fine()?"precision":milling()?"flour":grinding()?"grind":"gear";
        if(!recipe.equals(next)){recipe=next;progress=0;}
        setChanged();
        progress+=rotor.isEmpty()?1:2;
        if(progress<CYCLE)return;
        progress=0;
        ItemStack r=product();
        if(fine() && operator!=null && l instanceof ServerLevel server) {
            Research data=Research.of(server);
            Research.Team team=data.get(operator,server.getServer().overworld().getGameTime());
            if(!team.machined && Plans.usable(team.known,Plans.MACHINING)){
                team.machined=true;
                data.setDirty();
            }
        }
        if(!singleInput()) items.extractItem(1,1,false);
        items.extractItem(0,1,false);
        r.grow(items.getStackInSlot(2).getCount());
        items.setStackInSlot(2,r);
        l.playSound(null,worldPosition,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.32f,1.4f);
    }
    float speed(){return getBlockState().is(WIND.get())?5f:getBlockState().is(WHEEL.get())?3f:12f;}
    private void moving(BlockState s,boolean active){
        if(s.getValue(Machine.MOVING)!=active)
            level.setBlock(worldPosition,s.setValue(Machine.MOVING,active),2);
    }
}
