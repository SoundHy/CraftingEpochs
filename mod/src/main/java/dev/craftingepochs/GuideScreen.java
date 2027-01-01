package dev.craftingepochs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import static dev.craftingepochs.BenchScreen.*;
import static dev.craftingepochs.GuideBook.Goal.*;

final class GuideScreen extends Screen {
    private record Chapter(String title,ItemLike icon,String[] steps,GuideBook.Goal... goals){
        GuideBook.Goal next(){
            for(var goal:goals)if(!goal.done(progress))return goal;
            return null;
        }
    }
    private static final Chapter[] chapters={
        new Chapter("初入工坊",Epochs.DESK,new String[]{
            "工作台无序合成研发台","1 工作台、1 铁锭、2 木板。",
            "开科技树，交 2 原木、4 圆石。","完成后在配方页选「工业」。",
            "1 原木、1 铜锭、1 纸制作终端。","手册丢失可用纸和木板补做。"},DESK,BASIC,TERMINAL),
        new Chapter("研发与制造",Epochs.TERMINAL,new String[]{
            "研发台用工作台和两原木做装配台。","基础工艺后在装配台造工匠锻造台。",
            "学木材加工，装配台制木轴。","学基础冶金，锻造台打铁件。",
            "交木轴和铁件，研究机械传动。","研发台查配方，点设备名追踪材料。"},WOOD,SHAFT,IRON,FITTING,TRANSMISSION),
        new Chapter("首枚齿轮",Epochs.GEAR,new String[]{
            "装配台组装加工机，备好木轴铁件。","右键侧面，左放木轴，中放铁件。",
            "关窗，空手对正面摇柄按住右键。","约 4 秒出一枚，先做 3 枚。",
            "取走成品再换料。研究水力或风力，","用余下 2 枚齿轮制造对应动力机。"},BUILD_MILL,MILL,GEAR,DRIVE,BUILD_DRIVE),
        new Chapter("自然动力",Epochs.WHEEL,new String[]{
            "同高紧贴加工机。水车下要有流水，","风车正前方留宽 3 格、深 2 格空气。",
            "学机械加工或录入图纸。掌握一种","动力后，用齿轮和铜锭做精密坯件。",
            "左放坯件，中放铁件。由本队放置","的加工机直驱生产，手摇无效。"},PRECISION,BLANK,MADE),
        new Chapter("陶瓷冶金",Epochs.BEARING,new String[]{
            "陶瓷工艺解锁陶模坯，熔炉烧成陶模。","研究金属铸造，在锻造台铸管。",
            "单放粗铜进加工机，磨出铜精砂。","基础冶金后研究矿物加工。",
            "铸造和矿物加工通向高级冶金。","用 2 铜精砂、2 铁件做 2 轴承。"},CLAY,PIPE,ALLOY),
        new Chapter("锅炉试压",Epochs.RIG,new String[]{
            "自产精密件并学高级冶金，研究结构。","烤炉烧耐火砖，装配台组装锅炉。",
            "锅炉下贴正在烧炼的普通熔炉，","侧面同高贴水源，持铜管右键放入。",
            "持续 10 秒，灯亮后右键亲自取管。","做两次，给门楼研究和核心各留一根。"},FRAME,BOILER,PRESSURE),
        new Chapter("百工之门",Epochs.CORE,new String[]{
            "试压后依次研究门楼与蒸汽核心。","主世界研发台背后第 2 格为底中心。",
            "底铺 5 石砖，两侧各立 3 原木。","顶排木板夹已试压的空锅炉。",
            "带核心在「时代晋升」点火。","走进自己的门，前往蒸汽河谷。"},DOOR,CORE,IGNITION),
        new Chapter("远行准备",Epochs.PACK,new String[]{
            "皮革缝制解锁旅行背包。右键终端，","点个人行囊存取，点团队管理组队。",
            "选配方后手动放料，烤炉右槽放煤。","锻造台做铁锅，放点燃的营火上。",
            "野外测绘解锁路标旗帜与信号火把。","右键旗帜改名，在终端地图上查看。"},PACK,MEAL,MAP),
        new Chapter("村庄遗物",Epochs.RELIC,new String[]{
            "村庄宝箱可能有图纸，交终端录入，","或自行研究。矿井和地牢可找回澜轮。",
            "旧泵站入口读铭牌，按提示开阀，","击败精英后在机芯领首次奖励。",
            "研发台「图纸遗物」存实物，队长取。","加工机侧面点遗物槽装入，速度翻倍。"},PUMP,RELIC,ROTOR),
        new Chapter("仓储投送",Epochs.DEPOT,new String[]{
            "机械传动后研究远征仓储。装配台","选工业，做材料仓库和外地投送站。",
            "队长在主世界建仓，队员现场存取。","携投送站去其他维度，放下站点。",
            "主手持材料或食品原料右键整组送回。","满仓时原物保留，不接收工具和机器。"},STORAGE,DEPOT,DELIVERY)
    };
    private static final int W=308,H=220,MAIN=7;
    private static int tracked=-1;
    static boolean tracking(){return tracked>=0;}
    private static long progress;
    private int page;
    private boolean more,standalone;
    private void select(int index){
        if(index!=page)more=false;
        page=index;
    }
    private static String[] details(int page){
        return switch(page){
            case 0 -> new String[]{
                "便携终端 · 邀请队友","双方在线时打开协作，刷新并邀请。",
                "对方确认后，大家共享队长的科技、","研发队列和遗物库。离队恢复原档。",
                "装配台造机械，研发台装模块。","装配、研究和维修可用行囊材料。"};
            case 1 -> new String[]{
                "机械传动后学工坊管理。队长手持","模块右键研发台，全队共享效果。",
                "加速模块让剩余时间减半。队列模块","能再预付一项，预付扣料且不可取消。",
                "配方页右键物品收藏，星标筛选。","下界合金升级只带一把对应钻石工具。"};
            case 2 -> new String[]{
                "左槽单放原料时不会消耗中槽铁件。","小麦出面粉，粗铁出 10 铁粒，",
                "粗铜出 2 铜精砂。下方漏斗可收货。","陶瓷工艺后，1 陶瓦出 2 赤陶瓦。",
                "工匠手套放副手，单次手摇可做一轮。","用扳手右键机器可转向。"};
            case 3 -> new String[]{
                "水车下挖 3 格沟，一端倒水。车放在","中段流水正上方，静水无效。",
                "风帆朝向放置者，前方不放机器。","右键动力机看障碍或目标坐标。",
                "一台动力机只带一台加工机。风水","叠加不加速。断动力可保留加工进度。"};
            case 4 -> new String[]{
                "陶模坯、陶锅坯要用熔炉烧制。","4 铜精砂配 1 木炭可提取 3 铜锭。",
                "农业奇观 · 陶瓷与皮革后学万谷梯田。","铺 3×3 台基，四角干草捆，边中赤陶瓦。",
                "中心放静止水源，正上方放丰收台。","空手右键检查，按提示坐标修正。"};
            case 5 -> new String[]{
                "2 铜管、1 活塞研究蒸汽原理。","试验锅炉再用 2 耐火砖、2 铜管、",
                "1 活塞。断火或断水时暂停。","试压后，耐压铜管不要挪作他用。",
                "用耐火砖、轴承和活塞做蒸汽调节件。","取空锅炉，拆下留给门楼顶部。"};
            case 6 -> new String[]{
                "中央 3×3 留空。完整门楼每隔 3 秒","给附近 32 格的队员刷新急迫。",
                "每人一座。用扳手潜行右键两次","拆下门顶锅炉，换位置免费点火。",
                "走进河谷的门回家，地图上有标记。","遇险可输入 /ce_return。"};
            case 7 -> new String[]{
                "背包里有终端时，B 开行囊，M 看地图。","摆荡钩索按住右键，卷扬可收放。",
                "兵器锻造解锁猎刃背刺和战锤破甲。","护具制作后，猎人吸引牲畜，游侠",
                "强化弓弩，骑士抗击退，轻装跑得快。","吃干粮利于疾跑，炖肉加速挖矿。"};
            case 8 -> new String[]{
                "找青色玻璃顶的旧泵站。非和平难度","空手潜行右键铭牌开始，备好盾剑。",
                "青色进水阀在先，铜色排水阀在后。","击败司阀者，背包留空格再点机芯。",
                "归返后重置守卫和补给。沿水找泵站。","每座仅一件回澜轮，不会随重置再生。"};
            default -> new String[]{
                "下界和末地沿用原版入口。仓库只收","准许的原料，不支持反向取物。",
                "金属铸造后研究玄武岩隔热。","隔热护板放副手，火焰伤害减半。",
                "测绘后学空间定位。回程锚潜行右键","设点，只回同维度已加载的安全位置。"};
        };
    }
    private GuideScreen(int page){super(Component.translatable("item.craftingepochs.field_guide"));this.page=page;}
    // Only an existing menu has already released mouse capture and the use key.
    static void open(int page){
        var mc=Minecraft.getInstance();
        if(mc.screen!=null && !(mc.screen instanceof GuideScreen))mc.pushGuiLayer(new GuideScreen(page));
    }
    static void openFromGame(){
        var mc=Minecraft.getInstance();
        if(mc.screen!=null || mc.player==null || !mc.player.isAlive())return;
        int first=0;
        while(first<MAIN-1 && chapters[first].next()==null)first++;
        var book=new GuideScreen(PageMemory.get("book.page",tracked<0?first:tracked,0,chapters.length-1));
        book.standalone=true;book.more=PageMemory.get("book.details",0,0,1)==1;
        mc.setScreen(book);
    }
    static void receive(GuideBook.State state){
        progress=state.mask();
        if(state.mode()==GuideBook.State.LOGIN)tracked=-1;
        if(state.mode()==GuideBook.State.OPEN)openFromGame();
    }
    private static final String[][] extras=java.util.stream.IntStream.range(0,chapters.length)
        .mapToObj(GuideScreen::details).toArray(String[][]::new);
    // NeoForge restores the parent menu, or calls setScreen(null) for a standalone guide.
    @Override public void onClose(){
        if(standalone){PageMemory.put("book.page",page);PageMemory.put("book.details",more?1:0);PageMemory.flush();}
        if(minecraft.screen==this)minecraft.popGuiLayer();
    }
    @Override public boolean isPauseScreen(){return false;}
    static void hud(GuiGraphics g){
        CatalogPanel.hud(g);
        var mc=Minecraft.getInstance();
        if(tracked<0 || mc.player==null || mc.screen!=null || mc.options.hideGui)return;
        var chapter=chapters[tracked];
        var next=chapter.next();
        int left=6;
        g.fill(left,6,left+132,37,0xd2162929);
        g.fill(left,6,left+2,37,GOLD);
        g.drawString(mc.font,chapter.title,left+7,11,GOLD,false);
        g.drawString(mc.font,next==null?"本章已完成":next.label,left+7,24,MINT,false);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        int left=(width-W)/2,top=(height-H)/2;
        int x=mx-left,y=my-top;
        g.fill(0,0,width,height,0x900e1717);
        g.pose().pushPose();
        g.pose().translate(left,top,0);
        g.fill(0,0,W,H,0xff714327);
        g.fill(2,2,W-2,H-2,INK);
        g.fill(94,4,W-4,H-4,PAPER);
        g.drawCenteredString(font,"工匠手册",47,11,GOLD);
        for(int i=0;i<chapters.length;i++){
            int row=27+18*i;
            boolean hover=x>=5&&x<93&&y>=row&&y<row+18;
            if(i==page||hover)g.fill(5,row,92,row+17,i==page?0xff496961:0xff324b48);
            if(i==tracked)g.fill(5,row,7,row+17,GOLD);
            g.drawString(font,chapters[i].next()==null?"✓":String.valueOf(i+1),10,row+4,chapters[i].next()==null?MINT:GOLD,false);
            g.drawString(font,chapters[i].title,27,row+4,i==page?GOLD:PAPER,false);
        }
        var c=chapters[page];
        g.renderItem(new ItemStack(c.icon),103,10);
        g.drawString(font,c.title,125,14,INK,false);
        g.drawString(font,page<MAIN?"主线":"选修",189,14,0xff965025,false);
        g.fill(222,9,276,27,x>=222&&x<276&&y>=9&&y<27?0xff497066:INK);
        g.drawCenteredString(font,more?"看步骤":"看详解",249,14,PAPER);
        g.drawString(font,"×",287,13,INK,false);
        g.fill(104,31,294,32,0xffc6a67a);
        var lines=more?extras[page]:c.steps;
        for(int i=0;i<lines.length;i++)g.drawString(font,lines[i],104,39+12*i+4*(i/2),INK,false);
        g.fill(103,119,295,181,0xffe8d2aa);
        for(int i=0;i<c.goals.length;i++){
            var goal=c.goals[i];
            boolean done=goal.done(progress);
            int line=c.goals.length>3?122+i*12:128+i*17;
            g.drawString(font,done?"✓":"○",111,line,done?0xff126153:0xff905831,false);
            g.drawString(font,goal.label,128,line,done?0xff126153:INK,false);
        }
        button(g,103,184,91,tracked==page?"取消追踪":"追踪本章",x,y);
        button(g,201,184,94,page==chapters.length-1?"回到首页":"下一章  >",x,y);
        g.pose().popPose();
    }
    private void button(GuiGraphics g,int x,int y,int w,String label,int mx,int my){
        g.fill(x,y,x+w,y+23,mx>=x&&mx<x+w&&my>=y&&my<y+23?0xff497066:INK);
        g.drawCenteredString(font,label,x+w/2,y+7,PAPER);
    }
    @Override public boolean mouseClicked(double mx,double my,int key){
        if(key!=0)return false;
        int x=(int)mx-(width-W)/2,y=(int)my-(height-H)/2;
        if(x>=5&&x<93&&y>=27&&y<207)select((y-27)/18);
        else if(x>=222&&x<276&&y>=9&&y<27)more=!more;
        else if(x>=279&&x<302&&y>=6&&y<29)onClose();
        else if(y>=184&&y<207){
            if(x>=103&&x<194)tracked=tracked==page?-1:page;
            if(x>=201&&x<295)select((page+1)%chapters.length);
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        select(Math.clamp(page-(int)Math.signum(dy),0,chapters.length-1));
        return true;
    }
}
