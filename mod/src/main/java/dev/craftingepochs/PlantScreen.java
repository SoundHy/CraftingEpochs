package dev.craftingepochs;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.BenchScreen.*;
import static dev.craftingepochs.Epochs.*;
import static dev.craftingepochs.PlantMenu.Kind;

/** Output icons are previews. The block and the team's vault own all committed items. */
final class PlantScreen extends AbstractContainerScreen<PlantMenu> {
    private final String[] instructions;
    private boolean help;
    private String tip;
    PlantScreen(PlantMenu menu,Inventory inv,Component title){
        super(menu,inv,title);
        imageWidth=226; imageHeight=213;
        help=PageMemory.get("help."+menu.kind,0,0,1)==1;
        instructions=switch(menu.kind){
            case WATER -> new String[]{"挖三格长水沟","在一端倒水","水车放中段","下方必须流水","静水不能驱动","加工机同高度","紧贴水车侧面","只带一台机器"};
            case WIND -> new String[]{"风帆朝向自己","前方留出空气","宽三格深两格","红字标出障碍","加工机同高度","贴侧面或背面","只带一台机器","风水不能叠速"};
            case BOILER -> new String[]{"炉下普通熔炉","保持正在烧炼","侧面紧贴水源","左槽放入铜管","一次用一根管","十秒后点取件","断火断水暂停","已试压装门顶"};
            case DEPOT -> new String[]{"每队一座仓库","仅队长可放置","队员现场存取","接收外地投送","拆除暂停收货","库存跟随团队","重建恢复库存","不跨维度取物"};
            case DISPATCH -> new String[]{"主世界先建仓","左槽放入材料","可收食品原料","拒收工具机器","不收改名物品","整组单向投送","满仓不扣物品","关窗退回余料"};
        };
    }
    @Override public void removed(){
        PageMemory.put("help."+menu.kind,help?1:0);PageMemory.flush();super.removed();
    }
    @Override protected void init(){super.init();align();}
    private void align(){leftPos=Math.min((width-imageWidth)/2,width-imageWidth-(help?MillPanel.WIDTH:0));}
    @Override protected boolean hasClickedOutside(double x,double y,int left,int top,int b){
        if(help && x>=left+226&&x<left+318&&y>=top&&y<top+213)return false;
        return super.hasClickedOutside(x,y,left,top,b);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int x,int y){
        g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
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
    @Override public void render(GuiGraphics g,int x,int y,float delta){
        super.render(g,x,y,delta);renderTooltip(g,x,y);
        if(tip!=null)g.renderTooltip(font,Component.literal(tip),x,y);
    }
    private void line(GuiGraphics g,String s,int y,int color){g.drawCenteredString(font,s,113,y,color);}
    private void flow(GuiGraphics g,int percent){
        g.fill(61,49,150,55,0xff112325);
        g.fill(61,49,61+89*percent/100,55,0xff62c9aa);
        for(int i=0;i<7;i++)g.fill(150+i,45+i,151+i,59-i,GOLD);
    }
    private int action(){
        if(!menu.getCarried().isEmpty())return -1;
        var d=menu.data;
        if(menu.kind==Kind.DISPATCH && d.get(0)==1 && !menu.tray.isEmpty())return PlantMenu.SEND;
        if(menu.kind!=Kind.BOILER||d.get(3)==0)return -1;
        if(d.get(0)==SteamRig.DONE)return PlantMenu.TAKE;
        if(d.get(0)==0&&d.get(1)==1&&d.get(2)==1&&!menu.tray.isEmpty())return PlantMenu.LOAD;
        return -1;
    }
    private void actionButton(GuiGraphics g,String label){
        boolean ready=action()>=0;
        g.fill(24,98,202,118,ready?GOLD:0xff415a56);
        g.drawString(font,label,113-font.width(label)/2,104,ready?INK:PAPER,false);
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        int x=mx-leftPos,y=my-topPos;
        tip=null;
        g.drawString(font,menu.kind.title,13,11,GOLD,false);
        g.renderItem(new ItemStack(GUIDE.get()),201,7);
        if(x>=199&&x<219&&y>=6&&y<24)tip=help?"收起使用说明":"展开使用说明";
        var d=menu.data;
        int state=d.get(0);
        switch(menu.kind){
            case WIND,WATER -> {
                g.renderItem(new ItemStack(menu.kind.block),31,44);
                g.renderItem(new ItemStack(MILL.get()),177,44);
                flow(g,state==2?100:0);
                line(g,switch(state){case 0->"动力不足";case 1->"空转";default->"已连接";},32,MINT);
                var point=menu.pos.offset(d.get(1),d.get(2),d.get(3));
                line(g,state==0?menu.kind==Kind.WIND?"清空迎风面的障碍":"下方需要流动水":state==1?"同高度紧贴加工机":"正在驱动加工机",70,state==2?MINT:GOLD);
                if(state!=1)line(g,point.toShortString(),85,PAPER);
                if(state==2)line(g,"加工进度 "+d.get(4)*100/Workshop.CYCLE+"%",105,MINT);
            }
            case BOILER -> {
                boolean done=state==SteamRig.DONE,hot=d.get(1)==1,water=d.get(2)==1;
                g.drawCenteredString(font,"铜管",39,30,PAPER);
                g.drawCenteredString(font,"耐压铜管",185,30,PAPER);
                g.renderItem(new ItemStack(RATED.get()),177,44);
                flow(g,Math.max(0,state-1)*10);
                line(g,(hot?"炉火正常":"缺炉火")+"   ·   "+(water?"水源正常":"缺水源"),67,hot&&water?MINT:GOLD);
                line(g,d.get(3)==0?"请先研究蒸汽原理":done?"试压合格":state==0?"每根铜管试压 10 秒":
                    (hot&&water?"试压中":"已暂停")+" · 还需 "+(SteamRig.DONE-state)+" 秒",83,PAPER);
                actionButton(g,done?"取出耐压铜管":state>0?"铜管已装入":menu.tray.isEmpty()?"请在左槽放入铜管":"开始试压");
            }
            case DISPATCH -> {
                g.drawCenteredString(font,"原料",39,30,PAPER);
                g.drawCenteredString(font,"主世界仓库",185,30,PAPER);
                g.renderItem(new ItemStack(DEPOT.get()),177,44);
                flow(g,state==1?100:0);
                line(g,switch(state){
                    case 1->"已连接团队仓库";
                    case 2->"仓库余量不足，整组保留";
                    case 3->"仅可从主世界以外投送";
                    default->"请队长在主世界建仓";
                },71,state==1?MINT:GOLD);
                var stack=menu.tray.getItem(0);
                actionButton(g,stack.isEmpty()?"左槽放入材料或食品原料":"整组投送 × "+stack.getCount());
            }
            case DEPOT -> {
                int free=0;
                for(int i=0;i<27;i++)if(!menu.slots.get(i).hasItem())free++;
                line(g,"团队共享 · 余 "+free+" / 27 空格",29,MINT);
                line(g,"外地投送的材料会存入这里",104,PAPER);
            }
        }
        if(help){
            g.fill(226,0,318,213,0xff101e20);
            g.fill(228,2,316,211,0xff294341);
            g.drawCenteredString(font,"使用说明",272,11,GOLD);
            for(int i=0;i<instructions.length;i++)g.drawCenteredString(font,instructions[i],272,34+17*i,i%2==0?PAPER:MINT);
            g.fill(232,184,312,206,0xff142829);
            g.drawCenteredString(font,"翻阅手册",272,191,GOLD);
        }
    }
    @Override public boolean mouseClicked(double mx,double my,int b){
        int x=(int)mx-leftPos,y=(int)my-topPos;
        if(b==0&&x>=199&&x<219&&y>=6&&y<24){help=!help;align();return true;}
        if(help&&x>=226&&x<318&&y>=0&&y<213){
            if(b==0&&y>=184&&y<206)GuideScreen.open(switch(menu.kind){
                case BOILER->5;case WATER,WIND->3;default->9;
            });
            return true;
        }
        if(b==0&&x>=24&&x<202&&y>=98&&y<118){
            int action=action();
            if(action>=0)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
            return true;
        }
        return super.mouseClicked(mx,my,b);
    }
}
