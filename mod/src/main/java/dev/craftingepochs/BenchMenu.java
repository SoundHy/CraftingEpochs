package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.*;
import static dev.craftingepochs.Epochs.*;

final class BenchMenu extends AbstractContainerMenu {
    static final int INSPECT=200, IGNITE=201;
    static final int DRAWING_IN=202,STORE=203,TAKE=204,INSTALL=205,UNINSTALL=206,REPAIR=207;
    private final int membership;
    final boolean desk;
    final Inventory bag;
    final SimpleContainer tray = new SimpleContainer(1);
    boolean servicing;
    boolean instant(){return (data.get(5)&4)!=0;}
    boolean creative(){return (data.get(5)&8)!=0;}
    @Override public void removed(Player p){
        super.removed(p);
        if (station != null && desk) clearContainer(p,tray);
    }
    final Workshop station;
    final ContainerData data = new SimpleContainerData(10);
    final BlockPos pos;
    private long scanAt;
    int errors(){return data.get(9)==0?-1:(data.get(7)&0xffff)|(data.get(8)<<16);}
    boolean canIgnite(){
        int state=data.get(3);
        return (state&(2|2048))==2048 && errors()==0 && ((state&8192)!=0 || (state&(1|1024))==(1|1024)
            && Plans.usable(known(),Plans.STEAM) && Plans.usable(known(),Plans.GATE)
            && Plans.usable(known(),Plans.MODULE) && bag.countItem(CORE.get())>0);
    }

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
        this.pos=pos;
        membership=w==null?0:Research.of((ServerLevel)w.getLevel()).parties.revision(inv.player.getUUID());
        if(w!=null)GuideBook.mark(inv.player,desk?GuideBook.DESK_OPEN:GuideBook.MILL_USED);
        addDataSlots(data);
        if(desk){
            addSlot(new Slot(tray,0,24,52){
                @Override public boolean isActive(){return servicing;}
            });
        }else{
            var h=w==null?new ItemStackHandler(3):w.items;
            addSlot(new SlotItemHandler(h,0,45,46));
            addSlot(new SlotItemHandler(h,1,81,46));
            addSlot(new SlotItemHandler(h,2,164,46){
                @Override public boolean mayPlace(ItemStack stack){return false;}
            });
        }
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)
            addSlot(new Slot(inv,9+r*9+c,(desk?69:33)+c*18,(desk?150:128)+r*18));
        for(int c=0;c<9;c++)addSlot(new Slot(inv,c,(desk?69:33)+c*18,desk?208:186));
        sync();
    }

    private void sync(){
        if(station==null)return;
        if(desk){
            ServerLevel level=(ServerLevel)station.getLevel();
            long now=level.getServer().overworld().getGameTime();
            Research.Team t=Research.of(level).get(bag.player.getUUID(),now);
            if(now>=scanAt){
                scanAt=now+10;
                var scan=Gate.check(level,station);
                data.set(7,scan.mismatch()&0xffff);
                data.set(8,scan.mismatch()>>>16);
                data.set(9,scan.errors()<0?0:station.getBlockState().getValue(Machine.FACE).getOpposite().get2DDataValue()+1);
            }
            data.set(0,t.known & 0xffff); data.set(4,t.catalogue() >>> 16);
            var links=Research.of(level).portals;
            data.set(3,(t.machined?1:0)|(links.door(bag.player.getUUID(),false)!=null?2:0)|(links.paid(bag.player.getUUID())?8192:0)|(t.relicCount()<<3)|(t.tested?1024:0)|(t.fromDrawing?4096:0)
                |(level.dimension()==net.minecraft.world.level.Level.OVERWORLD && level.getServer().getLevel(Expedition.VALLEY)!=null?2048:0)
                |(Research.of(level).parties.owns(bag.player.getUUID())?4:0));
            data.set(1,t.job+1);
            data.set(5,t.upgrades() | (t.instant?4:0) | (bag.player.isCreative()?12:0));
            data.set(6,t.waiting+1);
            data.set(2,(int)Math.max(0,t.due-now));
        }else{
            var plan=MillRecipe.find(station.items.getStackInSlot(0));
            data.set(0,plan!=null && plan.key.equals(station.recipe)?station.progress:0);
            data.set(4,station.impulse>0?1:0);
            data.set(1,station.issue());
            data.set(2,station.drive());
            data.set(3,station.rotor().isEmpty()?0:1);
        }
    }
    int known(){return (data.get(0)&0xffff) | (data.get(4)<<16);}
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
            boolean empty=station.rotor().isEmpty();
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(station.toggleRotor(bag,button==INSTALL)),false);
            if(empty && !station.rotor().isEmpty())GuideBook.mark(p,GuideBook.ROTOR_INSTALLED);
            sync();
            return true;
        }
        if(button==REPAIR){
            String msg=FieldTools.repair(bag,research.get(p.getUUID(),now).known,tray.getItem(0));
            tray.setChanged();
            p.closeContainer();
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(msg),false);
            return true;
        }
        if(button==DRAWING_IN || button==STORE || button==TAKE){
            String result=switch(button){
                case DRAWING_IN -> research.recordDrawing(p.getUUID(),now,tray);
                case STORE -> research.deposit(p.getUUID(),now,tray);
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
            return research.submit(p,now,button);
        }
        int mode=button & ~255;
        int i=(button&255)-Plans.COUNT;
        if(i<0 || i>=Plans.MAKE.length)return false;
        var plan=Plans.MAKE[i];
        var team=research.get(p.getUUID(),now);
        if(plan.site()!=WorkSite.RESEARCH || !plan.craft(bag,team.known,mode))return false;
        research.mark(team,GuideBook.production(plan));
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player,int i){
        if(i<0 || i>=slots.size())return ItemStack.EMPTY;
        Slot s=slots.get(i);
        if(!s.hasItem())return ItemStack.EMPTY;
        ItemStack stack=s.getItem(), before=stack.copy();
        int start=desk?1:3;
        boolean moved;
        if(i<start)moved=moveItemStackTo(stack,start,start+36,true);
        else if(!desk && moveItemStackTo(stack,0,2,false))moved=true;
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
