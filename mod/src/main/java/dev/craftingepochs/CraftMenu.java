package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.Plans.*;

/** A manual job belongs to one open menu. Commit ingredients and output together at the end. */
final class CraftMenu extends AbstractContainerMenu {
    static final int ASSIST=250, CANCEL=251;
    final Inventory bag;
    final BlockPos pos;
    final WorkSite site;
    private final ContainerData data=new SimpleContainerData(7);
    private final int membership;
    private long lastTick, nextAssist;
    private int mode;
    private boolean closed;

    CraftMenu(int id,Inventory inv,RegistryFriendlyByteBuf buf){
        this(id,inv,buf.readBlockPos(),buf.readEnum(WorkSite.class));
    }
    CraftMenu(int id,Inventory inv,BlockPos pos,WorkSite site){
        super(Epochs.CRAFT_MENU.get(),id);
        bag=inv;this.pos=pos.immutable();this.site=site;
        if(inv.player.level() instanceof ServerLevel l){
            membership=Research.of(l).parties.revision(inv.player.getUUID());
            sync(l);
        }else membership=0;
        addDataSlots(data);
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)addSlot(new Slot(inv,9+r*9+c,69+c*18,150+r*18));
        for(int c=0;c<9;c++)addSlot(new Slot(inv,c,69+c*18,208));
    }
    int known(){return (data.get(0)&65535)|(data.get(1)<<16);}
    boolean hot(){return data.get(2)!=0;}
    int job(){return data.get(3)-1;}
    int progress(){return data.get(4);}
    int duration(){return data.get(5);}
    int runs(){return data.get(6);}
    boolean toolWork(){return site==WorkSite.ASSEMBLY || site==WorkSite.FORGE;}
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
        sync(l);
        if(button==CANCEL && job()>=0){clearJob();return true;}
        if(button==ASSIST && job()>=0 && toolWork() && l.getGameTime()>=nextAssist && bag.countItem(Epochs.WRENCH.get())>0){
            nextAssist=l.getGameTime()+6;
            data.set(4,Math.min(duration()-1,progress()+8));
            l.playSound(null,pos,SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.24f,1.35f);
            return true;
        }
        int id=button&255, batch=button&~255;
        if(job()>=0 || id>=MAKE.length || (batch!=0 && batch!=BATCH_STACK))return false;
        var plan=MAKE[id];
        if(plan.site()!=site || !hot() || !plan.canMake(bag,known()))return false;
        int qty=batch==0?1:plan.stackBatches(bag,known());
        if(qty<1)return false;
        mode=batch;lastTick=l.getGameTime();nextAssist=lastTick;
        data.set(3,id+1);data.set(4,0);data.set(5,site.ticks+Math.min(60,2*(qty-1)));data.set(6,qty);
        return true;
    }
    private void clearJob(){
        for(int i=3;i<=6;i++)data.set(i,0);
    }
    @Override public void broadcastChanges(){
        if(bag.player.level() instanceof ServerLevel l)tick(l.getGameTime());
        super.broadcastChanges();
    }
    void tick(long now){
        if(bag.player.level() instanceof ServerLevel l && stillValid(bag.player)){
            var team=sync(l);
            if(job()>=0 && now!=lastTick){
                lastTick=now;
                if(hot())advance(l,team);
            }
        }
    }
    private void advance(ServerLevel l,Research.Team team){
        data.set(4,progress()+1);
        if(!toolWork() && progress()%10==0)
            l.sendParticles(ParticleTypes.POOF,pos.getX()+.5,pos.getY()+1.02,pos.getZ()+.5,2,.12,.03,.12,.008);
        if(progress()<duration())return;
        var plan=MAKE[job()];
        // Inventory can change during the job. Never increase the order or debit a partial batch.
        boolean ok=plan.site()==site && (mode==0 || plan.stackBatches(bag,known())==runs())
            && plan.craft(bag,known(),mode);
        if(ok){
            Research.of(l).mark(team,GuideBook.production(plan));
            l.playSound(null,pos,toolWork()?SoundEvents.ITEM_PICKUP:SoundEvents.FIRE_EXTINGUISH,SoundSource.BLOCKS,.3f,1.25f);
        }
        bag.player.displayClientMessage(Component.literal(ok?"已完成 "+plan.name()+" × "+(plan.count()*runs()):"材料或背包空间已变化，未扣料"),true);
        clearJob();
    }
    @Override public void removed(Player p){closed=true;clearJob();super.removed(p);}
    @Override public ItemStack quickMoveStack(Player p,int i){
        if(i<0 || i>=36)return ItemStack.EMPTY;
        var slot=slots.get(i);var stack=slot.getItem();var before=stack.copy();
        if(stack.isEmpty() || !(i<27?moveItemStackTo(stack,27,36,false):moveItemStackTo(stack,0,27,false)))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,stack);
        return before;
    }
}
