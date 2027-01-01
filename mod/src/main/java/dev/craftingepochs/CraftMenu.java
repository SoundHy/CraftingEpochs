package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.Plans.*;

/** One click commits one order on the server, including station, membership and heat checks. */
final class CraftMenu extends AbstractContainerMenu {
    final Inventory bag;
    final BlockPos pos;
    final WorkSite site;
    final KitchenTray kitchen;
    private final ContainerData data=new SimpleContainerData(3);
    private final int membership;
    private boolean closed;

    CraftMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf){
        this(id,inv,buf.readBlockPos(),buf.readEnum(WorkSite.class));
    }
    CraftMenu(int id,Inventory inv,BlockPos pos,WorkSite site){
        super(Epochs.CRAFT_MENU.get(),id);
        bag=inv;this.pos=pos.immutable();this.site=site;
        kitchen=site.kitchen()?new KitchenTray(site):null;
        if(inv.player.level() instanceof ServerLevel l){
            membership=Research.of(l).parties.revision(inv.player.getUUID());
            sync(l);
        }else membership=0;
        addDataSlots(data);
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)addSlot(new Slot(inv,9+r*9+c,69+c*18,150+r*18));
        for(int c=0;c<9;c++)addSlot(new Slot(inv,c,69+c*18,208));
        if(kitchen!=null){
            for(int i=0;i<3;i++)addSlot(kitchen.input(i));
            for(int i=0;i<kitchen.outputs.getContainerSize();i++)addSlot(kitchen.output(i));
        }
    }
    int known(){return (data.get(0)&65535)|(data.get(1)<<16);}
    boolean hot(){return data.get(2)!=0;}
    private Research.Team sync(ServerLevel l){
        var team=Research.of(l).get(bag.player.getUUID(),l.getServer().overworld().getGameTime());
        int known=team.catalogue();
        data.set(0,known&65535);data.set(1,known>>>16);
        data.set(2,site!=WorkSite.KETTLE || CraftStation.heated(l,pos)?1:0);
        return team;
    }
    @Override public boolean stillValid(Player p){
        return !closed && bag.player==p && !p.isSpectator() && p.isAlive() && p.canInteractWithBlock(pos,4)
            && p.level().getBlockState(pos).getBlock() instanceof CraftStation station && station.site==site
            && (!(p.level() instanceof ServerLevel l) || Research.of(l).parties.revision(p.getUUID())==membership);
    }
    @Override public boolean clickMenuButton(Player p,int button){
        if(!(p.level() instanceof ServerLevel l) || !stillValid(p) || button<0)return false;
        var team=sync(l);
        int id=button&255, batch=button&~255;
        if(id>=MAKE.length || (batch!=0 && batch!=BATCH_STACK))return false;
        var plan=MAKE[id];
        if(plan.site()!=site || !hot())return false;
        int qty;
        if(kitchen!=null){
            qty=kitchen.cook(plan,known(),hot(),batch==BATCH_STACK);
            if(qty==0)return false;
        }else{
            qty=batch==0?1:plan.stackBatches(bag,known());
            if(qty<1 || !plan.craft(bag,known(),batch))return false;
        }
        Research.of(l).mark(team,GuideBook.production(plan));
        l.playSound(null,pos,kitchen!=null?SoundEvents.FIRE_EXTINGUISH:SoundEvents.ITEM_PICKUP,SoundSource.BLOCKS,.24f,1.25f);
        p.displayClientMessage(Component.literal("已制作 "+plan.name()+" × "+(plan.count()*qty)),true);
        broadcastChanges();
        return true;
    }
    @Override public void broadcastChanges(){
        if(!closed && bag.player.level() instanceof ServerLevel l)sync(l);
        super.broadcastChanges();
    }
    @Override public void removed(Player p){
        if(closed)return;
        closed=true;
        super.removed(p);
        if(kitchen!=null && !p.level().isClientSide){
            clearContainer(p,kitchen.inputs);
            clearContainer(p,kitchen.outputs);
        }
    }
    @Override public ItemStack quickMoveStack(Player p,int i){
        if(closed || p!=bag.player || i<0 || i>=slots.size())return ItemStack.EMPTY;
        var slot=slots.get(i);var stack=slot.getItem();var before=stack.copy();
        if(stack.isEmpty())return ItemStack.EMPTY;
        boolean moved;
        if(kitchen!=null){
            // Shift-click is one deliberate stack transfer. Never merge into result slots.
            moved=i<36?moveItemStackTo(stack,36,39,false):moveItemStackTo(stack,0,36,false);
        }else moved=i<27?moveItemStackTo(stack,27,36,false):moveItemStackTo(stack,0,27,false);
        if(!moved)return ItemStack.EMPTY;
        if(stack.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,stack);
        return before;
    }
}
