package dev.craftingepochs;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static dev.craftingepochs.TerminalMenu.*;
import static dev.craftingepochs.BenchScreen.*;

final class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
    private int confirm=-1;
    private record Hit(int x,int y,int width,int action){
        boolean contains(double mx,double my){return mx>=x && mx<x+width && my>=y && my<y+16;}
    }
    private final java.util.List<Hit> buttons=new java.util.ArrayList<>();
    TerminalScreen(TerminalMenu m,Inventory inv,Component title){
        super(m,inv,title);
        imageWidth=246; imageHeight=222;
    }
    @Override protected void renderBg(GuiGraphics g,float f,int mx,int my){
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xff986139);
        g.fill(leftPos+3,topPos+3,leftPos+imageWidth-3,topPos+imageHeight-3,INK);
    }
    private void button(GuiGraphics g,int x,int y,int width,int id,String label,int mx,int my){
        if(label.isEmpty())return;
        Hit hit=new Hit(x,y,width,id);
        buttons.add(hit);
        boolean over=hit.contains(mx,my);
        g.fill(x,y,x+width,y+16,confirm==id?0xffac5433:over?0xff4b6860:0xff142829);
        g.drawCenteredString(font,confirm==id?"确认":label,x+width/2,y+4,over?GOLD:PAPER);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        int x=mx-leftPos,y=my-topPos;
        buttons.clear();
        var v=menu.view;
        int job=menu.data.get(1)-1;
        g.drawString(font,font.plainSubstrByWidth("T"+menu.data.get(3)+" · "+v.host()+" 的工坊",160),10,10,GOLD,false);
        g.drawString(font,"已学 "+Integer.bitCount(menu.data.get(0))+"/"+Plans.COUNT,174,10,MINT,false);
        g.drawString(font,job<0?"团队研究队列空闲":"研究 "+Plans.TECH[job]+" · 余 "+((menu.data.get(2)+19)/20)+" 秒",10,27,PAPER,false);
        g.fill(10,41,236,44,0xff142829);
        if(job>=0)g.fill(10,41,236-226*menu.data.get(2)/(Plans.SECONDS[job]*20),44,MINT);
        button(g,10,50,55,NOTES,"录入图纸",x,y);
        button(g,67,50,55,AXE,"制作石斧",x,y);
        button(g,124,50,55,REPAIR,"修理石斧",x,y);
        button(g,181,50,55,PACK,"个人行囊",x,y);
        g.drawString(font,"协作  "+(v.page()+1)+"/"+v.pages(),10,77,GOLD,false);
        if(!v.owner())button(g,83,73,48,LEAVE,"离队",x,y);
        button(g,136,73,42,REFRESH,"刷新",x,y);
        if(v.page()>0)button(g,181,73,26,PREV,"<",x,y);
        if(v.page()+1<v.pages())button(g,210,73,26,NEXT,">",x,y);
        if(v.rows().isEmpty())g.drawString(font,"好友上线后，点刷新即可邀请。",11,108,MINT,false);
        for(int i=0;i<v.rows().size();i++){
            var row=v.rows().get(i);
            int top=95+21*i;
            g.drawString(font,font.plainSubstrByWidth(row.name(),140),10,top+4,PAPER,false);
            button(g,154,top,40,ROWS+i*2,row.primary().label,x,y);
            button(g,196,top,40,ROWS+i*2+1,row.secondary().label,x,y);
        }
        g.drawString(font,"邀请对方加入我方，申请加入对方。",10,183,MINT,false);
        String hint=switch(confirm){
            case REPAIR -> "另一手持受损石斧 · 1 圆石修复 44 耐久";
            case AXE -> "消耗 1 原木和 3 圆石 · 再次点击确认";
            case NOTES -> "录入当前团队档案 · 再次点击确认";
            case -1 -> "入队共享队长进度，离队恢复个人档案。";
            default -> "再次点击确认，点空白处取消。";
        };
        g.drawString(font,hint,10,201,GOLD,false);
    }
    @Override public boolean mouseClicked(double x,double y,int key){
        int hover=-1;
        for(Hit hit:buttons)if(hit.contains(x-leftPos,y-topPos)){hover=hit.action;break;}
        if(key!=0||hover<0){confirm=-1;return super.mouseClicked(x,y,key);}
        if((hover>=ROWS||hover==LEAVE||hover<=REPAIR)&&confirm!=hover){confirm=hover;return true;}
        confirm=-1;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId,hover);
        return true;
    }
}
