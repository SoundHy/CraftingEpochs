package dev.craftingepochs;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.Plans.*;

final class BenchScreen extends AbstractContainerScreen<BenchMenu> {
    boolean make;
    int pick;
    static final int PAPER=0xfff2e2bb, INK=0xff253737, GOLD=0xffffca65, MINT=0xff9de4c8;
    BenchScreen(BenchMenu m,Inventory inv,Component title){
        super(m,inv,title);
        imageWidth=226; imageHeight=213;
    }
    @Override public void render(GuiGraphics g,int x,int y,float f){
        super.render(g,x,y,f);
        renderTooltip(g,x,y);
    }
    @Override protected void renderBg(GuiGraphics g,float f,int x,int y){
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        g.fill(0,0,226,213,0xff101e20);
        g.fill(2,2,224,211,0xff986139);
        g.fill(4,4,222,209,INK);
        g.fill(6,6,220,24,0xff142829);
        for(var s:menu.slots){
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
    private boolean known(int id){return (menu.data.get(0)&(1<<id))!=0;}
    private Cost[] costs(){return make?MAKE[pick].costs():STUDY[pick];}
    private String problem(){
        if(!make && known(pick))return "已掌握";
        int need=make?1<<MAKE[pick].tech():REQUIRES[pick];
        for(int i=0;i<COUNT;i++)if((need&(1<<i))!=0 && !known(i))return "先研究"+TECH[i];
        if(!make && menu.data.get(1)>0)return "队列使用中";
        for(Cost c:costs())if(c.have(menu.source())<c.count())return menu.tray.isEmpty()?"背包材料不足":"投料不足";
        return "";
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        int x=mx-leftPos, y=my-topPos;
        if(!menu.desk){
            txt(g,"河谷加工机     "+(menu.data.get(2)>0?"水力直驱":"手摇驱动"),13,11,GOLD);
            txt(g,"木轴 / 粗铁",28,31,PAPER);
            txt(g,"铁件",79,31,PAPER);
            txt(g,"成品",162,31,MINT);
            txt(g,"+",68,50,PAPER);
            txt(g,">",148,50,GOLD);
            bar(g,104,52,40,menu.data.get(0),Workshop.CYCLE);
            txt(g,switch(menu.data.get(1)){
                case 1 -> "待放料 · 木轴 + 铁件，或只放粗铁";
                case 2 -> "出料受阻 · 请先取走成品";
                default -> "加工进度 "+menu.data.get(0)*100/Workshop.CYCLE+"%";
            },16,73,MINT);
            txt(g,"空手按住正面摇柄，右键侧面放料。",16,90,PAPER);
            txt(g,"水车紧贴侧面，下方通流动水。",16,105,PAPER);
            return;
        }
        int job=menu.data.get(1)-1, left=menu.data.get(2);
        txt(g,"研究",13,11,make?PAPER:GOLD);
        txt(g,"制造",50,11,make?GOLD:PAPER);
        g.fill(make?48:11,21,make?73:36,23,GOLD);
        txt(g,job<0?"T0  ·  队列空闲":TECH[job]+"  "+((left+19)/20)+" 秒",100,11,MINT);
        if(job>=0)bar(g,99,21,114,SECONDS[job]*20-left,SECONDS[job]*20);
        for(int i=0;i<(make?MAKE.length:COUNT);i++){
            int row=27+i*16;
            boolean hover=x>=8&&x<88&&y>=row&&y<row+16;
            g.fill(8,row,88,row+15,i==pick?0xff986139:hover?0xff4b6860:0xff1b3031);
            txt(g,make?MAKE[i].name():(known(i)?"+ ":job==i?"> ":"  ")+TECH[i],12,row+3,
                !make && known(i)?MINT:PAPER);
        }
        String[] unlock={"石斧","木轴","铁件","加工机、漏斗","直驱水车"};
        if(make){
            var p=MAKE[pick];
            g.renderItem(new ItemStack(p.result()),94,27);
            txt(g,p.name()+" ×"+p.count(),114,31,GOLD);
        }else{
            txt(g,SECONDS[pick]+"秒 · "+unlock[pick],94,31,GOLD);
        }
        int row=45;
        for(Cost c:costs()){

            int have=c.have(menu.source());
            txt(g,c.label()+"  "+have+"/"+c.count(),114,row+4,have<c.count()?0xffff9888:MINT);
            row+=18;
        }
        String why=problem();
        boolean hover=x>=94 && x<217 && y>=100 && y<121;
        g.fill(94,100,217,121,why.isEmpty()?(hover?0xffffdd94:GOLD):0xff425754);
        g.drawCenteredString(font,why.isEmpty()?Component.literal((menu.tray.isEmpty()?"背包":"投料")+" · "+(make?"装配":"研究")):Component.literal(why),
            155,106,why.isEmpty()?INK:PAPER);
    }
    @Override public boolean mouseClicked(double mx,double my,int b){
        int x=(int)mx-leftPos,y=(int)my-topPos;
        if(menu.desk && b==0){
            if(x>=8 && x<86 && y>=6 && y<24){make=x>=44;pick=0;return true;}
            if(x>=8 && x<88 && y>=27 && y<27+16*(make?MAKE.length:COUNT)){
                pick=(y-27)/16; return true;
            }
            if(x>=94 && x<217 && y>=100 && y<121 && problem().isEmpty()){
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,pick+(make?COUNT:0));
                return true;
            }
        }
        return super.mouseClicked(mx,my,b);
    }
}
