package dev.craftingepochs;

import net.minecraft.client.gui.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;
import static dev.craftingepochs.Plans.*;
import static dev.craftingepochs.BenchScreen.*;

/** The two menus share a graph. Only a physical desk can submit the selected node. */
final class TechTree {
    private static final int[][] LEVELS={
        {0},{LEATHER,1,2,POTTERY},{ARMOR,SURVEY,OPTIMIZE,3,ARMS,ORES,CASTING,HARVEST},
        {ECHO,PROVISIONS,CARGO,4,5,RESEARCH,METALS,BASALT},{MACHINING},{STRUCTURE},{STEAM},{GATE},{MODULE}
    };
    private static final int[] X=new int[COUNT],Y=new int[COUNT];
    static {
        for(int r=0;r<LEVELS.length;r++)for(int i=0;i<LEVELS[r].length;i++){
            int id=LEVELS[r][i];
            X[id]=(2*i-LEVELS[r].length+1)*40;
            Y[id]=r*44;
        }
    }
    private static int needs(int i){return i==MACHINING?48:REQUIRES[i];}
    private final Inventory bag;
    private final BenchMenu desk;
    private final TerminalMenu terminal;
    private int offsetX,offsetY,pick,startX,startY,originX,originY;
    private boolean pressed,dragged;
    private final String prefix;
    private int scale;
    private static final int[] ZOOM={35,55,75,100,125,150};
    private static final net.minecraft.world.level.ItemLike[] ICONS={
        Epochs.TERMINAL,Epochs.SHAFT,Epochs.FITTING,Epochs.GEAR,Epochs.WHEEL,Epochs.WIND,Epochs.BLANK,
        net.minecraft.world.item.Items.STONE_BRICKS,Epochs.CORE,net.minecraft.world.item.Items.BRICK,Epochs.PACK,
        Epochs.RATION,Epochs.FLAG,Epochs.PIPE,net.minecraft.world.item.Items.RAW_COPPER,Epochs.BEARING,
        net.minecraft.world.item.Items.PISTON,Epochs.RIG,Epochs.DEPOT,Epochs.SPEED_KIT,Epochs.DAGGER,
        Epochs.HUNTER_CHESTPLATE,Epochs.THERMAL,Epochs.RECALL,Epochs.TERRACE,Epochs.WRENCH};
    void save(){
        PageMemory.put(prefix+"pick",pick);PageMemory.put(prefix+"zoom",scale);
        PageMemory.put(prefix+"x",offsetX);PageMemory.put(prefix+"y",offsetY);
    }
    TechTree(Inventory bag,BenchMenu desk,TerminalMenu terminal){
        this.bag=bag;this.desk=desk;this.terminal=terminal;
        prefix=desk==null?"kit.tree.":"desk.tree.";
        scale=PageMemory.get(prefix+"zoom",3,0,ZOOM.length-1);
        select(PageMemory.get(prefix+"pick",0,0,COUNT-1));
        pan(PageMemory.get(prefix+"x",offsetX,-1000,1000),PageMemory.get(prefix+"y",offsetY,-1000,1000));
    }
    private int known(){return desk!=null?desk.known():terminal.known();}
    private int job(){return (desk!=null?desk.data:terminal.data).get(1)-1;}
    private int waiting(){return desk!=null?desk.data.get(6)-1:terminal.data.get(7)-1;}
    private boolean drawing(){return desk!=null?(desk.data.get(3)&4096)!=0:(terminal.data.get(6)&4)!=0;}
    private boolean made(){return desk!=null?(desk.data.get(3)&1)!=0:(terminal.data.get(6)&8)!=0;}
    private boolean tested(){return desk!=null?(desk.data.get(3)&1024)!=0:(terminal.data.get(6)&16)!=0;}
    private boolean instant(){return desk!=null?desk.instant():(terminal.data.get(6)&32)!=0;}
    private boolean learned(int id){return (known()&(1<<id))!=0;}
    private String missing(int id){
        if((id==MACHINING||id==STRUCTURE||id==GATE)&&!Plans.ready(known(),MACHINING))return "需水力或风力";
        for(int i:STUDY_ORDER)if((REQUIRES[id]&(1<<i))!=0&&!learned(i))return "先研究"+TECH[i];
        if((id==STRUCTURE||id==GATE)&&!made())return "需自产精密件";
        if(id==GATE&&!tested())return "需取出耐压铜管";
        return "";
    }
    private String status(int id){
        if(learned(id)){
            if(id==MACHINING&&!usable(known(),id))return "已掌握 · 缺风力或水力";
            return id==MACHINING&&drawing()?"已掌握 · 图纸录入":"已掌握";
        }
        if(job()==id)return "正在研究";
        if(waiting()==id)return "已排队";
        return missing(id);
    }
    private String action(){
        String reason=status(pick);
        if(!reason.isEmpty())return reason;
        if(desk==null)return "请到研发台研究";
        if(!instant()&&job()>=0){
            if((desk.data.get(5)&2)==0)return "研究进行中";
            if(waiting()>=0)return "队列已满";
        }
        if(!desk.creative())for(var c:STUDY[pick])if(c.have(bag)<c.count())return "缺少原料";
        return "";
    }
    private int scaled(int value){return Math.round(value*ZOOM[scale]/100f);}
    private int half(){return scale==0?7:scale==1?10:scaled(35);}
    private int height(){return scale==0?14:scale==1?20:scaled(22);}
    private void pan(int x,int y){
        offsetX=Math.clamp(x,79-scaled(280),79+scaled(280));offsetY=Math.clamp(y,70-scaled(352),70);
    }
    void zoom(int mx,int my,double dy){
        if(!inside(mx,my)){step(dy<0?1:-1);return;}
        int prev=ZOOM[scale];
        scale=Math.clamp(scale+(dy>0?1:-1),0,ZOOM.length-1);
        pan(mx-Math.round((mx-offsetX)*ZOOM[scale]/(float)prev),my-Math.round((my-offsetY)*ZOOM[scale]/(float)prev));
    }
    private void select(int id){pick=id;pan(79-scaled(X[id]),66-scaled(Y[id]));}
    private int order(){for(int i=0;i<COUNT;i++)if(STUDY_ORDER[i]==pick)return i;return 0;}
    void step(int delta){select(STUDY_ORDER[Math.floorMod(order()+delta,COUNT)]);}
    private int x(int id){return offsetX+scaled(X[id]);}
    private int y(int id){return offsetY+scaled(Y[id]);}
    private boolean inside(int x,int y){return x>=8&&x<151&&y>=26&&y<130;}
    private int at(int mx,int my){
        if(inside(mx,my))for(int i=0;i<COUNT;i++)if(Math.abs(mx-x(i))<=half()&&my>=y(i)&&my<y(i)+height())return i;
        return -1;
    }
    boolean drag(int x,int y){
        if(!pressed)return false;
        dragged|=Math.abs(x-startX)+Math.abs(y-startY)>3;
        if(dragged)pan(originX+x-startX,originY+y-startY);
        return true;
    }
    boolean release(int x,int y){
        if(!pressed)return false;
        pressed=false;
        int id=at(x,y);
        if(!dragged&&id>=0)select(id);
        return true;
    }
    ItemStack lookup(int x,int y){
        var p=product(x,y);
        return p==null?ItemStack.EMPTY:new ItemStack(p.result());
    }
    private Product product(int x,int y){
        if(x<157||x>=290||y<43||y>=115)return null;
        int idx=(y-43)/18*7+(x-157)/19;
        for(var p:MAKE)if(p.tech()==pick && (p.result()!=Epochs.HONEY_LOAF || (known()&HONEY_KNOWN)!=0)&&idx--==0)return p;
        return null;
    }
    boolean click(int x,int y,java.util.function.IntConsumer send,java.util.function.Consumer<Product> show){
        if(inside(x,y)){
            pressed=true;dragged=false;startX=x;startY=y;originX=offsetX;originY=offsetY;
            return true;
        }
        if(x>=8&&x<151&&y>=130&&y<147){step(x<79?-1:1);return true;}
        if(x>=155&&x<292&&y>=121&&y<140){
            if(desk!=null&&action().isEmpty())send.accept(pick);
            return true;
        }
        var p=product(x,y);
        if(p!=null && desk!=null && p.available(known()))show.accept(p);
        return p!=null;
    }
    private void edges(GuiGraphics g,int id,boolean highlight){
        for(int parent=0;parent<COUNT;parent++)if((needs(id)&(1<<parent))!=0 && (parent==pick||id==pick)==highlight){
            int a=x(parent),b=x(id),from=y(parent)+height(),to=y(id),bend=from+Math.max(2,(scaled(44)-height())/2)+(scale>1?parent%3*2-2:0);
            int color=highlight?(id==pick?GOLD:MINT):0xff709390;
            if(highlight){
                g.fill(a-1,from,a+2,bend+1,color);
                g.fill(Math.min(a,b),bend-1,Math.max(a,b)+1,bend+2,color);
                g.fill(b-1,bend,b+2,to,color);
                g.fill(b-3,to-4,b+4,to-3,color);g.fill(b-2,to-3,b+3,to-2,color);
            }
            g.fill(a,from,a+1,bend+1,color);
            g.fill(Math.min(a,b),bend,Math.max(a,b)+1,bend+1,color);
            g.fill(b,bend,b+1,to,color);
        }
    }
    String draw(GuiGraphics g,Font f,int mx,int my){
        int hover=at(mx,my);
        g.fill(8,26,151,130,0xff142829);
        // 1.21.1 scissor uses screen coordinates, unlike translated container labels.
        int left=Math.round(g.pose().last().pose().m30()),top=Math.round(g.pose().last().pose().m31());
        g.enableScissor(left+8,top+26,left+151,top+130);
        for(int i=0;i<COUNT;i++)edges(g,i,false);
        for(int i=0;i<COUNT;i++)edges(g,i,true);
        for(int id=0;id<COUNT;id++){
            int x=x(id),y=y(id);
            int w=half(),h=height();
            if(x+w<8||x-w>=151||y+h<26||y>=130)continue;
            boolean learned=learned(id),ready=missing(id).isEmpty(),paper=id==MACHINING&&drawing();
            int color=learned?!usable(known(),id)?0xff944f3b:paper?0xff455993:0xff20574f:
                id==job()?0xff366c95:id==waiting()?0xff654f87:ready?0xff725032:0xff2c3b40;
            g.fill(x-w,y,x+w,y+h,color);
            g.renderOutline(x-w,y,2*w,h,pick==id?GOLD:hover==id?PAPER:learned?MINT:0xff617773);
            g.pose().pushPose();g.pose().translate(x-w,y,0);
            float z=scale==0?.7f:scale==1?1f:ZOOM[scale]/100f;
            g.pose().scale(z,z,1f);
            g.renderItem(new ItemStack(ICONS[id]),2,scale<=1?2:3);
            if(scale>1)g.drawString(f,TECH[id],20,7,learned?MINT:PAPER,false);
            g.pose().popPose();
        }
        g.disableScissor();
        center(g,f,"<  "+(order()+1)+"/"+COUNT+"   "+ZOOM[scale]+"%  >",79,135,GOLD);
        g.drawString(f,TECH[pick],157,29,GOLD,false);
        int speed=1+((desk!=null?desk.data.get(5):terminal.data.get(6))&1);
        boolean paid=learned(pick)||pick==job()||pick==waiting();
        if(!learned(pick))g.drawString(f,pick==job()?"余"+(((desk!=null?desk.data:terminal.data).get(2)+19)/20)+"s":
            instant()&&pick!=waiting()?"即时":SECONDS[pick]/speed+" 秒",237,29,MINT,false);
        int count=0;
        for(var p:MAKE)if(p.tech()==pick && (p.result()!=Epochs.HONEY_LOAF || (known()&HONEY_KNOWN)!=0)){
            g.renderItem(new ItemStack(p.result()),157+count%7*19,43+count/7*18);count++;
        }
        if(count==0)g.drawString(f,UNLOCK[pick],157,46,MINT,false);
        int yy=count>7?79:66;
        if(!paid){
            if(desk!=null&&desk.creative())g.drawString(f,"创造模式 · 无需材料",157,yy,MINT,false);
            else for(var cost:STUDY[pick]){
                int have=cost.have(bag);
                g.drawString(f,cost.label()+" "+have+"/"+cost.count(),157,yy,have<cost.count()?0xffff9888:MINT,false);
                yy+=12;
            }
        }else if(!learned(pick))g.drawString(f,"已预付研究材料",157,yy,MINT,false);
        else if(pick==OPTIMIZE)g.drawString(f,"原版工具自动节材",157,yy,MINT,false);
        else if(count<=14){
            for(int i:STUDY_ORDER)if((needs(i)&(1<<pick))!=0){
                g.drawString(f,"→ "+TECH[i],157,yy,PAPER,false);
                if((yy+=12)>110)break;
            }
        }
        if(pick==MACHINING&&!Plans.ready(known(),pick))g.drawString(f,"水力、风力二选一",157,104,GOLD,false);
        String reason=action();
        g.fill(155,121,291,140,reason.isEmpty()?GOLD:0xff425754);
        center(g,f,reason.isEmpty()?job()>=0&&!instant()?"预付排队":"开始研究":reason,223,126,reason.isEmpty()?INK:PAPER);
        if(hover>=0){
            var parents=new java.util.StringJoiner(hover==MACHINING?"或":"、");
            for(int i:STUDY_ORDER)if((needs(hover)&(1<<i))!=0)parents.add(TECH[i]);
            return TECH[hover]+" · "+(status(hover).isEmpty()?"前置满足":status(hover))+
                (parents.length()>0?" · 前置 "+parents:"")+" · "+UNLOCK[hover];
        }
        if(inside(mx,my))return "滚轮缩放 · 拖动平移 · 金线指向前置，绿线指向后续";
        Product p=product(mx,my);
        return p==null?null:p.name()+" · "+p.site().title+" · "+p.use()+(p.available(known())?"":" · 未解锁");
    }
}
