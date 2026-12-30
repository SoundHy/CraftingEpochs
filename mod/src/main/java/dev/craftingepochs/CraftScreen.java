package dev.craftingepochs;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.Plans.*;

import static dev.craftingepochs.BenchScreen.*;

final class CraftScreen extends AbstractContainerScreen<CraftMenu> {
    private final CatalogPanel catalog;
    CraftScreen(CraftMenu m,Inventory inv,Component title){
        super(m,inv,title);
        imageWidth=300;imageHeight=236;
        catalog=new CatalogPanel(inv,false,m);
    }
    @Override public void removed(){catalog.save();PageMemory.flush();super.removed();}
    @Override public void render(GuiGraphics g,int x,int y,float f){
        super.render(g,x,y,f);
        renderTooltip(g,x,y);
        if(menu.job()<0)catalog.tip(g,x,y);
    }
    @Override protected void renderBg(GuiGraphics g,float f,int x,int y){
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        g.fill(0,0,imageWidth,imageHeight,0xff101e20);
        g.fill(2,2,imageWidth-2,imageHeight-2,0xff986139);
        g.fill(4,4,imageWidth-4,imageHeight-4,INK);
        g.fill(6,6,imageWidth-6,24,0xff142829);
        for(var s:menu.slots){
            if(!s.isActive())continue;
            g.fill(s.x-1,s.y-1,s.x+17,s.y+17,0xff101919);
            g.fill(s.x,s.y,s.x+16,s.y+16,0xff9c8869);
        }
        g.pose().popPose();
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        g.drawString(font,menu.site.title,10,11,GOLD,false);
        int id=menu.job();
        if(id<0){
            String hint=switch(menu.site){
                case KETTLE->menu.hot()?"营火已点燃 · 熄火暂停":"下方需要点燃的营火";
                case OVEN->"每份配方消耗 1 煤或木炭";
                default->"背包带扳手可手动加速";
            };
            g.drawString(font,hint,90,11,menu.hot()?MINT:GOLD,false);
            catalog.draw(g,mx-leftPos,my-topPos,menu.known());
            return;
        }
        var plan=MAKE[id];
        center(g,font,menu.hot()?"制作中 · 关窗取消且不扣料":"已暂停 · 需重新点火",172,11,PAPER);
        g.renderItem(new ItemStack(plan.result()),142,33);
        center(g,font,plan.name()+" ×"+menu.runs()*plan.count(),150,55,GOLD);
        g.fill(48,71,252,78,0xff101919);
        g.fill(48,71,48+204*menu.progress()/Math.max(1,menu.duration()),78,MINT);
        if(menu.toolWork()){
            boolean wrench=menu.bag.countItem(Epochs.WRENCH.get())>0;
            g.fill(48,89,147,110,wrench?GOLD:0xff425754);
            center(g,font,wrench?"扳手加速":"需携带扳手",97,95,wrench?INK:PAPER);
        }
        g.fill(153,89,252,110,0xff874636);
        center(g,font,"取消制作",202,95,PAPER);
        center(g,font,"完成时扣料 · 成品放入背包",150,123,MINT);
    }
    private void send(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
    @Override public boolean mouseClicked(double mx,double my,int b){
        int x=(int)mx-leftPos,y=(int)my-topPos;
        if(x>=0 && x<imageWidth && y>=0 && y<149){
            if(menu.job()<0)catalog.click(x,y,b,menu.known(),this::send);
            else if(b==0 && y>=89 && y<110){
                if(x>=48 && x<147 && menu.toolWork())send(CraftMenu.ASSIST);
                if(x>=153 && x<252)send(CraftMenu.CANCEL);
            }
            return true;
        }
        catalog.blur();
        return super.mouseClicked(mx,my,b);
    }
    @Override public boolean keyPressed(int k,int scan,int mods){
        return menu.job()<0 && catalog.key(k,scan,mods)||super.keyPressed(k,scan,mods);
    }
    @Override public boolean charTyped(char c,int mods){
        return menu.job()<0 && catalog.character(c,mods)||super.charTyped(c,mods);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(menu.job()<0 && y<topPos+149){catalog.page(dy<0?1:-1);return true;}
        return super.mouseScrolled(x,y,dx,dy);
    }
}
