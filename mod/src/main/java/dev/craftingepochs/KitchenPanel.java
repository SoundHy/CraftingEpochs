package dev.craftingepochs;

import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.BenchScreen.*;
import static dev.craftingepochs.Plans.*;

/** Recipe cards are hints only. Vanilla slot handling owns all placement and collection. */
final class KitchenPanel {
    private final CraftMenu menu;
    private final KitchenTray tray;
    private List<Integer> choices=List.of();
    private int selected=-1, lastKnown=-1;
    private String tooltip;

    KitchenPanel(CraftMenu menu){this.menu=menu;tray=menu.kitchen;}
    private void refresh(){
        int known=menu.known();
        if(lastKnown==known)return;
        lastKnown=known;
        choices=tray.recipes.stream().filter(i->MAKE[i].available(known)).toList();
        if(!choices.contains(selected))selected=choices.isEmpty()?-1:choices.getFirst();
    }
    private int card(int x,int y){
        if(x<9 || x>=103 || y<30)return -1;
        int i=(y-30)/26;
        return i<choices.size() && (y-30)%26<24?choices.get(i):-1;
    }
    private boolean button(int x,int y){return x>=110 && x<201 && y>=110 && y<134;}
    private int column(int i,Cost[] costs){return tray.oven && i==costs.length-1?2:i;}
    ItemStack lookup(int x,int y){
        refresh();
        int id=card(x,y);
        if(id>=0)return new ItemStack(MAKE[id].result());
        if(selected>=0 && y>=46 && y<64){
            var costs=MAKE[selected].costs(lastKnown);
            for(int i=0;i<costs.length;i++){
                int left=110+56*column(i,costs);
                if(x>=left && x<left+54)return new ItemStack(costs[i].item());
            }
        }
        return ItemStack.EMPTY;
    }
    boolean click(int x,int y,int b,boolean shift,IntConsumer send){
        refresh();
        int id=card(x,y);
        if(id>=0 && (b==0 || b==1)){
            selected=id;
            if(b==1)CatalogPanel.toggleStar(MAKE[id],menu.bag);
            return true;
        }
        if(selected>=0 && b==0 && button(x,y)){
            if(tray.check(MAKE[selected],lastKnown,menu.hot()).batches()>0)
                send.accept(selected+(shift?BATCH_STACK:0));
            return true;
        }
        return false;
    }

    void draw(GuiGraphics g,Font f,int x,int y){
        refresh();
        tooltip=null;
        String heat=tray.oven?"每次消耗 1 煤炭或木炭":menu.hot()?"营火已点燃":"锅底需要点燃的营火";
        g.drawString(f,heat,106,11,menu.hot()?MINT:GOLD,false);
        int hover=card(x,y);
        for(int i=0;i<choices.size();i++){
            int id=choices.get(i),top=30+i*26;
            var plan=MAKE[id];
            g.fill(9,top,103,top+24,id==selected?0xff43685c:0xff182b2d);
            if(id==hover || id==selected)g.renderOutline(9,top,94,24,id==selected?GOLD:PAPER);
            var icon=new ItemStack(plan.result());
            g.renderItem(icon,13,top+4);
            g.drawString(f,plan.name()+" ×"+plan.count(),32,top+8,id==selected?GOLD:PAPER,false);
            if(CatalogPanel.starred(plan))g.fill(98,top+1,102,top+5,GOLD);
            if(id==hover){
                var food=icon.get(net.minecraft.core.component.DataComponents.FOOD);
                tooltip=plan.name()+(food==null?"":" · 饥饿值 +"+food.nutrition())+" · "+plan.use()+" · 右键收藏";
            }
        }
        if(selected<0){
            g.drawString(f,tray.oven?"先研究陶瓷工艺或远行炊事":"请先研究远行炊事",12,32,GOLD,false);
            return;
        }
        var plan=MAKE[selected];
        var costs=plan.costs(lastKnown);
        g.drawString(f,"手动放料 · 顺序不限",111,31,PAPER,false);
        if(tray.oven)center(g,f,"燃料",246,31,GOLD);
        for(int i=0;i<costs.length;i++){
            int left=110+56*column(i,costs);
            var cost=costs[i];
            int have=cost.inSlots(tray.inputs);
            g.renderItem(new ItemStack(cost.item()),left,46);
            g.drawString(f,have+"/"+cost.count(),left+18,50,have>=cost.count()?MINT:GOLD,false);
            if(x>=left && x<left+54 && y>=46 && y<64)
                tooltip=cost.label()+" · 已放 "+have+" · 每次需要 "+cost.count();
        }
        var check=tray.check(plan,lastKnown,menu.hot());
        boolean ready=check.batches()>0;
        String status=ready && check.batches()>1?"点击做 1 次 · Shift 做 "+check.batches()+" 次":check.hint();
        g.drawString(f,status,111,95,ready?MINT:GOLD,false);
        g.fill(110,110,201,134,ready?GOLD:0xff425754);
        String action=tray.oven?"烘烤":"烹煮";
        center(g,f,action,155,117,ready?INK:PAPER);
        if(ready && button(x,y))g.renderOutline(110,110,91,24,PAPER);
        center(g,f,"成品",230,135,PAPER);
        if(tray.oven)center(g,f,"空瓶",270,135,PAPER);
        if(x>=10 && x<103 && y>=135 && y<147)tooltip="关窗退回剩余材料和成品 · 背包放不下的物品会掉在脚边";
        g.drawString(f,"关窗退回物品",12,136,MINT,false);
    }
    void tip(GuiGraphics g,Font font,int x,int y){CatalogPanel.hint(g,font,tooltip,x,y);}
}
