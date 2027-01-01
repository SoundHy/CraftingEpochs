package dev.craftingepochs;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.Plans.*;

final class BenchScreen extends AbstractContainerScreen<BenchMenu> {
    private int tab;
    static void center(GuiGraphics g,net.minecraft.client.gui.Font f,String text,int x,int y,int color){
        g.drawString(f,text,x-f.width(text)/2,y,color,false);
    }
    @Override public void removed(){
        if(menu.desk){
            PageMemory.put("desk.tab",tab);catalog.save();tree.save();archive.save();gate.save();
        }else PageMemory.put("mill.help",mill.help?1:0);
        PageMemory.flush();super.removed();
    }
    private final MillPanel mill;
    @Override protected void init(){
        super.init();
        positionMill();
    }
    private void positionMill(){
        if(mill!=null)leftPos=Math.min((width-imageWidth)/2,width-imageWidth-(mill.help?MillPanel.WIDTH:0));
    }
    private final CatalogPanel catalog;
    ItemStack lookup(int x,int y){
        if(!menu.desk)return ItemStack.EMPTY;
        if(tab==0)return tree.lookup(x,y);
        return tab==1?catalog.lookup(x,y):ItemStack.EMPTY;
    }
    private final TechTree tree;
    private final GatePanel gate;
    private final ArchivePanel archive;
    private String tip;
    static final int PAPER=0xfff2e2bb, INK=0xff253737, GOLD=0xffffca65, MINT=0xff9de4c8;
    BenchScreen(BenchMenu m,Inventory inv,Component title){
        super(m,inv,title);
        imageWidth=m.desk?300:226; imageHeight=m.desk?236:213;
        tree=m.desk?new TechTree(inv,m,null):null;
        archive=m.desk?new ArchivePanel(m):null;
        gate=m.desk?new GatePanel(m):null;
        mill=m.desk?null:new MillPanel(m);
        catalog=m.desk?new CatalogPanel(inv,false):null;
        if(m.desk){tab=PageMemory.get("desk.tab",0,0,4);m.servicing=tab>=3;}
        else mill.help=PageMemory.get("mill.help",0,0,1)==1;
    }
    @Override public void render(GuiGraphics g,int x,int y,float f){
        super.render(g,x,y,f);
        renderTooltip(g,x,y);
        if(tab==1)catalog.tip(g,x,y);
        else if(tip!=null)CatalogPanel.hint(g,font,tip,x,y);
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
    private void txt(GuiGraphics g,String s,int x,int y,int col){g.drawString(font,s,x,y,col,false);}
    private void bar(GuiGraphics g,int x,int y,int w,int value,int total){
        g.fill(x,y,x+w,y+3,0xff101919);
        g.fill(x,y,x+w*value/total,y+3,0xff62c9aa);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        int x=mx-leftPos, y=my-topPos;
        if(!menu.desk){tip=mill.draw(g,font,x,y);return;}
        tip=null;
        String[] titles={"科技树","配方","时代晋升","图纸遗物","维修"};
        for(int i=0;i<titles.length;i++){
            int x0=8+46*i;
            center(g,font,titles[i],x0+22,11,tab==i?GOLD:PAPER);
            if(tab==i)g.fill(x0,21,x0+44,23,GOLD);
        }
        int job=menu.data.get(1)-1;
        int speed=1+(menu.data.get(5)&1);
        txt(g,job<0?(menu.instant()?"即时":speed+"倍速"):"余"+((menu.data.get(2)+19)/20)+"s",241,11,MINT);
        if(job>=0){
            int total=SECONDS[job]*20/speed;
            bar(g,238,21,33,total-menu.data.get(2),total);
            if(x>=235 && y<25)tip="研发中："+TECH[job]+(menu.data.get(6)>0?" · 候补："+TECH[menu.data.get(6)-1]:"");
        }
        g.renderItem(new ItemStack(Epochs.GUIDE.get()),275,7);
        if(x>=273 && x<294 && y>=6 && y<24)tip="工匠手册";
        switch(tab){
            case 0 -> tip=tree.draw(g,font,x,y);
            case 1 -> catalog.draw(g,x,y,menu.known());
            case 2 -> tip=gate.draw(g,font,x,y);
            case 3 -> archive.draw(g,font);
            case 4 -> {
                boolean ok=ServicePanel.repair(g,font,menu.tray.getItem(0),menu.bag,menu.known());
                button(g,12,121,276,"确认维修",ok);
            }
        }
    }
    private void button(GuiGraphics g,int x,int y,int width,String label,boolean active){
        g.fill(x,y,x+width,y+19,active?GOLD:0xff425754);
        center(g,font,label,x+width/2,y+5,active?INK:PAPER);
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        return menu.desk&&tab==0&&tree.drag((int)x-leftPos,(int)y-topPos)||super.mouseDragged(x,y,b,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        return menu.desk&&tree.release((int)x-leftPos,(int)y-topPos)||super.mouseReleased(x,y,b);
    }
    private void send(int id){minecraft.gameMode.handleInventoryButtonClick(menu.containerId,id);}
    @Override public boolean keyPressed(int key,int scan,int mods){
        return tab==1 && catalog.key(key,scan,mods) || super.keyPressed(key,scan,mods);
    }
    @Override public boolean charTyped(char c,int mods){
        return tab==1 && catalog.character(c,mods) || super.charTyped(c,mods);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(menu.desk && y<topPos+148 && dy!=0){
            if(tab==1)catalog.page(dy<0?1:-1);
            else if(tab==0)tree.zoom((int)x-leftPos,(int)y-topPos,dy);
            return true;
        }
        return super.mouseScrolled(x,y,dx,dy);
    }
    @Override protected boolean hasClickedOutside(double x,double y,int left,int top,int button){
        if(mill!=null && mill.help && x>=left+imageWidth && x<left+imageWidth+MillPanel.WIDTH
            && y>=top && y<top+imageHeight)return false;
        return super.hasClickedOutside(x,y,left,top,button);
    }
    @Override public boolean mouseClicked(double mx,double my,int b){
        int x=(int)mx-leftPos,y=(int)my-topPos;
        if(!menu.desk){
            if(mill.click(x,y,b,this::send)){positionMill();return true;}
        }else if(b==0 && x>=273 && x<294 && y>=6 && y<24){
            GuideScreen.open(tab==2?6:tab==3?8:1);
            return true;
        }else if(b==0 && x>=8 && x<238 && y>=6 && y<24){
            if(menu.servicing && !menu.tray.isEmpty() && (x-8)/46<3){
                minecraft.player.displayClientMessage(Component.literal("请先取走槽内物品，或关闭研发台自动放回背包"),true);
                return true;
            }
            catalog.blur();
            tab=(x-8)/46;
            menu.servicing=tab>=3;
            return true;
        }else if(tab==1){
            if(x>=6 && x<294 && y>=25 && y<148){
                catalog.click(x,y,b,menu.known(),i->send(COUNT+i));
                return true;
            }
            catalog.blur();
        }else if(b==0 && y>=26 && y<148){
            if(tab==0 && tree.click(x,y,this::send,p->{tab=1;catalog.show(p);}))return true;
            if(tab==2 && gate.click(x,y,this::send))return true;
            if(tab==3 && archive.click(x,y,this::send))return true;
            if(tab==4 && x>=12 && x<288 && y>=121 && y<140){
                if(FieldTools.quote(menu.tray.getItem(0),menu.bag,menu.known()).ok())send(BenchMenu.REPAIR);
                return true;
            }
        }
        return super.mouseClicked(mx,my,b);
    }
}
