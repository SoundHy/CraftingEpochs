package dev.craftingepochs;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static dev.craftingepochs.BenchScreen.*;

final class CraftScreen extends AbstractContainerScreen<CraftMenu> {
    private final CatalogPanel catalog;
    private final KitchenPanel kitchen;
    ItemStack lookup(int x,int y){
        return kitchen!=null?kitchen.lookup(x,y):catalog.lookup(x,y);
    }
    CraftScreen(CraftMenu m,Inventory inv,Component title){
        super(m,inv,title);
        imageWidth=300;imageHeight=236;
        kitchen=m.kitchen==null?null:new KitchenPanel(m);
        catalog=kitchen==null?new CatalogPanel(inv,false,m):null;
    }
    @Override public void removed(){if(catalog!=null){catalog.save();PageMemory.flush();}super.removed();}
    @Override public void render(GuiGraphics g,int x,int y,float f){
        super.render(g,x,y,f);
        renderTooltip(g,x,y);
        if(kitchen!=null)kitchen.tip(g,font,x,y);else catalog.tip(g,x,y);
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
        if(kitchen!=null){
            kitchen.draw(g,font,mx-leftPos,my-topPos);
            return;
        }
        g.drawString(font,"点击制作 · Shift + 点击最多一组",90,11,MINT,false);
        catalog.draw(g,mx-leftPos,my-topPos,menu.known());
    }
    private void send(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
    @Override public boolean mouseClicked(double mx,double my,int b){
        int x=(int)mx-leftPos,y=(int)my-topPos;
        if(kitchen!=null){
            if(menu.getCarried().isEmpty() && kitchen.click(x,y,b,hasShiftDown(),this::send))return true;
            return super.mouseClicked(mx,my,b);
        }
        if(x>=0 && x<imageWidth && y>=0 && y<149){
            catalog.click(x,y,b,menu.known(),this::send);
            return true;
        }
        catalog.blur();
        return super.mouseClicked(mx,my,b);
    }
    @Override public boolean keyPressed(int k,int scan,int mods){
        return catalog!=null && catalog.key(k,scan,mods)||super.keyPressed(k,scan,mods);
    }
    @Override public boolean charTyped(char c,int mods){
        return catalog!=null && catalog.character(c,mods)||super.charTyped(c,mods);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(catalog!=null && y<topPos+149){catalog.page(dy<0?1:-1);return true;}
        return super.mouseScrolled(x,y,dx,dy);
    }
}
