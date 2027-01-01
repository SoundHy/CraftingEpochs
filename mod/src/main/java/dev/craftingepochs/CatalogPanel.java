package dev.craftingepochs;

import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.Plans.*;
import static dev.craftingepochs.BenchScreen.*;

/** Shared client view. Selection and button IDs refer to the unfiltered server list. */
final class CatalogPanel {
    private static final int GRID=8, PAGE=32;
    private static final Path FILE=Minecraft.getInstance().gameDirectory.toPath().resolve("craftingepochs-favorites.txt");
    private static final Set<String> stars=readStars();
    private final Inventory bag;
    private final String prefix;
    void save(){
        PageMemory.put(prefix+"category",java.util.Arrays.asList(tabs).indexOf(category));
        PageMemory.put(prefix+"selected",selected);
        PageMemory.put(prefix+"stars",favorites?1:0);
        PageMemory.put(prefix+"ready",onlyReady?1:0);
    }
    private final List<Product> products;
    private final Category[] tabs;
    private final EditBox search;
    private final Font font=Minecraft.getInstance().font;
    private Category category=Category.ALL;
    private boolean favorites,onlyReady;
    private int selected=-1,offset;
    private List<Integer> rows=List.of();
    private String tooltip;
    private static Set<String> readStars(){
        try{return new HashSet<>(Files.readAllLines(FILE));}
        catch(IOException ignored){return new HashSet<>();}
    }
    private static String key(Product p){return BuiltInRegistries.ITEM.getKey(p.result().asItem()).toString();}
    static boolean starred(Product p){return stars.contains(key(p));}
    static void toggleStar(Product p,Inventory bag){
        var k=key(p);
        if(!stars.add(k))stars.remove(k);
        try{Files.write(FILE,stars);}catch(IOException e){
            bag.player.displayClientMessage(Component.literal("收藏仅在本次游戏有效"),true);
        }
    }
    private final CraftMenu work;
    private final boolean portable;
    private static Product tracked;
    private static int trackedKnown;
    static boolean tracking(){return tracked!=null;}
    private static int pinTop(){
        // Leave the vanilla tutorial/recipe toast visible without suppressing notifications.
        var toast=Minecraft.getInstance().getToasts().getToast(Toast.class, Toast.NO_TOKEN);
        return toast==null?6:toast.slotCount()*Toast.SLOT_HEIGHT+6;
    }
    static int pinBottom(){return tracked==null?0:pinTop()+29+tracked.costs(trackedKnown).length*12;}
    private static java.lang.ref.WeakReference<Inventory> owner=new java.lang.ref.WeakReference<>(null);
    static void hud(GuiGraphics g){
        var mc=Minecraft.getInstance();
        if(tracked==null || mc.player==null || mc.screen!=null || mc.options.hideGui)return;
        var inv=mc.player.getInventory();
        if(owner.get()!=inv){tracked=null;return;}
        int left=g.guiWidth()-153, top=pinTop(), y=top+5;
        var costs=tracked.costs(trackedKnown);
        g.fill(left,top,left+147,top+29+costs.length*12,0xd2162929);
        g.drawString(mc.font,tracked.name()+" ×"+tracked.count(),left+6,y,GOLD,false);
        g.drawString(mc.font,tracked.site().title,left+6,y+=12,PAPER,false);
        for(var c:costs){
            int have=c.have(inv);
            g.drawString(mc.font,c.label()+" "+have+"/"+c.count(),left+6,y+=12,have<c.count()?0xffffa585:MINT,false);
        }
    }
    private boolean local(Product p){
        return portable || p.site()==(work==null?WorkSite.RESEARCH:work.site);
    }
    CatalogPanel(Inventory inventory,boolean portable){this(inventory,portable,null);}
    CatalogPanel(Inventory inventory,boolean portable,CraftMenu work){
        this.work=work;this.portable=portable;
        bag=inventory;
        products=portable?FieldTools.LIST.stream().map(FieldTools.Entry::plan).toList():List.of(MAKE);
        tabs=portable?new Category[]{Category.ALL,Category.VANILLA,Category.EQUIPMENT}:work==null?Category.values():
            Arrays.stream(Category.values()).filter(c->c==Category.ALL || products.stream().anyMatch(p->p.site()==work.site && p.category()==c)).toArray(Category[]::new);
        search=new EditBox(font,9,45,101,14,Component.literal("物品/材料/用途"));
        search.setHint(Component.literal("物品/材料/用途"));
        search.setMaxLength(24);
        search.setResponder(s->reset());
        prefix=work!=null?"station."+work.site+".":portable?"kit.":"craft.";
        category=tabs[PageMemory.get(prefix+"category",0,0,tabs.length-1)];
        selected=PageMemory.get(prefix+"selected",-1,-1,products.size()-1);
        favorites=PageMemory.get(prefix+"stars",0,0,1)==1;
        onlyReady=PageMemory.get(prefix+"ready",0,0,1)==1;
    }
    void show(Product p){reset();search.setValue("");favorites=onlyReady=false;category=p.category();selected=products.indexOf(p);}
    void reset(){offset=0;selected=-1;lastTick=-1;}
    void blur(){search.setFocused(false);}
    boolean key(int k,int scan,int mods){
        if(!search.isFocused())return false;
        if(k==256 || k==257)blur();else search.keyPressed(k,scan,mods);
        return true;
    }
    boolean character(char c,int mods){return search.isFocused() && search.charTyped(c,mods);}
    private int lastKnown=-1;
    private long lastTick=-1;
    private void refresh(int known){
        long tick=bag.player.level().getGameTime();
        if(lastTick==tick && known==lastKnown)return;
        lastTick=tick;
        lastKnown=known;
        rows=Plans.visible(products,bag,known,category,search.getValue().strip(),p->(work==null || p.site()==work.site)&&(!favorites||stars.contains(key(p)))&&(!onlyReady||p.canMake(bag,known)));
        if(!rows.contains(selected))selected=rows.isEmpty()?-1:rows.getFirst();
        if(selected>=0)offset=rows.indexOf(selected)/PAGE*PAGE;else offset=0;
    }
    void page(int dir){
        int next=offset+dir*PAGE;
        if(next>=0 && next<rows.size()){offset=next;selected=rows.get(next);}
    }
    private int hovered(int x,int y){
        if(x<9 || x>=153 || y<62 || y>=134)return -1;
        int i=offset+(y-62)/18*GRID+(x-9)/18;
        return i<rows.size()?rows.get(i):-1;
    }
    // Match the visible page, including the result and the material rows on the right.
    ItemStack lookup(int x,int y){
        if(search.isFocused() || rows.isEmpty())return ItemStack.EMPTY;
        int index=hovered(x,y);
        if(index>=0)return new ItemStack(products.get(index).result());
        if(selected<0 || x<162 || x>=291)return ItemStack.EMPTY;
        Product p=products.get(selected);
        if(y>=44 && y<60)return new ItemStack(p.result());
        Cost[] costs=p.costs(lastKnown);
        if(y>=62 && y<62+13*costs.length)return new ItemStack(costs[(y-62)/13].item());
        return ItemStack.EMPTY;
    }
    void click(int x,int y,int button,int known,IntConsumer send){
        if(button==0 && search.mouseClicked(x,y,button)){search.setFocused(true);return;}
        blur();
        if(y>=26 && y<42 && x>=9 && x<9+40*tabs.length){
            category=tabs[(x-9)/40];reset();return;
        }
        if(x>=112 && x<132 && y>=44 && y<60){onlyReady=!onlyReady;reset();return;}
        if(x>=133 && x<153 && y>=44 && y<60){favorites=!favorites;reset();return;}
        if(y>=134 && y<148 && x>=9 && x<153){page(x<81?-1:1);return;}
        int i=hovered(x,y);
        if(i>=0){
            selected=i;
            if(button==1){
                toggleStar(products.get(i),bag);
                lastTick=-1;
            }
        }else if(selected>=0 && x>=161 && x<291 && y>=127 && y<146 && button==0){
            var plan=products.get(selected);
            if(!local(plan)){
                tracked=tracked==plan && owner.get()==bag?null:plan;
                owner=new java.lang.ref.WeakReference<>(bag);
                trackedKnown=known;
                return;
            }
            if(work!=null && !work.hot())return;
            int max=plan.batches(bag,known);
            if(max==0)return;
            send.accept(selected+(net.minecraft.client.gui.screens.Screen.hasShiftDown()?BATCH_STACK:0));
        }
    }
    private void label(GuiGraphics g,String s,int x,int y,int color){
        g.drawString(font,s,x,y,color,false);
    }
    void draw(GuiGraphics g,int x,int y,int known){
        refresh(known);
        tooltip=null;
        for(int i=0;i<tabs.length;i++){
            int left=9+i*40;
            g.fill(left,26,left+39,42,tabs[i]==category?0xff99623b:0xff172d30);
            center(g,font,tabs[i].title,left+19,30,tabs[i]==category?GOLD:PAPER);
        }
        search.render(g,x,y,0);
        g.fill(112,44,132,60,onlyReady?0xff99623b:0xff172d30);
        label(g,"✓",117,48,onlyReady?GOLD:MINT);
        if(x>=112 && x<132 && y>=44 && y<60)tooltip=onlyReady?"显示全部已解锁配方":"只看材料充足的配方";
        g.fill(133,44,153,60,favorites?0xff99623b:0xff172d30);
        label(g,favorites?"★":"☆",138,48,GOLD);
        if(x>=133 && x<153 && y>=44 && y<60)tooltip="只看收藏 · 右键物品收藏或取消";
        int hover=hovered(x,y);
        for(int i=0;i<PAGE && i+offset<rows.size();i++){
            int index=rows.get(i+offset),xx=9+i%GRID*18,yy=62+i/GRID*18;
            var p=products.get(index);
            boolean ready=p.canMake(bag,known);
            g.fill(xx,yy,xx+17,yy+17,ready?0xff467360:0xff434949);
            g.renderItem(new ItemStack(p.result()),xx+1,yy);
            if(stars.contains(key(p)))g.fill(xx,yy,xx+4,yy+4,GOLD);
            if(index==selected||index==hover)g.renderOutline(xx,yy,18,18,index==selected?GOLD:PAPER);
            if(index==hover){
                var food=new ItemStack(p.result()).get(net.minecraft.core.component.DataComponents.FOOD);
                String nutrition=food==null?"":" · 饥饿值 +"+food.nutrition();
                tooltip=p.name()+nutrition+" · "+(portable?"便携终端":p.site().title)+" · "+p.use()
                    +(ready?" · 可制作":" · 查看材料")+" · 右键收藏";
            }
        }
        if(rows.isEmpty()){
            label(g,"没有匹配的已解锁配方",12,75,PAPER);
            label(g,onlyReady||favorites?"请尝试取消筛选":"可在研发台查看科技",12,92,MINT);
            return;
        }
        label(g,"<",11,137,GOLD);
        label(g,">",144,137,GOLD);
        center(g,font,(offset/PAGE+1)+"/"+((rows.size()+PAGE-1)/PAGE)+" · "+rows.size()+" 项",81,137,PAPER);
        var p=products.get(selected);
        g.renderItem(new ItemStack(p.result()),162,44);
        label(g,p.name()+" ×"+p.count(),183,48,GOLD);
        int yy=62;
        boolean optimized=p.optimized(known);
        for(Cost cost:p.costs(known)){
            int packed=cost.packed(bag), carried=cost.inSlots(bag), have=carried+packed;
            if(x>=162 && x<291 && y>=yy && y<yy+13)
                tooltip=cost.label()+" · 普通背包 "+carried+" · 旅行背包 "+packed+" · 优先使用普通背包";
            boolean keep=p.retained(cost,known);
            label(g,cost.label()+(keep?"(保留)":"")+" "+have+"/"+cost.count(),163,yy,have<cost.count()?0xffffa585:MINT);
            yy+=13;
        }
        boolean ambiguous=p.upgrade() && p.base()[0].have(bag)>1;
        if(ambiguous)label(g,"随身仅留一件待升级物品",163,113,GOLD);
        else if(p.discount()!=null){
            label(g,optimized?"工具优化已生效":"原版用料 · 可研究节材",163,113,PAPER);
            if(x>=161 && y>=110 && y<126){
                StringJoiner costs=new StringJoiner("  ");
                for(var c:optimized?p.base():p.discount())costs.add(c.label()+"×"+c.count()+(!optimized && p.retained(c,1<<OPTIMIZE)?"(保留)":""));
                tooltip=(optimized?"原版用料 ":"优化后 ")+costs;
            }
        }
        int max=p.stackBatches(bag,known);
        if(!local(p)){
            boolean pinned=tracked==p && owner.get()==bag;
            action(g,161,130,p.site().title+(pinned?" · 取消":" · 追踪"),true);
            if(x>=161 && x<291 && y>=127 && y<146)
                tooltip=p.site().title+" · 点击切换材料追踪"+(p.site().kitchen()?" · 到厨具手动投料，行囊材料请先取出":"");
            return;
        }
        if(work!=null && !work.hot()){
            action(g,161,130,"下方需点燃的营火",false);return;
        }
        boolean noSpace=max==0 && p.canMake(bag,known);
        action(g,161,130,noSpace?"普通背包空间不足":"制作",max>0);
        if(x>=161 && x<291 && y>=127 && y<146)
            tooltip=max==0?(ambiguous?"普通背包与行囊合计只留一件待升级物品":noSpace?"请为成品和返还物腾出位置":"缺少原料"):
                "点击制作 "+p.count()+" 个 · Shift + 点击制作 "+max*p.count()+" 个（最多一组）";
    }
    private void action(GuiGraphics g,int left,int width,String text,boolean enabled){
        g.fill(left,127,left+width,146,enabled?GOLD:0xff425754);
        center(g,font,text,left+width/2,132,enabled?INK:PAPER);
    }
    void tip(GuiGraphics g,int x,int y){
        hint(g,font,tooltip,x,y);
    }

    static void hint(GuiGraphics g,Font font,String tip,int x,int y){
        if(tip==null)return;
        var lines=new ArrayList<net.minecraft.util.FormattedCharSequence>();
        int width=Math.max(80,Math.min(164,g.guiWidth()-32));
        for(String part:tip.split(" · ")){
            var text=Component.literal(part).withStyle(lines.isEmpty()?net.minecraft.ChatFormatting.GOLD:net.minecraft.ChatFormatting.GRAY);
            lines.addAll(font.split(text,width));
        }
        g.renderTooltip(font,lines,x,y);
    }
}
