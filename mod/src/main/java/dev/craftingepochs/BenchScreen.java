package dev.craftingepochs;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.Plans.*;

final class BenchScreen extends AbstractContainerScreen<BenchMenu> {
    boolean make, gate, archive;
    static final int PAGE=5;
    int size(){return make?MAKE.length:COUNT;}
    int offset(){return pick/PAGE*PAGE;}
    int pick;
    static final int PAPER=0xfff2e2bb, INK=0xff253737, GOLD=0xffffca65, MINT=0xff9de4c8;
    BenchScreen(BenchMenu m,Inventory inv,Component title){
        super(m,inv,title);
        imageWidth=226; imageHeight=213;
    }
    @Override public void render(GuiGraphics g,int x,int y,float f){
        super.render(g,x,y,f);
        renderTooltip(g,x,y);
        if(menu.desk && make && x>=leftPos+94 && x<leftPos+110 && y>=topPos+27 && y<topPos+43)
            g.renderTooltip(font,new ItemStack(MAKE[pick].result()),x,y);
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
        int id=make?MAKE[pick].tech():pick;
        if(id==MACHINING && known(id) && !Plans.usable(menu.data.get(0),id))return "已学，需水力或风力";
        if(make && known(id) && !MAKE[pick].available(menu.data.get(0)))return "先研究陶瓷工艺";
        if(!make && known(pick))return "已掌握";
        int need=make?1<<MAKE[pick].tech():REQUIRES[pick];
        for(int i=0;i<COUNT;i++)if((need&(1<<i))!=0 && !known(i))return "先研究"+TECH[i];
        if(!make && (pick==MACHINING || pick==GATE) && !Plans.ready(menu.data.get(0),MACHINING))return "需水力或风力";
        if(!make && pick==GATE && (menu.data.get(3)&1)==0)return "需自产精密件";
        if(!make && menu.data.get(1)>0)return "队列使用中";
        for(Cost c:costs())if(c.have(menu.source())<c.count())return menu.tray.isEmpty()?"背包材料不足":"投料不足";
        return "";
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        int x=mx-leftPos, y=my-topPos;
        if(!menu.desk){
            txt(g,"河谷加工机     "+(menu.data.get(2)==2?"风力直驱":menu.data.get(2)==1?"水力直驱":"手摇驱动"),13,11,GOLD);
            txt(g,"原料",43,31,PAPER);
            txt(g,"铁件",79,31,PAPER);
            txt(g,"成品",162,31,MINT);
            txt(g,"+",68,50,PAPER);
            txt(g,">",148,50,GOLD);
            bar(g,104,52,40,menu.data.get(0),Workshop.CYCLE);
            txt(g,switch(menu.data.get(1)){
                case 1 -> "木轴 + 铁件制齿，粗铁或小麦单独放";
                case 2 -> "出料受阻 · 请先取走成品";
                case 3 -> "精密坯件 + 铁件需风力或水力驱动";
                default -> "加工进度 "+menu.data.get(0)*100/Workshop.CYCLE+"%";
            },16,73,MINT);
            txt(g,"空手按住正面摇柄，右键侧面放料。",16,90,PAPER);
            txt(g,menu.slots.get(0).getItem().is(net.minecraft.world.item.Items.WHEAT)?"磨面不耗铁件":"坯件配铁件需直驱",14,107,PAPER);
            g.fill(117,101,216,122,0xff425754);
            txt(g,menu.data.get(3)==0?"装入回澜轮":"卸回澜轮 ×2速",123,107,GOLD);
            return;
        }
        int job=menu.data.get(1)-1, left=menu.data.get(2);
        txt(g,"研究",10,11,make||gate||archive?PAPER:GOLD);
        txt(g,"制造",41,11,make?GOLD:PAPER);
        txt(g,"门楼",71,11,gate?GOLD:PAPER);
        txt(g,"档案",101,11,archive?GOLD:PAPER);
        int tab=archive?100:gate?70:make?40:9;
        g.fill(tab,21,tab+23,23,GOLD);
        txt(g,job<0?((menu.data.get(3)&2)!=0?"T1":"T0")+" · 空闲":TECH[job]+" "+((left+19)/20)+"s",133,11,MINT);
        if(job>=0)bar(g,132,21,82,SECONDS[job]*20-left,SECONDS[job]*20);
        if(archive){
            txt(g,"团队档案 · 回澜轮库存 "+(menu.data.get(3)>>3),10,31,GOLD);
            txt(g,"投料优先",10,49,PAPER);
            txt(g,"空槽读背包",10,65,PAPER);
            txt(g,"仅队长取回",10,84,MINT);
            txt(g,"不解锁配方",10,102,MINT);
            String[] labels={"录入机械图纸","存入回澜轮","取回回澜轮"};
            for(int i=0; i<3;i++){
                int y0=44+26*i;
                g.fill(115,y0,217,y0+21,0xff425754);
                txt(g,labels[i],123,y0+6,i==2&&(menu.data.get(3)&4)==0?0xff99aaaa:PAPER);
            }
            return;
        }
        if(gate){
            txt(g,"台后两格 · 宽五高五",10,30,GOLD);
            txt(g,"底层石砖 ×5",10,45,PAPER);
            txt(g,"两柱原木 ×6",10,59,PAPER);
            txt(g,"门洞 3×3 空",10,73,PAPER);
            txt(g,"顶层板炉板",10,87,PAPER);
            txt(g,"木板4 熔炉1",10,101,PAPER);
            txt(g,(menu.data.get(3)&1)!=0?"精密件已产出":"先用自己的加工机",114,46,MINT);
            txt(g,(menu.data.get(3)&2)!=0?"已晋升，免缴":"背包扣核心 ×1",114,61,GOLD);
            g.fill(114,75,216,95,0xff425754);
            txt(g,"投影并检查",139,81,PAPER);
            g.fill(114,100,216,121,GOLD);
            txt(g,(menu.data.get(3)&2)!=0?"复检门楼":(menu.data.get(3)&4)==0?"请队长点火":"装入核心点火",132,106,INK);
            return;
        }
        int base=offset();
        g.fill(8,108,88,123,0xff425754);
        txt(g,"<    "+(base/PAGE+1)+" / "+((size()+PAGE-1)/PAGE)+"    >",12,111,GOLD);
        for(int i=base;i<Math.min(base+PAGE,size());i++){
            int row=27+(i-base)*16;
            boolean hover=x>=8&&x<88&&y>=row&&y<row+16;
            g.fill(8,row,88,row+15,i==pick?0xff986139:hover?0xff4b6860:0xff1b3031);
            txt(g,make?MAKE[i].name():(known(i)?"+ ":job==i?"> ":"  ")+TECH[i],12,row+3,
                !make && known(i)?MINT:PAPER);
        }

        if(make){
            var p=MAKE[pick];
            g.renderItem(new ItemStack(p.result()),94,27);
            txt(g,p.name()+" ×"+p.count(),114,31,GOLD);
        }else{
            txt(g,SECONDS[pick]+"秒 · "+UNLOCK[pick],94,31,GOLD);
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
        if(!menu.desk && b==0 && x>=117 && x<216 && y>=101 && y<122){
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,menu.data.get(3)==0?BenchMenu.INSTALL:BenchMenu.UNINSTALL);
            return true;
        }
        if(menu.desk && b==0){
            if(x>=8 && x<128 && y>=6 && y<24){
                archive=x>=98;gate=x>=68&&!archive;make=x>=38&&x<68;pick=0;return true;
            }
            if(archive){
                if(x>=115 && x<217 && y>=44 && y<117 && (y-44)%26<21){
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId,BenchMenu.DRAWING_IN+(y-44)/26);
                    return true;
                }
                return super.mouseClicked(mx,my,b);
            }
            if(gate){
                if(x>=114 && x<216 && ((y>=75 && y<95)||(y>=100 && y<121))){
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId,y<95?BenchMenu.INSPECT:BenchMenu.IGNITE);
                    return true;
                }
                return super.mouseClicked(mx,my,b);
            }
            if(x>=8 && x<88 && y>=108 && y<123){
                int next=offset()+(x<48?-PAGE:PAGE);
                if(next>=0 && next<size()) pick=next;
                return true;
            }
            if(x>=8 && x<88 && y>=27 && y<27+16*Math.min(PAGE,size()-offset())){
                pick=offset()+(y-27)/16; return true;
            }
            if(x>=94 && x<217 && y>=100 && y<121 && problem().isEmpty()){
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,pick+(make?COUNT:0));
                return true;
            }
        }
        return super.mouseClicked(mx,my,b);
    }
}
