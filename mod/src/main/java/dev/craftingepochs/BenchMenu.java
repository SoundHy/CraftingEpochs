package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;
import static dev.craftingepochs.Epochs.*;

final class BenchMenu extends AbstractContainerMenu {
    static final int INSPECT=100, IGNITE=101;
    static final int DRAWING_IN=102,STORE=103,TAKE=104,INSTALL=105,UNINSTALL=106;
    private final int membership;
    final boolean desk;
    final Inventory bag;
    final SimpleContainer tray = new SimpleContainer(3);
    Container source(){return tray.isEmpty() ? bag : tray;}
    @Override public void removed(Player p){
        super.removed(p);
        if (station != null && desk) clearContainer(p,tray);
    }
    final Workshop station;
    final ContainerData data = new SimpleContainerData(4);

    BenchMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf){
        this(id,inv,buf.readBlockPos(),buf.readBoolean(),null);
    }
    BenchMenu(int id,Inventory inv,Workshop w){
        this(id,inv,w.getBlockPos(),w.getBlockState().is(DESK.get()),w);
    }
    private BenchMenu(int id,Inventory inv,BlockPos pos,boolean isDesk,Workshop w){
        super(MENU.get(),id);
        desk=isDesk;
        bag=inv;
        station=w;
        membership=w==null?0:Research.of((ServerLevel)w.getLevel()).parties.revision(inv.player.getUUID());
        addDataSlots(data);
        if(desk){
            for(int i=0;i<3;i++)addSlot(new Slot(tray,i,94,45+18*i));
        }else{
            var h=w==null?new ItemStackHandler(3):w.items;
            addSlot(new SlotItemHandler(h,0,45,46));
            addSlot(new SlotItemHandler(h,1,81,46));
            addSlot(new SlotItemHandler(h,2,164,46){
                @Override public boolean mayPlace(ItemStack stack){return false;}
            });
        }
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)
            addSlot(new Slot(inv,9+r*9+c,33+c*18,128+r*18));
        for(int c=0;c<9;c++)addSlot(new Slot(inv,c,33+c*18,186));
        sync();
    }

    private void sync(){
        if(station==null)return;
        if(desk){
            ServerLevel level=(ServerLevel)station.getLevel();
            long now=level.getServer().overworld().getGameTime();
            Research.Team t=Research.of(level).get(bag.player.getUUID(),now);
            data.set(0,t.known);
            data.set(3,(t.machined?1:0)|(t.gate!=null?2:0)|(t.relicCount()<<3)
                |(Research.of(level).parties.owns(bag.player.getUUID())?4:0));
            data.set(1,t.job+1);
            data.set(2,(int)Math.max(0,t.due-now));
        }else{
            data.set(0,station.progress);
            data.set(1,station.issue());
            data.set(2,station.drive());
            data.set(3,station.rotor().isEmpty()?0:1);
        }
    }
    @Override public void broadcastChanges(){sync();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return station==null || (bag.player==p && !station.isRemoved() && station.getLevel()==p.level()
            && membership==Research.of((ServerLevel)station.getLevel()).parties.revision(p.getUUID())
            && p.canInteractWithBlock(station.getBlockPos(),4) && p.level().getBlockEntity(station.getBlockPos())==station);
    }
    @Override public boolean clickMenuButton(Player p,int button){
        if(station==null || !stillValid(p) || p.isSpectator() || button<0)return false;
        ServerLevel level=(ServerLevel)station.getLevel();
        long now=level.getServer().overworld().getGameTime();
        Research research=Research.of(level);
        if(!desk){
            if(button!=INSTALL && button!=UNINSTALL)return false;
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(station.toggleRotor(bag,button==INSTALL)),false);
            sync();
            return true;
        }
        if(button==DRAWING_IN || button==STORE || button==TAKE){
            String result=switch(button){
                case DRAWING_IN -> research.recordDrawing(p.getUUID(),now,source());
                case STORE -> research.deposit(p.getUUID(),now,source());
                default -> research.withdraw(p.getUUID(),now,bag);
            };
            p.closeContainer();
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(result),false);
            return true;
        }
        if(button==INSPECT || button==IGNITE){
            String result=Gate.inspect(level,station,p,button==IGNITE);
            p.closeContainer();
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(result),false);
            return true;
        }
        if(button<Plans.COUNT){
            return research.start(p.getUUID(),now,button,()->Plans.pay(source(),Plans.STUDY[button]));
        }
        int i=button-Plans.COUNT;
        if(i>=Plans.MAKE.length)return false;
        var plan=Plans.MAKE[i];
        var team=research.get(p.getUUID(),now);
        if(!plan.available(team.known) || !Plans.pay(source(),plan.costs()))return false;
        bag.placeItemBackInInventory(new ItemStack(plan.result(),plan.count()));
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player,int i){
        if(i<0 || i>=slots.size())return ItemStack.EMPTY;
        Slot s=slots.get(i);
        if(!s.hasItem())return ItemStack.EMPTY;
        ItemStack stack=s.getItem(), before=stack.copy();
        int start=3;
        boolean moved;
        if(i<start)moved=moveItemStackTo(stack,start,start+36,true);
        else if(moveItemStackTo(stack,0,desk?3:2,false))moved=true;
        else if(i<start+27)moved=moveItemStackTo(stack,start+27,start+36,false);
        else moved=moveItemStackTo(stack,start,start+27,false);
        if(!moved)return ItemStack.EMPTY;
        if(stack.isEmpty())s.set(ItemStack.EMPTY);
        else s.setChanged();
        s.onTake(player,stack);
        if(station!=null)station.setChanged();
        return before;
    }
}
