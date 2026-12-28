package dev.craftingepochs;

import net.minecraft.client.gui.*;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.BenchScreen.*;
import static dev.craftingepochs.Epochs.*;

/** Inventory actions remain server-authoritative. Neither screen treats a relic as a recipe. */
final class ArchivePanel {
    private final BenchMenu menu;
    private boolean relic;
    ArchivePanel(BenchMenu menu){this.menu=menu;}

    static String drawingStatus(ItemStack stack,int known,int job,int waiting){
        if((known&(1<<Plans.MACHINING))!=0)return "已掌握，保留图纸";
        if(job==Plans.MACHINING+1||waiting==Plans.MACHINING+1)return "研究中或已排队，保留图纸";
        if(!stack.is(DRAWING.get()))return "左槽放入机械加工图纸";
        return "";
    }
    static void drawing(GuiGraphics g,Font f,int known,String status){
        boolean ready=Plans.ready(known,Plans.MACHINING);
        g.renderItem(new ItemStack(DRAWING.get()),51,51);
        g.drawString(f,"机械加工图纸 · 村庄宝箱",73,55,GOLD,false);
        g.drawString(f,"录入 1 张，团队直接掌握机械加工。",13,76,PAPER,false);
        g.renderItem(new ItemStack(BLANK.get()),12,87);
        g.drawString(f,ready?"已具备制造精密坯件的动力技术":"精密坯件还需水力或风力，任选其一",34,91,ready?MINT:GOLD,false);
        g.drawString(f,status.isEmpty()?"确认后消耗 1 张，不收研究材料。":status,13,106,MINT,false);
    }
    private String status(){
        return drawingStatus(menu.tray.getItem(0),menu.known(),menu.data.get(1),menu.data.get(6));
    }
    private int stock(){return (menu.data.get(3)>>3)&127;}
    private boolean canStore(){return stock()<64 && menu.tray.getItem(0).is(RELIC.get());}
    private boolean canTake(){return (menu.data.get(3)&4)!=0 && stock()>0 && menu.bag.getFreeSlot()>=0;}
    private void button(GuiGraphics g,Font f,int x,int y,int w,String text,boolean enabled){
        g.fill(x,y,x+w,y+17,enabled?GOLD:0xff405957);
        g.drawCenteredString(f,text,x+w/2,y+4,enabled?INK:PAPER);
    }
    void draw(GuiGraphics g,Font f){
        button(g,f,11,28,137,"技术图纸",!relic);
        button(g,f,152,28,137,"失落文明遗物",relic);
        if(!relic){
            String reason=status();
            drawing(g,f,menu.known(),reason);
            button(g,f,11,122,278,"确认录入团队图纸",reason.isEmpty());
            return;
        }
        g.renderItem(new ItemStack(RELIC.get()),51,51);
        g.drawString(f,"回澜轮 · 团队库存 "+stock()+" / 64",73,55,GOLD,false);
        g.drawString(f,"矿井、地牢或旧泵站可找到。装入加工机提速一倍。",13,76,PAPER,false);
        g.drawString(f,"不可制造。左槽放入实物，每次存取一件。",13,91,PAPER,false);
        boolean owner=(menu.data.get(3)&4)!=0;
        String reason=!owner?"仅队长可以取回":menu.bag.getFreeSlot()<0?"请留出一个背包空位":stock()==0?"尚未存入遗物":"可从团队库存取回";
        g.drawString(f,stock()>=64?"库存已满 · "+reason:reason,13,106,MINT,false);
        button(g,f,11,122,137,"存入一件",canStore());
        button(g,f,152,122,137,"取回一件",canTake());
    }
    boolean click(int x,int y,java.util.function.IntConsumer send){
        if(x<11||x>=289)return false;
        if(y>=28&&y<45){
            if(x<148||x>=152)relic=x>=152;
            return true;
        }
        if(y<122||y>=139)return false;
        if(!relic){if(status().isEmpty())send.accept(BenchMenu.DRAWING_IN);}
        else if(x<148 && canStore())send.accept(BenchMenu.STORE);
        else if(x>=152 && canTake())send.accept(BenchMenu.TAKE);
        return true;
    }
}
