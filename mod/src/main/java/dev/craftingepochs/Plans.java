package dev.craftingepochs;

import net.minecraft.world.item.*;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.tags.*;
import net.minecraft.world.level.ItemLike;
import static dev.craftingepochs.Epochs.*;

final class Plans {
    static final int HONEY_KNOWN=1<<30;
    static Cost fuel(){return new Cost(Items.COAL,ItemTags.COALS,1,"煤/木炭");}
    static final int BATCH_EIGHT=256, BATCH_MAX=512, BATCH_STACK=768;
    static final int MACHINING = 6, GATE = 7, MODULE = 8;
    static final int POTTERY=9, LEATHER=10, PROVISIONS=11, SURVEY=12;
    // Stable indices are persisted in team archives. Never renumber earlier projects.
    static final int CASTING=13, ORES=14, METALS=15, STRUCTURE=16, STEAM=17, CARGO=18, RESEARCH=19, ARMS=20, ARMOR=21, BASALT=22, ECHO=23, HARVEST=24, OPTIMIZE=25;
    static final String[] TECH = {"基础工艺","木材加工","基础冶金","机械传动","水力驱动","风力驱动","机械加工","百工之门","蒸汽核心","陶瓷工艺","皮革缝制","远行炊事","野外测绘","金属铸造","矿物加工","高级冶金","精密结构","蒸汽原理","远征仓储","工坊管理","兵器锻造","护具制作","玄武岩隔热","空间定位","万谷梯田","工具优化"};
    static final int COUNT = TECH.length;
    // Display prerequisite branches first while keeping existing archive indices stable.
    static final int[] STUDY_ORDER={0,1,2,3,POTTERY,4,5,MACHINING,CASTING,ORES,
        METALS,STRUCTURE,STEAM,GATE,MODULE,OPTIMIZE,LEATHER,PROVISIONS,SURVEY,CARGO,RESEARCH,ARMS,ARMOR,BASALT,ECHO,HARVEST};
    static final String[] UNLOCK = {"便携终端、装配台","木轴","铁件","加工机、漏斗","直驱水车","直驱风车","精密坯件","门楼投影","蒸汽核心","陶锅、瓦、模、砖","手套、背包","主餐、饮品、餐桌","旗、火把、钩索","铜管","精矿提铜","轴承","工坊活塞","锅炉、调节件","仓库、投送站","加速、队列模块","猎刃、战锤","四套护具","隔热护板","回程锚","丰收台","原版工具节材"};
    static boolean ready(int known, int tech) {
        if((tech==STRUCTURE || tech==GATE) && !usable(known,MACHINING))return false;
        if (tech == MACHINING) return (known & ((1<<4)|(1<<5))) != 0;
        return (known & REQUIRES[tech]) == REQUIRES[tech];
    }
    static boolean usable(int known,int tech){
        return (known & (1<<tech))!=0 && (tech!=MACHINING || ready(known,tech));
    }
    static final int[] REQUIRES = {0,1,1,6,8,8,0,1<<STEAM,1<<GATE,1,1,1<<3,1<<1,
        (1<<POTTERY)|(1<<2),1<<2,(1<<CASTING)|(1<<ORES),(1<<MACHINING)|(1<<METALS),1<<STRUCTURE,1<<3,1<<3,6,(1<<LEATHER)|(1<<2),1<<CASTING,1<<SURVEY,(1<<POTTERY)|(1<<LEATHER),1<<1};
    static final int[] SECONDS = {30,60,120,120,180,180,300,600,180,60,60,60,60,180,180,300,300,480,90,90,120,120,120,120,180,120};
    record Cost(ItemLike item, TagKey<Item> tag, int count, String label) {
        boolean match(ItemStack stack) {
            if(tag!=null)return stack.is(tag);
            return stack.is(item.asItem()) && plainIngredient(stack);
        }
        static boolean plainIngredient(ItemStack stack){
            // Never auto-consume a bound compass, named or enchanted rod etc.
            if(stack.is(Items.COMPASS) || stack.is(Items.FISHING_ROD))
                return ItemStack.isSameItemSameComponents(stack,stack.getItem().getDefaultInstance());
            return true;
        }
        int packed(Container bag){
            if(!(bag instanceof Inventory inv))return 0;
            int total=0;
            for(var stack:TravelPack.materials(inv.player).nonEmptyItems())
                if(match(stack))total+=stack.getCount();
            return total;
        }
        ItemStack first(Inventory bag){
            for(var stack:bag.items)if(match(stack))return stack;
            for(var stack:TravelPack.materials(bag.player).nonEmptyItems())if(match(stack))return stack;
            return ItemStack.EMPTY;
        }
        int have(Container bag){return inSlots(bag)+packed(bag);}
        int inSlots(Container bag) {
            int have = 0;
            for (int i=0; i<Math.min(36,bag.getContainerSize()); i++) {
                ItemStack stack = bag.getItem(i);
                if (match(stack)) have += stack.getCount();
            }
            return have;
        }
        void take(Container bag) {
            int need = count;
            for (int i=0; i<Math.min(36,bag.getContainerSize()); i++) {
                ItemStack stack = bag.getItem(i);
                if (need == 0) break;
                if (match(stack)) {
                    int n = Math.min(stack.getCount(), need);
                    bag.removeItem(i,n);
                    need -= n;
                }
            }
        }
    }
    static Cost c(ItemLike i, int n, String s) { return new Cost(i, null, n, s); }
    static Cost logs(int n) { return new Cost(Items.OAK_LOG, ItemTags.LOGS, n, "原木"); }
    static Cost wool(int n) { return new Cost(Items.WHITE_WOOL,ItemTags.WOOL,n,"羊毛"); }
    static Cost precision(int n) { return c(PRECISION,n,"精密件"); }
    static Cost copper(int n) { return c(Items.COPPER_INGOT,n,"铜锭"); }
    static Cost iron(int n) { return c(Items.IRON_INGOT,n,"铁锭"); }
    static Cost fit(int n) { return c(FITTING,n,"铁件"); }
    static Cost gear(int n) { return c(GEAR,n,"齿轮"); }
    static Cost shaft(int n) { return c(SHAFT,n,"木轴"); }
    static Cost clay(int n){return c(Items.CLAY_BALL,n,"黏土球");}
    static Cost leather(int n){return c(Items.LEATHER,n,"皮革");}
    static Cost thread(int n){return c(Items.STRING,n,"线");}
    static Cost flour(int n){return c(FLOUR,n,"面粉");}
    static Cost mold(int n){return c(MOLD,n,"陶模");}
    static Cost lining(int n){return c(LINING,n,"耐火砖");}
    static Cost grit(int n){return c(GRIT,n,"铜精砂");}
    static Cost pipe(int n){return c(PIPE,n,"铜管");}
    static Cost rated(int n){return c(RATED,n,"耐压铜管");}
    static Cost bearing(int n){return c(BEARING,n,"轴承");}
    static Cost piston(){return c(Items.PISTON,1,"活塞");}
    static final Cost[][] STUDY = {
        {logs(2),c(Items.COBBLESTONE,4,"圆石")},
        {logs(3),iron(1)},
        {iron(2),c(Items.COPPER_INGOT,2,"铜锭")},
        {shaft(1),fit(2)},
        {logs(4),fit(2),gear(1)},
        {logs(4),wool(2),gear(1)},
        {gear(2),fit(2)},
        {precision(1),c(Items.STONE_BRICKS,4,"石砖"),rated(1)},
        {precision(1),copper(4),c(Items.PISTON,1,"活塞")},
        {clay(4),c(Items.COAL,1,"煤炭")},
        {leather(1),thread(2)},
        {flour(1),c(Items.CARROT,1,"胡萝卜")},
        {shaft(1),c(Items.PAPER,2,"纸"),wool(1)},
        {mold(1),iron(2)},
        {c(Items.RAW_IRON,1,"粗铁"),c(Items.RAW_COPPER,2,"粗铜")},
        {lining(2),iron(2),pipe(1)},
        {precision(1),bearing(1)},
        {pipe(2),piston()},
        {c(Items.CHEST,1,"箱子"),fit(2),copper(2)},
        {gear(1),c(Items.PAPER,3,"纸"),copper(1)},
        {shaft(1),fit(2),iron(1)},
        {leather(2),fit(2),thread(2)},
        {c(Items.BASALT,4,"玄武岩"),c(Items.QUARTZ,2,"石英"),lining(1)},
        {c(Items.END_STONE,4,"末地石"),c(Items.ENDER_PEARL,1,"末影珍珠")},
        {c(Items.WHEAT,12,"小麦"),c(TILES,4,"赤陶瓦"),c(Items.CARROT,4,"胡萝卜")},
        {shaft(4),c(Items.COBBLESTONE,8,"圆石"),iron(2)}
    };
    enum Category {
        ALL("全部"), MATERIAL("材料"), INDUSTRY("工业"), EQUIPMENT("模组装备"),
        VANILLA("原版工具"), FOOD("餐饮"), BUILD("建筑");
        final String title;
        Category(String title){this.title=title;}
    }
    record Product(int tech, String name, ItemLike result, int count, Category category, Cost[] base, Cost[] discount) {
        Product(Category category,int tech,String name,ItemLike result,int count,Cost... base){
            this(tech,name,result,count,category,base,null);
        }
        WorkSite site(){return WorkSite.forPlan(this);}
        String use(){
            if(result==ASSEMBLY_BLOCK)return "组装零部件、机械与钩索";
            if(result==SWING_HOOK)return "按住右键悬挂，移动摆荡";
            if(result==REEL_HOOK)return "悬挂时滚轮收放绳索";
            if(result==FORGE_BLOCK)return "锻打铁件、工具、装备";
            if(result==OVEN_BLOCK)return "用煤或木炭烤制";
            if(result==KETTLE_BLOCK)return "放在点燃的营火上";
            if(result==HONEY_LOAF)return "食用获得生命恢复";
            if(result==TILES)return "可直接铺设的屋瓦";
            if(result==MILL)return "手摇制齿、磨矿、磨面";
            if(result==WHEEL||result==WIND)return "驱动加工机生产精密件";
            if(result==SHAFT||result==FITTING)return "传动齿轮原料";
            if(result==TERMINAL)return "查看地图、组队、维修";
            if(result==DISPATCH||result==DEPOT)return "跨维度单向运输材料";
            if(result==RIG||result==PIPE)return "试压耐压铜管";
            if(result==CORE||result==VALVE)return "百工之门点火晋升";
            if(result==HOOK)return "攀登跨越";
            if(result==FLAG||result==SIGNAL)return "地图定位标记";
            if(result==RATION)return "疾跑节省饥饿";
            if(result==STEW)return "加速挖矿";
            if(result==TEA)return "每 5 秒恢复半颗心，持续 30 秒";
            if(result==JUICE)return "游泳速度提高 25%，持续 60 秒";
            if(result==PACK)return "行囊扩容";
            if(result==WRENCH)return "旋转机器朝向";
            if(result==TERRACE)return "万谷梯田农业奇观";
            if(result==BLANK)return "直驱加工精密件";
            if(result==BEARING)return "制造活塞、调节件";
            if(result==RAW_MOLD||result==CLAY_POT)return "熔炉烧制";
            if(result==SPEED_KIT)return "缩短研究时间";
            if(result==QUEUE_KIT)return "研究排队";
            if(result==DAGGER||result==HAMMER)return "近战武器";
            if(result==GLOVE)return "收割补种";
            if(result==MITT)return "延长手摇动力";
            if(result==THERMAL)return "火焰减伤";
            if(result==RECALL)return "同维度返回锚点";
            if(category==Category.VANILLA){
                if(name.endsWith("镐"))return "挖矿";
                if(name.endsWith("斧"))return "伐木";
                if(name.endsWith("锹"))return "挖土";
                if(name.endsWith("锄"))return "耕地";
                if(name.endsWith("剑"))return "近战武器";
                return "原版工具";
            }
            return switch(category){
                case EQUIPMENT -> "穿戴防护";
                case BUILD -> "建筑装饰";
                case FOOD -> "远行补给";
                default -> tech<0?category.title:TECH[tech];
            };
        }
        boolean available(int known){
            if(result==HONEY_LOAF && (known&HONEY_KNOWN)==0)return false;
            return tech<0 || usable(known,tech) && (result!=STEW || usable(known,POTTERY));
        }
        boolean optimized(int known){return discount!=null && usable(known,OPTIMIZE);}
        Cost[] costs(int known){return optimized(known)?discount:base;}
        boolean upgrade(){return smithing() || result==SWING_HOOK || result==REEL_HOOK;}
        boolean smithing(){return category==Category.VANILLA && base.length==3 && base[2].item()==Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE;}
        boolean retained(Cost cost,int known){
            return optimized(known) && (smithing() && cost.item()==Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE
                || result==Items.FLINT_AND_STEEL && cost.item()==Items.FLINT);
        }
        boolean canMake(Container bag,int known){
            if(!available(known))return false;
            for(var cost:costs(known))if(cost.have(bag)<cost.count())return false;
            return !upgrade() || base[0].have(bag)==1;
        }
        int batches(Inventory bag,int known){
            if(site().kitchen() || !canMake(bag,known))return 0;
            if(upgrade())return MaterialOrder.prepare(bag,this,known,1)==null?0:1;
            int limit=64;
            for(var c:costs(known))if(!retained(c,known))limit=Math.min(limit,c.have(bag)/c.count());
            // Limit bulk work to existing space. A single craft can use a slot freed by payment.
            var output=new ItemStack(result,count);
            int space=0;
            for(int i=0;i<36;i++){
                var slot=bag.getItem(i);
                if(slot.isEmpty())space+=output.getMaxStackSize();
                else if(ItemStack.isSameItemSameComponents(slot,output))space+=slot.getMaxStackSize()-slot.getCount();
            }
            int runs=Math.min(limit,Math.max(1,space/count));
            // If only the pack pays, the main inventory may not gain any free slots.
            if(space<count && MaterialOrder.prepare(bag,this,known,1)==null)return 0;
            return runs;
        }
        int stackBatches(Inventory bag,int known){
            return Math.min(batches(bag,known),new ItemStack(result).getMaxStackSize()/count);
        }
        boolean craft(Inventory bag,int known){
            return craft(bag,known,0);
        }
        boolean craft(Inventory bag,int known,int mode){
            int limit=batches(bag,known);
            int runs=switch(mode){case 0 -> 1; case BATCH_EIGHT -> 8; case BATCH_MAX -> limit; case BATCH_STACK -> Math.min(limit,new ItemStack(result).getMaxStackSize()/count); default -> 0;};
            if(runs<1 || runs>limit)return false;
            var order=MaterialOrder.prepare(bag,this,known,runs);
            return order!=null && order.commit();
        }
    }
    static java.util.List<Product> workshopRecipes(){
        return java.util.List.of(
            new Product(Category.INDUSTRY,0,"工匠锻造台",FORGE_BLOCK,1,iron(3),c(Items.COBBLESTONE,2,"圆石")),
            new Product(Category.INDUSTRY,PROVISIONS,"篝火铁锅",KETTLE_BLOCK,1,iron(3),fit(1)),
            new Product(Category.INDUSTRY,POTTERY,"陶制烤炉",OVEN_BLOCK,1,c(Items.BRICK,4,"红砖"),c(Items.COBBLESTONE,2,"圆石")),
            new Product(Category.FOOD,PROVISIONS,"面包",Items.BREAD,2,flour(2),fuel()),
            new Product(Category.FOOD,PROVISIONS,"蜂蜜烤饼",HONEY_LOAF,2,flour(2),c(Items.HONEY_BOTTLE,1,"蜂蜜瓶"),fuel()),
            new Product(Category.MATERIAL,3,"齿轮",GEAR,1,shaft(1),fit(1)),
            new Product(Category.MATERIAL,3,"面粉",FLOUR,1,c(Items.WHEAT,1,"小麦")),
            new Product(Category.MATERIAL,3,"铜精砂",GRIT,2,c(Items.RAW_COPPER,1,"粗铜")),
            new Product(Category.MATERIAL,3,"铁粒",Items.IRON_NUGGET,10,c(Items.RAW_IRON,1,"粗铁")),
            new Product(Category.MATERIAL,MACHINING,"精密件",PRECISION,1,c(BLANK,1,"精密坯件"),fit(1)),
            new Product(Category.INDUSTRY,0,"手工装配台",ASSEMBLY_BLOCK,1,c(Items.CRAFTING_TABLE,1,"工作台"),logs(2)),
            new Product(Category.EQUIPMENT,METALS,"摆荡钩索",SWING_HOOK,1,c(HOOK,1,"攀登钩索"),bearing(1),thread(2)),
            new Product(Category.EQUIPMENT,STRUCTURE,"卷扬钩索",REEL_HOOK,1,c(SWING_HOOK,1,"摆荡钩索"),precision(1),gear(2)));
    }
    static final Product[] MAKE = ToolPlans.expand(new Product[]{
        new Product(Category.MATERIAL,1,"木轴",SHAFT,4,logs(1)),
        new Product(Category.MATERIAL,2,"铁件",FITTING,4,iron(1)),
        new Product(Category.INDUSTRY,3,"手摇加工机",MILL,1,logs(3),shaft(2),fit(3)),
        new Product(Category.INDUSTRY,4,"直驱水车",WHEEL,1,logs(4),shaft(2),gear(2)),
        new Product(Category.INDUSTRY,3,"节铁漏斗",Items.HOPPER,1,c(Items.CHEST,1,"箱子"),gear(2),iron(1)),
        new Product(Category.INDUSTRY,5,"直驱风车",WIND,1,wool(4),shaft(2),gear(2)),
        new Product(Category.MATERIAL,MACHINING,"精密坯件",BLANK,1,gear(1),copper(1)),
        new Product(Category.INDUSTRY,MODULE,"蒸汽核心",CORE,1,precision(2),rated(1),c(VALVE,1,"调节件")),
        new Product(Category.INDUSTRY,0,"便携终端",TERMINAL,1,logs(1),copper(1),c(Items.PAPER,1,"纸")),
        new Product(Category.EQUIPMENT,LEATHER,"农夫手套",GLOVE,1,leather(2),thread(1)),
        new Product(Category.EQUIPMENT,LEATHER,"旅行背包",PACK,1,leather(4),wool(2),thread(2)),
        new Product(Category.MATERIAL,POTTERY,"陶锅坯",CLAY_POT,1,clay(3)),
        new Product(Category.BUILD,POTTERY,"赤陶瓦",TILES,2,c(Items.TERRACOTTA,1,"陶瓦")),
        new Product(Category.FOOD,PROVISIONS,"远行干粮",RATION,1,flour(2),c(Items.CARROT,1,"胡萝卜"),fuel()),
        new Product(Category.FOOD,PROVISIONS,"矿工炖肉",STEW,1,c(POT,1,"陶锅"),flour(1),c(Items.COOKED_BEEF,1,"牛排")),
        new Product(Category.EQUIPMENT,SURVEY,"路标旗帜",FLAG,1,shaft(1),wool(1)),
        new Product(Category.EQUIPMENT,SURVEY,"信号火把",SIGNAL,4,shaft(1),c(Items.TORCH,4,"火把")),
        new Product(Category.MATERIAL,POTTERY,"陶模坯",RAW_MOLD,2,clay(4),c(Items.SAND,1,"沙子")),
        new Product(Category.BUILD,POTTERY,"耐火砖",LINING,2,c(Items.BRICK,2,"红砖"),c(Items.SAND,1,"沙子"),fuel()),
        new Product(Category.MATERIAL,CASTING,"铸造铜管",PIPE,2,mold(1),copper(2)),
        new Product(Category.MATERIAL,ORES,"精矿提铜",Items.COPPER_INGOT,3,grit(4),c(Items.CHARCOAL,1,"木炭")),
        new Product(Category.MATERIAL,METALS,"轴承",BEARING,2,grit(2),fit(2)),
        new Product(Category.INDUSTRY,STRUCTURE,"工坊活塞",Items.PISTON,1,bearing(1),shaft(2),fit(2)),
        new Product(Category.INDUSTRY,STEAM,"试验锅炉",RIG,1,lining(2),pipe(2),piston()),
        new Product(Category.MATERIAL,STEAM,"蒸汽调节件",VALVE,1,lining(1),bearing(1),piston()),
        new Product(Category.INDUSTRY,CARGO,"材料仓库",DEPOT,1,c(Items.CHEST,1,"箱子"),logs(4),fit(2)),
        new Product(Category.INDUSTRY,CARGO,"外地投送站",DISPATCH,1,c(Items.CHEST,1,"箱子"),gear(1),copper(2)),
        new Product(Category.INDUSTRY,RESEARCH,"研发加速模块",SPEED_KIT,1,gear(2),copper(3),c(Items.REDSTONE,2,"红石粉")),
        new Product(Category.INDUSTRY,RESEARCH,"研发队列模块",QUEUE_KIT,1,shaft(2),fit(2),c(Items.PAPER,4,"纸")),
        new Product(Category.EQUIPMENT,3,"工坊扳手",WRENCH,1,iron(2),fit(1)),
        new Product(Category.EQUIPMENT,ARMS,"猎刃",DAGGER,1,iron(1),leather(1),fit(1)),
        new Product(Category.EQUIPMENT,ARMS,"破甲战锤",HAMMER,1,iron(4),shaft(2),fit(2)),
        new Product(Category.FOOD,PROVISIONS,"蜂蜜茶",TEA,1,c(Items.HONEY_BOTTLE,1,"蜂蜜瓶"),c(Items.DANDELION,1,"蒲公英")),
        new Product(Category.FOOD,PROVISIONS,"浆果饮",JUICE,1,c(Items.GLASS_BOTTLE,1,"玻璃瓶"),c(Items.SWEET_BERRIES,3,"甜浆果"),c(Items.SUGAR,1,"糖")),
        new Product(Category.INDUSTRY,PROVISIONS,"分享餐桌",TABLE_BLOCK,1,logs(2),shaft(2)),
        new Product(Category.EQUIPMENT,3,"矿工灯帽",LAMP,1,iron(5),c(Items.TORCH,4,"火把"),copper(2)),
        new Product(Category.EQUIPMENT,LEATHER,"建筑腰带",BELT,1,leather(3),thread(2),c(Items.STICK,2,"木棍")),
        new Product(Category.EQUIPMENT,LEATHER,"工匠手套",MITT,1,leather(2),wool(1),thread(1)),
        new Product(Category.EQUIPMENT,ARMOR,"猎人胸甲",HUNTER_CHESTPLATE,1,leather(6),c(Items.BONE,3,"骨头"),thread(2)),
        new Product(Category.EQUIPMENT,ARMOR,"猎人靴",HUNTER_BOOTS,1,leather(4),c(Items.BONE,1,"骨头")),
        new Product(Category.EQUIPMENT,ARMOR,"游侠胸甲",RANGER_CHESTPLATE,1,leather(6),c(Items.FEATHER,4,"羽毛"),thread(2)),
        new Product(Category.EQUIPMENT,ARMOR,"游侠靴",RANGER_BOOTS,1,leather(4),c(Items.FEATHER,2,"羽毛")),
        new Product(Category.EQUIPMENT,ARMOR,"骑士胸甲",KNIGHT_CHESTPLATE,1,iron(8),fit(4),leather(2)),
        new Product(Category.EQUIPMENT,ARMOR,"骑士靴",KNIGHT_BOOTS,1,iron(4),fit(2)),
        new Product(Category.EQUIPMENT,ARMOR,"轻装胸甲",RUNNER_CHESTPLATE,1,leather(6),wool(2),thread(2)),
        new Product(Category.EQUIPMENT,ARMOR,"轻装靴",RUNNER_BOOTS,1,leather(4),wool(1)),
        new Product(Category.EQUIPMENT,SURVEY,"攀登钩索",HOOK,1,iron(2),thread(4),shaft(1)),
        new Product(Category.EQUIPMENT,BASALT,"隔热护板",THERMAL,1,lining(2),c(Items.BASALT,4,"玄武岩"),leather(2)),
        new Product(Category.EQUIPMENT,ECHO,"回程锚",RECALL,1,c(Items.POPPED_CHORUS_FRUIT,2,"爆裂紫颂果"),c(Items.ENDER_PEARL,1,"末影珍珠"),copper(4)),
        new Product(Category.INDUSTRY,HARVEST,"丰收台",TERRACE,1,c(Items.HAY_BLOCK,2,"干草捆"),c(POT,1,"陶锅"),copper(4))
    });

    // UI indices must always be original product IDs, never positions after filtering.
    static java.util.List<Integer> visible(java.util.List<Product> plans,Container bag,int known,Category filter,
                                          String search,java.util.function.Predicate<Product> accept){
        var ready=new java.util.ArrayList<Integer>();
        var missing=new java.util.ArrayList<Integer>();
        for(int i=0;i<plans.size();i++){
            var p=plans.get(i);
            if(!p.available(known) || filter!=Category.ALL && p.category()!=filter || !accept.test(p))continue;
            if(!search.isBlank() && !p.name().contains(search) && !p.category().title.contains(search) && !p.use().contains(search)
                && java.util.Arrays.stream(p.costs(known)).noneMatch(c->c.label().contains(search)))continue;
            (p.canMake(bag,known)?ready:missing).add(i);
        }
        ready.addAll(missing);
        return ready;
    }
    // Costs within each plan use non-overlapping ingredient sets.
    static boolean pay(Container bag, Cost[] costs) {
        for (var cost : costs) if (cost.inSlots(bag) < cost.count()) return false;
        for (var cost : costs) cost.take(bag);
        bag.setChanged();
        return true;
    }
}
