package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import static dev.craftingepochs.Epochs.*;

/** Live view of an existing station. Only the unsubmitted input belongs to this menu. */
final class PlantMenu extends AbstractContainerMenu {
    enum Kind {
        WATER("直驱水车",WHEEL.get()),WIND("直驱风车",Epochs.WIND.get()),BOILER("试验锅炉",RIG.get()),
        DISPATCH("外地投送站",Epochs.DISPATCH.get()),DEPOT("团队材料仓库",Epochs.DEPOT.get());
        final String title;
        final Block block;
        Kind(String title,Block block){this.title=title;this.block=block;}
    }
    final BlockPos pos;
    final Kind kind;
    final SimpleContainer tray=new SimpleContainer(1);
    final ContainerData data=new SimpleContainerData(5);
    private final Player owner;
    private final ServerLevel level;
    private final Cargo.Vault vault;
    private final int revision,start;
    private final Workshop wheel;
    static final int LOAD=0,TAKE=1,SEND=2;
    static void open(Player p,BlockPos pos,Kind kind,Cargo.Vault vault){
        if(!p.isSpectator())p.openMenu(new SimpleMenuProvider((id,inv,player)->new PlantMenu(id,inv,pos,kind,vault),
            Component.literal(kind.title)),buf->{buf.writeBlockPos(pos);buf.writeEnum(kind);});
    }
    PlantMenu(int id,Inventory bag,RegistryFriendlyByteBuf buf){
        this(id,bag,buf.readBlockPos(),buf.readEnum(Kind.class),null);
    }
    PlantMenu(int id,Inventory bag,BlockPos pos,Kind kind,Cargo.Vault vault){
        super(PLANT.get(),id);
        this.pos=pos.immutable();this.kind=kind;owner=bag.player;this.vault=vault;
        level=owner.level() instanceof ServerLevel s?s:null;
        revision=level==null?0:Research.of(level).parties.revision(owner.getUUID());
        wheel=level!=null && level.getBlockEntity(pos) instanceof Workshop w?w:null;
        addDataSlots(data);
        if(kind==Kind.DEPOT){
            Container inventory=level==null?new SimpleContainer(27):java.util.Objects.requireNonNull(vault);
            for(int i=0;i<27;i++)addSlot(new Slot(inventory,i,33+i%9*18,43+i/9*18));
        }else if(kind==Kind.BOILER||kind==Kind.DISPATCH){
            addSlot(new Slot(tray,0,31,44){
                @Override public boolean mayPlace(ItemStack s){
                    return kind==Kind.BOILER?s.is(PIPE.get()):Cargo.allowed(s);
                }
            });
        }
        start=slots.size();
        for(int i=0;i<36;i++)addSlot(new Slot(bag,(i+9)%36,33+i%9*18,i>=27?186:128+i/9*18));
        sync();
    }
    @Override public boolean stillValid(Player p){
        if(owner!=p || !p.isAlive() || p.isSpectator())return false;
        if(level==null)return true;
        if(p.level()!=level || !p.canInteractWithBlock(pos,1) || !level.hasChunkAt(pos) || !level.getBlockState(pos).is(kind.block)
                || Research.of(level).parties.revision(p.getUUID())!=revision)return false;
        if(kind==Kind.DEPOT)return pos.equals(vault.anchor) && vault.stillValid(p);
        return kind!=Kind.WATER && kind!=Kind.WIND || wheel!=null && level.getBlockEntity(pos)==wheel;
    }
    private void sync(){
        if(level==null || !stillValid(owner))return;
        switch(kind){
            case BOILER -> {
                data.set(0,level.getBlockState(pos).getValue(SteamRig.STEP));
                data.set(1,SteamRig.hot(level,pos)?1:0);
                data.set(2,SteamRig.water(level,pos)?1:0);
                data.set(3,Research.of(level).get(owner.getUUID(),level.getServer().overworld().getGameTime()).learned(Plans.STEAM)?1:0);
            }
            case WIND,WATER -> {
                var obstacle=kind==Kind.WIND?wheel.obstruction():wheel.flowing()?null:pos.below();
                var target=wheel.driven();
                data.set(0,obstacle!=null?0:target==null?1:2);
                var point=obstacle!=null?obstacle:target!=null?target:pos;
                data.set(1,point.getX()-pos.getX());
                data.set(2,point.getY()-pos.getY());
                data.set(3,point.getZ()-pos.getZ());
                data.set(4,target!=null && level.getBlockEntity(target) instanceof Workshop mill?mill.progress:0);
            }
            case DISPATCH -> {
                var destination=Cargo.of(level).active(Research.of(level).parties.leader(owner.getUUID()));
                var home=level.getServer().overworld();
                if(level==home)data.set(0,3);
                else if(destination==null || home.hasChunkAt(destination.anchor) && !home.getBlockState(destination.anchor).is(DEPOT.get()))
                    data.set(0,0);
                else data.set(0,tray.isEmpty() || destination.canFit(tray.getItem(0))?1:2);
            }
            case DEPOT -> {}
        }
    }
    @Override public void broadcastChanges(){sync();super.broadcastChanges();}
    @Override public boolean clickMenuButton(Player p,int action){
        if(level==null||!stillValid(p)||!getCarried().isEmpty())return false;
        var input=tray.getItem(0);
        String message;
        if(kind==Kind.BOILER){
            int step=level.getBlockState(pos).getValue(SteamRig.STEP);
            if(!(action==TAKE&&step==SteamRig.DONE || action==LOAD&&step==0&&input.is(PIPE.get())))return false;
            message=SteamRig.use(level,pos,p,input);
        }else if(kind==Kind.DISPATCH&&action==SEND&&!input.isEmpty())message=Cargo.send(level,p,pos,input);
        else return false;
        tray.setChanged();
        p.displayClientMessage(Component.literal(message),false);
        broadcastChanges();
        return true;
    }
    @Override public ItemStack quickMoveStack(Player p,int i){
        if(!stillValid(p)||i<0||i>=slots.size()||start==0)return ItemStack.EMPTY;
        var slot=slots.get(i);
        var stack=slot.getItem();
        var before=stack.copy();
        if(stack.isEmpty() || !(i<start?moveItemStackTo(stack,start,start+36,true):moveItemStackTo(stack,0,start,false)))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,stack);
        return before;
    }
    @Override public void removed(Player p){
        super.removed(p);
        if(level!=null)clearContainer(p,tray);
    }
}
