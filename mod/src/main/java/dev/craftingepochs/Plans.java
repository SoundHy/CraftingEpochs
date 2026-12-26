package dev.craftingepochs;

import net.minecraft.world.item.*;
import net.minecraft.world.Container;
import net.minecraft.tags.*;
import net.minecraft.world.level.ItemLike;
import static dev.craftingepochs.Epochs.*;

final class Plans {
    static final int MACHINING = 6, GATE = 7, MODULE = 8;
    static final int POTTERY=9, LEATHER=10, PROVISIONS=11;
    static final String[] TECH = {"基础工艺","木材加工","基础冶金","机械传动","水力驱动","风力驱动","机械加工","百工之门","蒸汽核心","陶瓷工艺","皮革缝制","远行炊事"};
    static final int COUNT = TECH.length;
    static final String[] UNLOCK = {"石斧、终端","木轴","铁件","加工机、漏斗","直驱水车","直驱风车","精密坯件","门楼投影","蒸汽核心","陶锅、陶瓦","手套、背包","干粮、炖肉"};
    static boolean ready(int known, int tech) {
        if(tech==GATE && !ready(known,MACHINING))return false;
        if (tech == MACHINING) return (known & ((1<<4)|(1<<5))) != 0;
        return (known & REQUIRES[tech]) == REQUIRES[tech];
    }
    static boolean usable(int known,int tech){
        return (known & (1<<tech))!=0 && (tech!=MACHINING || ready(known,tech));
    }
    static final int[] REQUIRES = {0,1,1,6,8,8,0,1<<MACHINING,1<<GATE,1,1,1<<3};
    static final int[] SECONDS = {30,60,120,120,180,180,300,600,180,60,60,60};
    record Cost(ItemLike item, TagKey<Item> tag, int count, String label) {
        boolean match(ItemStack stack) { return tag == null ? stack.is(item.asItem()) : stack.is(tag); }
        int have(Container bag) {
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
    static final Cost[][] STUDY = {
        {logs(2),c(Items.COBBLESTONE,4,"圆石")},
        {logs(3),iron(1)},
        {iron(2),c(Items.COPPER_INGOT,2,"铜锭")},
        {shaft(1),fit(2)},
        {logs(4),fit(2),gear(1)},
        {logs(4),wool(2),gear(1)},
        {gear(2),fit(2)},
        {precision(1),c(Items.STONE_BRICKS,4,"石砖"),copper(2)},
        {precision(1),copper(4),c(Items.PISTON,1,"活塞")},
        {clay(4),c(Items.COAL,1,"煤炭")},
        {leather(1),thread(2)},
        {flour(1),c(Items.CARROT,1,"胡萝卜")}
    };
    record Product(int tech, String name, ItemLike result, int count, Cost... costs) {
        boolean available(int known){
            return usable(known,tech) && (result!=STEW || usable(known,POTTERY));
        }
    }
    static final Product[] MAKE = {
        new Product(0,"石斧",Items.STONE_AXE,1, logs(1),c(Items.COBBLESTONE,3,"圆石")),
        new Product(1,"木轴",SHAFT,4,logs(1)),
        new Product(2,"铁件",FITTING,4,iron(1)),
        new Product(3,"手摇加工机",MILL,1,logs(3),shaft(2),fit(3)),
        new Product(4,"直驱水车",WHEEL,1,logs(4),shaft(2),gear(2)),
        new Product(3,"节铁漏斗",Items.HOPPER,1,c(Items.CHEST,1,"箱子"),gear(2),iron(1)),
        new Product(5,"直驱风车",WIND,1,wool(4),shaft(2),gear(2)),
        new Product(MACHINING,"精密坯件",BLANK,1,gear(1),copper(1)),
        new Product(MODULE,"蒸汽核心",CORE,1,precision(2),c(Items.PISTON,1,"活塞"),copper(4)),
        new Product(0,"便携终端",TERMINAL,1,logs(1),copper(1),c(Items.PAPER,1,"纸")),
        new Product(LEATHER,"农夫手套",GLOVE,1,leather(2),thread(1)),
        new Product(LEATHER,"旅行背包",PACK,1,leather(4),wool(2),thread(2)),
        new Product(POTTERY,"陶锅坯",CLAY_POT,1,clay(3)),
        new Product(POTTERY,"赤陶瓦",TILES,4,c(Items.TERRACOTTA,2,"陶瓦")),
        new Product(PROVISIONS,"远行干粮",RATION,1,flour(2),c(Items.CARROT,1,"胡萝卜")),
        new Product(PROVISIONS,"矿工炖肉",STEW,1,c(POT,1,"陶锅"),flour(1),c(Items.COOKED_BEEF,1,"牛排"))
    };

    // Costs within each plan use non-overlapping ingredient sets.
    static boolean pay(Container bag, Cost[] costs) {
        for (var cost : costs) if (cost.have(bag) < cost.count()) return false;
        for (var cost : costs) cost.take(bag);
        bag.setChanged();
        return true;
    }
}
