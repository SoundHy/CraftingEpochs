package dev.craftingepochs;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;
import static dev.craftingepochs.TerminalMenu.*;
import static dev.craftingepochs.BenchScreen.*;

final class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
    private int confirm=-1;
    private int page=-1;
    private final CatalogPanel catalog;
    ItemStack lookup(int x,int y){
        if(map!=null)return ItemStack.EMPTY;
        if(page==TREE)return tree.lookup(x,y);
        return page==CATALOG?catalog.lookup(x,y):ItemStack.EMPTY;
    }
    private static final int CATALOG=150,TREE=151,TEAM=152,BACK=153;
    private final TechTree tree;
    private String tip;
    private static final int ZOOM=200, LEFT=201, RIGHT=202, PIN=203, PER_PAGE=5;
    private final TrailMap map;
    private boolean refreshing;
    private record Hit(int x,int y,int width,int action){
        boolean contains(double mx,double my){return mx>=x && mx<x+width && my>=y && my<y+16;}
    }
    private final java.util.List<Hit> buttons=new java.util.ArrayList<>();
    TerminalScreen(TerminalMenu m,Inventory inv,Component title){
        super(m,inv,title);
        map=m.chart==null?null:new TrailMap(m.chart);
        catalog=new CatalogPanel(inv,true);
        tree=new TechTree(inv,null,m);
        imageWidth=map==null?300:246; imageHeight=map==null?236:222;
        if(m.teamPage)switchPage(TEAM);
    }
    @Override protected void renderBg(GuiGraphics g,float f,int mx,int my){
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xff986139);
        g.fill(leftPos+3,topPos+3,leftPos+imageWidth-3,topPos+imageHeight-3,INK);
        for(var s:menu.slots)if(s.isActive())g.fill(leftPos+s.x,topPos+s.y,leftPos+s.x+16,topPos+s.y+16,0xff9c8869);
    }
    private void button(GuiGraphics g,int x,int y,int width,int id,String label,int mx,int my){
        if(label.isEmpty())return;
        Hit hit=new Hit(x,y,width,id);
        buttons.add(hit);
        boolean over=hit.contains(mx,my);
        g.fill(x,y,x+width,y+16,confirm==id?0xffac5433:over?0xff4b6860:0xff142829);
        center(g,font,confirm==id?"确认":label,x+width/2,y+4,over?GOLD:PAPER);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        int x=mx-leftPos,y=my-topPos;
        buttons.clear();
        tip=null;
        if(map!=null){drawMap(g,x,y);return;}
        g.renderItem(new net.minecraft.world.item.ItemStack(Epochs.GUIDE.get()),275,7);
        if(x>=273&&x<294&&y>=6&&y<25)tip="工匠手册";
        if(page>=0){drawTools(g,x,y);return;}
        var v=menu.view;
        int job=menu.data.get(1)-1;
        int wait=menu.data.get(7)-1, speed=1+(menu.data.get(6)&1);
        String queue=wait>=0?"候补 "+Plans.TECH[wait]:(menu.data.get(6)&2)==0?"单项":"候补空闲";
        g.drawString(font,font.plainSubstrByWidth("T"+menu.data.get(3)+" · "+v.host()+" 的工坊",174),10,10,GOLD,false);
        g.drawString(font,"已学 "+Integer.bitCount(menu.known())+"/"+Plans.COUNT,198,10,MINT,false);
        g.drawString(font,speed+"倍 · "+(job<0?"研究空闲":Plans.TECH[job]+" "+((menu.data.get(2)+19)/20)+"s")+" · "+queue,10,27,PAPER,false);
        g.fill(10,41,290,44,0xff142829);
        if(job>=0)g.fill(10,41,290-280*menu.data.get(2)*speed/(Plans.SECONDS[job]*20),44,MINT);
        int[] actions={TREE,CATALOG,REPAIR,NOTES,TEAM,PACK,MAP};
        String[] labels={"科技树","随身制作","装备维修","录入图纸","团队管理","个人行囊","远征地图"};
        for(int i=0;i<actions.length;i++)button(g,10+i%4*71,52+i/4*21,67,actions[i],labels[i],x,y);
        g.drawString(font,"快捷键可在控制设置中修改",11,100,MINT,false);
        g.drawString(font,"随身背包",11,130,PAPER,false);
    }
    private void team(GuiGraphics g,int x,int y){
        var v=menu.view;
        g.drawString(font,"协作  "+(v.page()+1)+"/"+v.pages(),10,33,GOLD,false);
        if(!v.owner())button(g,83,29,48,LEAVE,"离队",x,y);
        button(g,136,29,42,REFRESH,"刷新",x,y);
        if(v.page()>0)button(g,181,29,26,PREV,"<",x,y);
        if(v.page()+1<v.pages())button(g,210,29,26,NEXT,">",x,y);
        if(v.rows().isEmpty())g.drawString(font,"好友上线后，点刷新即可邀请。",11,62,MINT,false);
        for(int i=0;i<v.rows().size();i++){
            var row=v.rows().get(i);
            int top=48+20*i;
            g.drawString(font,font.plainSubstrByWidth(row.name(),140),10,top+4,PAPER,false);
            button(g,154,top,40,ROWS+i*2,row.primary().label,x,y);
            button(g,196,top,40,ROWS+i*2+1,row.secondary().label,x,y);
        }
        g.drawString(font,confirm<0?"共享队长进度，离队恢复个人档案":"再次点击确认，点空白处取消",10,134,GOLD,false);
    }
    private void switchPage(int next){
        page=next;
        menu.panel=page>=0;
        menu.service=page==REPAIR||page==NOTES;
        catalog.blur();
        buttons.clear();
        confirm=-1;
    }
    @Override public void render(GuiGraphics g,int x,int y,float f){
        super.render(g,x,y,f);
        renderTooltip(g,x,y);
        if(page==CATALOG)catalog.tip(g,x,y);
        if(tip!=null)CatalogPanel.hint(g,font,tip,x,y);
    }
    private void drawTools(GuiGraphics g,int mx,int my){
        button(g,9,7,72,BACK,"返回终端",mx,my);
        String title=switch(page){case TREE->"科技树 · 仅查看";case TEAM->"团队管理";case CATALOG->"随身制作";case REPAIR->"装备维修";default->"录入图纸";};
        g.drawString(font,title,94,11,GOLD,false);
        if(page==TREE){tip=tree.draw(g,font,mx,my);return;}
        if(page==TEAM){team(g,mx,my);return;}
        if(page==CATALOG){catalog.draw(g,mx,my,menu.known());return;}
        var target=menu.tray.getItem(0);
        if(page==REPAIR){
            if(ServicePanel.repair(g,font,target,minecraft.player.getInventory(),menu.known()))
                button(g,10,122,280,page,"确认维修",mx,my);
        }else{
            var reason=ArchivePanel.drawingStatus(target,menu.known(),menu.data.get(1),menu.data.get(7));
            ArchivePanel.drawing(g,font,menu.known(),reason);
            if(reason.isEmpty())button(g,10,122,280,page,"确认录入",mx,my);
        }
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        return page==TREE&&tree.drag((int)x-leftPos,(int)y-topPos)||super.mouseDragged(x,y,b,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        return tree.release((int)x-leftPos,(int)y-topPos)||super.mouseReleased(x,y,b);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        return page==CATALOG && catalog.key(key,scan,mods) || super.keyPressed(key,scan,mods);
    }
    @Override public boolean charTyped(char c,int mods){
        return page==CATALOG && catalog.character(c,mods) || super.charTyped(c,mods);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(page==TREE&&y<topPos+148&&dy!=0){tree.zoom((int)x-leftPos,(int)y-topPos,dy);return true;}
        if(page==CATALOG && y<topPos+148 && dy!=0){catalog.page(dy<0?1:-1);return true;}
        return super.mouseScrolled(x,y,dx,dy);
    }
    @Override protected void containerTick(){
        super.containerTick();
        if(map!=null && menu.data.get(4)!=0 && !refreshing){
            refreshing=true;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,MAP);
        }
    }
    private void drawMap(GuiGraphics g,int x,int y){
        var pins=menu.chart.pins();
        map.draw(g,font,minecraft.level,minecraft.player.blockPosition(),minecraft.player.getYRot());
        int hit=map.hover(x,y);
        if(hit>=0)tip=pinTip(hit);
        int start=map.selected/PER_PAGE*PER_PAGE;
        for(int i=start;i<Math.min(start+PER_PAGE,pins.size());i++){
            var pin=pins.get(i);
            int top=28+(i-start)*19;
            button(g,145,top,91,PIN+i,font.plainSubstrByWidth((pin.portal()?"门 · ":pin.torch()?"火 · ":"旗 · ")+pin.label(),86),x,y);
            if(x>=145&&x<236&&y>=top&&y<top+16)tip=pinTip(i);
            if(i==map.selected)g.renderOutline(145,top,91,16,GOLD);
        }
        if(!pins.isEmpty()){
            if(start>0)button(g,145,126,19,LEFT,"<",x,y);
            if(start+PER_PAGE<pins.size())button(g,217,126,19,RIGHT,">",x,y);
            center(g,font,(map.selected+1)+"/"+pins.size()+(menu.chart.truncated()?"+":""),190,130,MINT);
            g.drawString(font,"白点为你 · 金点朝向",145,147,GOLD,false);
        }
        button(g,10,197,70,REFRESH,"返回终端",x,y);
        button(g,84,197,72,ZOOM,"切换比例",x,y);
        button(g,160,197,76,MAP,"刷新地图",x,y);
    }
    private String pinTip(int i){
        var p=menu.chart.pins().get(i);
        return p.label()+(p.mine()&&!p.torch()&&!p.portal()?" · 右键设置":"");
    }
    @Override public void removed(){
        if(map!=null)map.save();
        tree.save();catalog.save();PageMemory.flush();
        super.removed();
    }
    @Override public boolean mouseClicked(double x,double y,int key){
        if(map==null && key==0 && x>=leftPos+273 && x<leftPos+294 && y>=topPos+5 && y<topPos+24){
            GuideScreen.open(7);return true;
        }
        if(page==TREE && key==0 && tree.click((int)x-leftPos,(int)y-topPos,i->{},p->{}))return true;
        if(page==CATALOG){
            if(y>=topPos+25 && y<topPos+148 && x>=leftPos+6 && x<leftPos+294){
                catalog.click((int)x-leftPos,(int)y-topPos,key,menu.known(),
                    i->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,TOOLS+i));
                return true;
            }
            catalog.blur();
        }
        int hover=-1;
        for(Hit hit:buttons)if(hit.contains(x-leftPos,y-topPos)){hover=hit.action;break;}
        if(map!=null && (key==0||key==1)){
            int hit=hover>=PIN?hover-PIN:map.hover((int)x-leftPos,(int)y-topPos);
            if(hit>=0){
                map.selected=hit;
                var p=menu.chart.pins().get(hit);
                if(key==1 && p.mine() && !p.torch() && !p.portal())
                    minecraft.pushGuiLayer(new FlagScreen(new FieldNetwork.Edit(p.pos(),p.name(),p.color(),p.shape(),p.shared(),menu.containerId)));
                return true;
            }
        }
        if(key!=0||hover<0){confirm=-1;return super.mouseClicked(x,y,key);}
        if(hover==BACK || hover==TREE || hover==TEAM || hover==CATALOG || !menu.panel && (hover==REPAIR||hover==NOTES)){
            if(menu.service && !menu.tray.isEmpty()){
                minecraft.player.displayClientMessage(Component.literal("请先取走槽内物品，或关闭终端自动放回背包"),true);
                return true;
            }
            switchPage(hover==BACK?-1:hover);return true;
        }
        if(map!=null && hover>=ZOOM){
            if(hover==ZOOM)map.zoom=(map.zoom+2)%6;
            else if(hover==LEFT)map.selected-=map.selected%PER_PAGE+PER_PAGE;
            else if(hover==RIGHT)map.selected+=PER_PAGE-map.selected%PER_PAGE;
            else map.selected=hover-PIN;
            return true;
        }
        if((hover>=ROWS||hover==LEAVE)&&confirm!=hover){confirm=hover;return true;}
        confirm=-1;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId,hover);
        return true;
    }
}
