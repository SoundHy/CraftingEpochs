package dev.craftingepochs;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;

/** Stage one order on private copies. No live slot changes until every input and output fits. */
final class MaterialOrder {
    private final Inventory bag;
    private final SimpleContainer main = new SimpleContainer(36);
    private SimpleContainer pack;

    private MaterialOrder(Inventory bag){
        this.bag=bag;
        for(int i=0;i<36;i++)main.setItem(i,bag.getItem(i).copy());
    }

    private static int take(SimpleContainer source,Plans.Cost cost,int need){
        for(int i=0;i<source.getContainerSize() && need>0;i++){
            var stack=source.getItem(i);
            if(cost.match(stack))need-=source.removeItem(i,need).getCount();
        }
        return need;
    }

    private boolean reserve(Plans.Cost cost,int runs){
        int need=take(main,cost,cost.count()*runs);
        if(need==0)return true;
        if(pack==null){
            var contents=TravelPack.materials(bag.player);
            if(contents==ItemContainerContents.EMPTY)return false;
            pack=new SimpleContainer(bag.player.getData(TravelPack.SIZE));
            contents.copyInto(pack.getItems());
        }
        return take(pack,cost,need)==0;
    }

    static boolean pay(Inventory bag,Plans.Cost... costs){
        var order=new MaterialOrder(bag);
        for(var cost:costs)if(!order.reserve(cost,1))return false;
        return order.commit();
    }

    static MaterialOrder prepare(Inventory bag,Plans.Product plan,int known,int runs){
        var order=new MaterialOrder(bag);
        var output=new ItemStack(plan.result(),plan.count());
        if(plan.upgrade()){
            var base=plan.base()[0];
            if(base.have(bag)!=1)return null;
            var original=base.first(bag);
            if(original.isEmpty())return null;
            output=original.transmuteCopy(plan.result(),1);
        }
        for(var cost:plan.costs(known)){
            if(plan.retained(cost,known)){
                if(cost.have(bag)<cost.count())return null;
            }else if(!order.reserve(cost,runs))return null;
        }
        int max=output.getMaxStackSize();
        for(int left=output.getCount()*runs;left>0;left-=max)
            if(!order.main.addItem(output.copyWithCount(Math.min(left,max))).isEmpty())return null;
        return order;
    }

    boolean commit(){
        var player=bag.player;
        if(player.level().isClientSide || !player.isAlive() || player.isSpectator() || player.containerMenu instanceof PackMenu)return false;
        for(int i=0;i<36;i++){
            var next=main.getItem(i);
            if(!ItemStack.matches(bag.getItem(i),next))bag.setItem(i,next);
        }
        if(pack!=null)player.setData(TravelPack.CONTENTS,ItemContainerContents.fromItems(pack.getItems()));
        bag.setChanged();
        return true;
    }
}
