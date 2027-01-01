package dev.craftingepochs;

import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.*;
import static dev.craftingepochs.Plans.*;

/** A private, temporary set of real slots. Selecting a recipe never moves items. */
final class KitchenTray {
    final SimpleContainer inputs=new SimpleContainer(3);
    final SimpleContainer outputs;
    final WorkSite site;
    final List<Integer> recipes;
    final boolean oven;

    KitchenTray(WorkSite site){
        this.site=site;
        oven=site==WorkSite.OVEN;
        outputs=new SimpleContainer(oven?2:1);
        recipes=IntStream.range(0,MAKE.length).filter(i->MAKE[i].site()==site).boxed().toList();
    }

    boolean accepts(int index,ItemStack stack){
        if(oven && (index==2 || fuel().match(stack)))return index==2 && fuel().match(stack);
        for(int id:recipes)for(var cost:MAKE[id].base())if(cost.match(stack))return true;
        return false;
    }

    Slot input(int index){
        return new Slot(inputs,index,126+56*index,70){
            @Override public boolean mayPlace(ItemStack stack){return accepts(getContainerSlot(),stack);}
        };
    }
    Slot output(int index){
        return new Slot(outputs,index,222+40*index,114){
            @Override public boolean mayPlace(ItemStack stack){return false;}
        };
    }

    record Check(int batches,String hint){}
    private int room(int index,ItemStack product){
        var current=outputs.getItem(index);
        if(!current.isEmpty() && !ItemStack.isSameItemSameComponents(current,product))return 0;
        return (product.getMaxStackSize()-current.getCount())/product.getCount();
    }
    Check check(Product plan,int known,boolean hot){
        if(plan.site()!=site || !plan.available(known))return new Check(0,"尚未解锁");
        if(!hot)return new Check(0,"请点燃锅底的营火");
        var costs=plan.costs(known);
        for(var stack:inputs.getItems()){
            if(stack.isEmpty())continue;
            boolean used=false;
            for(var cost:costs)if(cost.match(stack)){used=true;break;}
            if(!used)return new Check(0,"请取出多余材料或切换配方");
        }
        int runs=room(0,new ItemStack(plan.result(),plan.count()));
        if(runs==0)return new Check(0,"请先取走成品");
        if(plan.result()==Epochs.HONEY_LOAF){
            runs=Math.min(runs,room(1,new ItemStack(Items.GLASS_BOTTLE)));
            if(runs==0)return new Check(0,"请先取走空瓶");
        }
        for(var cost:costs){
            int have=cost.inSlots(inputs);
            if(have<cost.count())return new Check(0,"还需 "+cost.label()+" × "+(cost.count()-have));
            runs=Math.min(runs,have/cost.count());
        }
        return new Check(runs,"材料已齐 · 可做 "+runs+" 次");
    }

    private void put(int index,ItemStack product){
        product.grow(outputs.getItem(index).getCount());
        outputs.setItem(index,product);
    }

    int cook(Product plan,int known,boolean hot,boolean batch){
        int runs=check(plan,known,hot).batches();
        if(runs==0)return 0;
        if(!batch)runs=1;
        // The kitchen recipes have disjoint ingredients. All input and output checks precede payment.
        for(var cost:plan.costs(known))
            new Cost(cost.item(),cost.tag(),cost.count()*runs,cost.label()).take(inputs);
        put(0,new ItemStack(plan.result(),plan.count()*runs));
        if(plan.result()==Epochs.HONEY_LOAF)put(1,new ItemStack(Items.GLASS_BOTTLE,runs));
        return runs;
    }
}
