package dev.craftingepochs;

import net.minecraft.client.gui.*;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.BenchScreen.*;
import static dev.craftingepochs.Epochs.*;

final class MillPanel {
    static final int WIDTH=92;
    boolean help;
    private final BenchMenu menu;
    MillPanel(BenchMenu menu){this.menu=menu;}

    boolean click(int x,int y,int button,java.util.function.IntConsumer send){
        if(help && x>=226 && x<226+WIDTH && y>=0 && y<213){
            if(button==0 && y>=184 && y<206)GuideScreen.open(2);
            return true;
        }
        if(button!=0)return false;
        if(x>=199 && x<219 && y>=6 && y<24){help=!help;return true;}
        if(x>=12 && x<214 && y>=94 && y<118){
            if(menu.getCarried().isEmpty())send.accept(menu.data.get(3)==0?BenchMenu.INSTALL:BenchMenu.UNINSTALL);
            return true;
        }
        return false;
    }

    String draw(GuiGraphics g,Font font,int x,int y){
        var plan=MillRecipe.find(menu.slots.get(0).getItem());
        int drive=menu.data.get(2), progress=menu.data.get(0);
        boolean rotor=menu.data.get(3)!=0;
        String tip=null;
        g.drawString(font,"河谷加工机",13,11,GOLD,false);
        g.drawString(font,switch(drive){case 1->"水力直驱";case 2->"风力直驱";default->menu.data.get(4)>0?"手摇中":"手摇待机";},125,11,MINT,false);
        g.renderItem(new ItemStack(GUIDE.get()),201,7);
        if(x>=199 && x<219 && y>=6 && y<24)tip=help?"收起加工说明":"展开配方与操作";
        g.drawString(font,"原料",43,30,PAPER,false);
        g.drawString(font,"铁件",79,30,plan!=null&&!plan.fitting?0xff899591:PAPER,false);
        g.drawString(font,"成品",162,30,MINT,false);
        if(plan==null || plan.fitting)g.drawString(font,"+",68,50,PAPER,false);
        else g.drawString(font,"–",86,50,0xff535955,false);
        g.fill(106,51,145,57,0xff112325);
        g.fill(106,51,106+39*progress/Workshop.CYCLE,57,0xff62c9aa);
        for(int i=0;i<7;i++)g.fill(145+i,47+i,146+i,61-i,GOLD);
        g.drawCenteredString(font,progress*100/Workshop.CYCLE+"%",127,37,PAPER);
        String status=switch(menu.data.get(1)){
            case 1 -> plan==null?"请放入原料":"中槽还需 1 个铁件";
            case 2 -> "出料受阻 · 先取走成品";
            case 4 -> "放置者需研究陶瓷工艺";
            case 3 -> "精密加工需水车或风车直驱";
            default -> drive==0 && menu.data.get(4)==0?"关窗后空手按住正面摇柄右键":"正在加工";
        };
        g.fill(12,68,214,89,0xff192e2f);
        if(plan!=null){
            var output=plan.product();
            g.renderItem(output,18,70);
            g.renderItemDecorations(font,output,18,70);
            if(x>=14&&x<39&&y>=68&&y<89)tip="预计产出 · "+output.getHoverName().getString()+" × "+output.getCount();
        }
        g.drawString(font,status,42,74,menu.data.get(1)>1?GOLD:MINT,false);
        g.fill(12,94,214,118,x>=12&&x<214&&y>=94&&y<118?0xff49605a:0xff354d49);
        g.fill(16,97,34,115,0xff142829);
        if(rotor)g.renderItem(new ItemStack(RELIC.get()),17,98);
        else g.drawString(font,"+",22,102,PAPER,false);
        g.drawString(font,rotor?"回澜轮 · 2 倍速":"遗物槽 · 空",42,102,PAPER,false);
        g.drawString(font,rotor?"卸下":"装回澜轮",159,102,GOLD,false);
        if(x>=12&&x<214&&y>=94&&y<118)tip=menu.getCarried().isEmpty()?"点击从背包装入或卸回背包 · 加工速度翻倍":"请先将手中物品放入背包";
        if(!help)return tip;
        g.fill(226,0,318,213,0xff101e20);
        g.fill(228,2,316,211,0xff294341);
        g.drawCenteredString(font,"加工配方",272,11,GOLD);
        int row=27;
        for(var r:MillRecipe.values()){
            if(r==plan)g.fill(230,row-1,314,row+17,0xff53766b);
            g.renderItem(new ItemStack(r.input),232,row);
            if(r.fitting){
                g.drawString(font,"+",249,row+4,PAPER,false);
                g.renderItem(new ItemStack(FITTING.get()),256,row);
            }
            g.drawString(font,">",277,row+4,GOLD,false);
            var output=r.product();
            g.renderItem(output,290,row);
            g.renderItemDecorations(font,output,290,row);
            if(x>=230 && x<314 && y>=row && y<row+17)
                tip=new ItemStack(r.input).getHoverName().getString()+(r.fitting?" + 铁件":"")+" → "+output.getHoverName().getString()+" × "+r.count+(r==MillRecipe.FINE?" · 仅直驱":"");
            row+=17;
        }
        g.drawString(font,"侧面开窗放料",235,132,PAPER,false);
        g.drawString(font,"正面空手手摇",235,145,PAPER,false);
        g.drawString(font,"精密件仅直驱",235,158,MINT,false);
        g.drawString(font,"风水车贴侧面",235,171,MINT,false);
        g.fill(232,184,312,206,0xff142829);
        g.drawCenteredString(font,"翻阅手册",272,191,GOLD);
        return tip;
    }
}
