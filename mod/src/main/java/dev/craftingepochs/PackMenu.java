package dev.craftingepochs;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Install the same filter on both sides, including quick move, number keys and drag. */
final class PackMenu extends ChestMenu {
    PackMenu(int id,Inventory bag,RegistryFriendlyByteBuf buf){
        this(id,bag,new SimpleContainer(buf.readBoolean()?54:27));
    }
    PackMenu(int id,Inventory bag,Container storage){
        super(Epochs.PACK_MENU.get(),id,bag,storage,storage.getContainerSize()/9);
    }
    @Override protected Slot addSlot(Slot slot){
        if(slot.container instanceof Inventory)return super.addSlot(slot);
        return super.addSlot(new Slot(slot.container,slot.getContainerSlot(),slot.x,slot.y){
            @Override public boolean mayPlace(ItemStack stack){return !stack.is(Epochs.TERMINAL.get());}
        });
    }
    @Override public ItemStack quickMoveStack(Player p,int i){
        if(i<0 || i>=slots.size() || slots.get(i).container instanceof Inventory && slots.get(i).getItem().is(Epochs.TERMINAL.get()))
            return ItemStack.EMPTY;
        return super.quickMoveStack(p,i);
    }
}
