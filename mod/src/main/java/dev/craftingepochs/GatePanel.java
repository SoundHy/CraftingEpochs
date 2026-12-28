package dev.craftingepochs;

import net.minecraft.client.gui.*;
import net.minecraft.core.Direction;
import net.minecraft.world.item.*;
import static dev.craftingepochs.BenchScreen.*;

final class GatePanel {
    private boolean overhead;
    private final BenchMenu menu;
    GatePanel(BenchMenu menu){this.menu=menu;}

    boolean click(int x,int y,java.util.function.IntConsumer send){
        if(x>=9 && x<114 && y>=26 && y<41)overhead=x>=61;
        else if(y>=125 && y<145 && x>=117 && x<202)send.accept(BenchMenu.INSPECT);
        else if(y>=125 && y<145 && x>=206 && x<292 && menu.canIgnite())send.accept(BenchMenu.IGNITE);
        else return false;
        return true;
    }
    private static Item item(Gate.Part part){
        return switch(part){
            case STONE -> Items.STONE_BRICKS;
            case BEAM -> Items.OAK_PLANKS;
            case POST -> Items.OAK_LOG;
            case BOILER -> Epochs.RIG.get().asItem();
            case OPEN -> Items.AIR;
        };
    }
    private void button(GuiGraphics g,Font f,String text,int x,int y,int w,boolean on){
        g.fill(x,y,x+w,y+15,on?GOLD:0xff37524e);
        g.drawCenteredString(f,text,x+w/2,y+3,on?INK:PAPER);
    }
    String draw(GuiGraphics g,Font f,int x,int y){
        int mask=menu.errors(),status=menu.data.get(3);
        boolean done=(status&2)!=0;
        String tip=null;
        button(g,f,"正面",9,26,50,!overhead);
        button(g,f,"俯视",62,26,50,overhead);
        for(int row=0;row<(overhead?1:5);row++)for(int col=0;col<5;col++){
            int h=overhead?0:4-row,idx=h*5+col;
            var part=Gate.part(col-2,h);
            int xx=16+col*18,yy=45+row*18;
            boolean wrong=(mask&(1<<idx))!=0;
            g.fill(xx,yy,xx+17,yy+17,0xff142829);
            g.renderItem(new ItemStack(item(part)),xx,yy);
            if(mask>=0)g.renderOutline(xx,yy,18,18,wrong?0xffff936d:0xff62ba98);
            if(x>=xx&&x<xx+18&&y>=yy&&y<yy+18){
                tip="第"+(h+1)+"层 · "+(part==Gate.Part.OPEN?"留空":part.label);
                if(mask>=0){
                    var back=Direction.from2DDataValue(menu.data.get(9)-1);
                    var pos=menu.pos.relative(back,2).relative(back.getClockWise(),col-2).above(h);
                    tip+=(wrong?" · 待修正 ":" · 正确 ")+pos.toShortString();
                }
            }
        }
        if(overhead){
            g.drawCenteredString(f,"↑",61,65,MINT);
            g.renderItem(new ItemStack(Epochs.DESK.get()),53,81);
            g.drawCenteredString(f,"研发台背后第 2 格",61,104,PAPER);
            g.drawCenteredString(f,"底层与台底齐平",61,118,PAPER);
        }
        g.drawCenteredString(f,mask<0?"无法检查":mask==0?"结构完整":"红框待改 "+Integer.bitCount(mask)+" 处",61,136,mask==0?MINT:GOLD);
        g.drawString(f,"百工之门 · 手工业 → 蒸汽",119,29,GOLD,false);
        int cores=menu.bag.countItem(Epochs.CORE.get());
        boolean[] ok={(status&1)!=0,(status&1024)!=0,Plans.usable(menu.known(),Plans.GATE)&&Plans.usable(menu.known(),Plans.STEAM),
            Plans.usable(menu.known(),Plans.MODULE),cores>0,mask==0};
        String[] labels={"本队生产精密件","从锅炉取出耐压铜管","研究百工之门与蒸汽原理","研究蒸汽核心","背包内蒸汽核心 "+cores+"/1","完成左侧结构"};
        for(int i=0;i<6;i++){
            boolean met=ok[i] || done&&i<5;
            g.drawString(f,(met?"✓ ":"○ ")+(done&&i==4?"已点火，无需再交核心":labels[i]),119,44+12*i,met?MINT:PAPER,false);
        }
        String hint=done?"已晋升 · 原门楼完整提供急迫":(status&2048)==0?"需在主世界且河谷可用":(status&4)==0?"请由队长携核心点火":"点火消耗 1 核心，开启河谷";
        g.drawString(f,hint,119,116,GOLD,false);
        button(g,f,"世界投影",117,128,85,true);
        button(g,f,done?"已晋升":"确认点火",206,128,86,menu.canIgnite());
        if(y>=125&&x>=117&&x<202&&y<146)tip="关闭界面并标出每一格 · 火焰表示需修正";
        return tip;
    }
}
