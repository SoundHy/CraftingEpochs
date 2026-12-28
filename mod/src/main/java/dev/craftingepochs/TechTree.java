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
            X[id]=270+(2*i-LEVELS[r].length+1)*35;
            Y[id]=r*34;
        }
    }
    private static int needs(int i){return i==MACHINING?48:REQUIRES[i];}
    private final Inventory bag;
    private final BenchMenu desk;
    private final TerminalMenu terminal;
    private int offsetX,offsetY,pick,startX,startY,originX,originY;
    private boolean pressed,dragged;
    TechTree(Inventory bag,BenchMenu desk,TerminalMenu terminal){
        this.bag=bag;this.desk=desk;this.terminal=terminal;select(0);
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
        if(!desk.creative())for(var c:STUDY[pick])if(c.have(bag)<c.count())return "还缺"+(c.count()-c.have(bag))+"个"+c.label();
        return "";
    }
    private void pan(int x,int y){offsetX=Math.clamp(x,-406,20);offsetY=Math.clamp(y,-162,31);}
    private void select(int id){pick=id;pan(79-X[id],58-Y[id]);}
    private int order(){for(int i=0;i<COUNT;i++)if(STUDY_ORDER[i]==pick)return i;return 0;}
    void step(int delta){select(STUDY_ORDER[Math.floorMod(order()+delta,COUNT)]);}
    private int x(int id){return offsetX+X[id];}
    private int y(int id){return offsetY+Y[id];}
    private boolean inside(int x,int y){return x>=8&&x<151&&y>=26&&y<130;}
    private int at(int mx,int my){
        if(inside(mx,my))for(int i=0;i<COUNT;i++)if(Math.abs(mx-x(i))<33&&my>=y(i)&&my<y(i)+17)return i;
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
    private Product product(int x,int y){
        if(x<157||x>=290||y<43||y>=115)return null;
        int idx=(y-43)/18*7+(x-157)/19;
        for(var p:MAKE)if(p.tech()==pick&&idx--==0)return p;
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
            int a=x(parent),b=x(id),from=y(parent)+17,to=y(id),bend=from+6+id%5;
            int color=highlight?GOLD:0xff516863;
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
            if(x< -26||x>184||y<9||y>=130)continue;
            boolean learned=learned(id),ready=missing(id).isEmpty(),paper=id==MACHINING&&drawing();
            int color=learned?!usable(known(),id)?0xff944f3b:paper?0xff455993:0xff286459:
                id==job()?0xff366c95:id==waiting()?0xff654f87:ready?0xff825831:0xff394544;
            String prefix=learned?paper?"图":"✓":id==job()?"▶":id==waiting()?"…":"";
            g.fill(x-32,y,x+32,y+17,color);
            if(pick==id||hover==id)g.renderOutline(x-32,y,64,17,pick==id?GOLD:PAPER);
            g.drawCenteredString(f,prefix+TECH[id],x,y+4,learned?MINT:PAPER);
        }
        g.disableScissor();
        g.drawCenteredString(f,"<   拖动查看  "+(order()+1)+"/"+COUNT+"   >",79,135,GOLD);
        g.drawString(f,TECH[pick],157,29,GOLD,false);
        int speed=1+((desk!=null?desk.data.get(5):terminal.data.get(6))&1);
        boolean paid=learned(pick)||pick==job()||pick==waiting();
        if(!learned(pick))g.drawString(f,pick==job()?"余"+(((desk!=null?desk.data:terminal.data).get(2)+19)/20)+"s":
            instant()&&pick!=waiting()?"即时":SECONDS[pick]/speed+" 秒",237,29,MINT,false);
        int count=0;
        for(var p:MAKE)if(p.tech()==pick){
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
        g.drawCenteredString(f,reason.isEmpty()?job()>=0&&!instant()?"预付排队":"开始研究":reason,223,126,reason.isEmpty()?INK:PAPER);
        if(hover>=0){
            var parents=new java.util.StringJoiner(hover==MACHINING?"或":"、");
            for(int i:STUDY_ORDER)if((needs(hover)&(1<<i))!=0)parents.add(TECH[i]);
            return TECH[hover]+" · "+(status(hover).isEmpty()?"前置满足":status(hover))+
                (parents.length()>0?" · 前置 "+parents:"")+" · "+UNLOCK[hover];
        }
        Product p=product(mx,my);
        return p==null?null:p.name()+" · "+p.category().title+" · "+p.use()+(p.available(known())?"":" · 未解锁");
    }
}
