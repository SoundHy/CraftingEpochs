package dev.craftingepochs;

import net.minecraft.client.gui.*;
import net.minecraft.core.Direction;
import net.minecraft.world.item.*;
import static dev.craftingepochs.BenchScreen.*;

final class GatePanel {
    private boolean overhead=PageMemory.get("door.overhead",0,0,1)==1;
    void save(){PageMemory.put("door.overhead",overhead?1:0);}
    private final BenchMenu menu;
    GatePanel(BenchMenu menu){this.menu=menu;}

    boolean click(int x,int y,java.util.function.IntConsumer send){
        if(x>=9 && x<114 && y>=26 && y<41)overhead=x>=61;
        else if(y>=125 && y<145 && x>=117 && x<202){WorkshopInput.project(menu);send.accept(BenchMenu.INSPECT);}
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
        center(g,f,text,x+w/2,y+3,on?INK:PAPER);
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
            center(g,f,"↑",61,65,MINT);
            g.renderItem(new ItemStack(Epochs.DESK.get()),53,81);
            center(g,f,"研发台背后第 2 格",61,104,PAPER);
            center(g,f,"底层与台底齐平",61,118,PAPER);
        }
        center(g,f,mask<0?"无法检查":mask==0?"结构完整":"红框待改 "+Integer.bitCount(mask)+" 处",61,136,mask==0?MINT:GOLD);
        g.drawString(f,"开启百工之门",119,29,GOLD,false);
        int cores=menu.bag.countItem(Epochs.CORE.get());
        boolean[] ok={(status&1)!=0,(status&1024)!=0,Plans.usable(menu.known(),Plans.GATE)&&Plans.usable(menu.known(),Plans.STEAM),
            Plans.usable(menu.known(),Plans.MODULE),cores>0,mask==0};
        String[] labels={"用加工机做出精密件","从锅炉取出耐压铜管","研究百工之门与蒸汽原理","研究蒸汽核心","带上蒸汽核心 "+cores+"/1","按左图搭好门楼"};
        for(int i=0;i<6;i++){
            boolean met=ok[i] || (status&8192)!=0&&i<5;
            g.drawString(f,(met?"✓ ":"○ ")+((status&8192)!=0&&i==4?"核心已装好":labels[i]),119,44+12*i,met?MINT:PAPER,false);
        }
        String hint=done?"走进自己的门就能前往河谷":(status&2048)==0?"请在主世界搭门":(status&8192)!=0?"重新点火不用再交核心":"第一次点火要用掉一个核心";
        g.drawString(f,hint,119,116,GOLD,false);
        button(g,f,"世界投影",117,128,85,true);
        button(g,f,done?"门已开启":"点火开门",206,128,86,menu.canIgnite());
        if(y>=125&&x>=117&&x<202&&y<146)tip="显示 60 秒虚影 · 蓝色石砖、绿色原木、黄色木板、橙色锅炉、红色请拆除";
        return tip;
    }
}
