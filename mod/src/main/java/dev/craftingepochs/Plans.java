package dev.craftingepochs;

import net.minecraft.world.item.*;
import net.minecraft.world.Container;
import net.minecraft.tags.*;
import net.minecraft.world.level.ItemLike;
import static dev.craftingepochs.Epochs.*;

final class Plans {
    static final int COUNT = 5;
    static final String[] TECH = {"基础工艺","木材加工","基础冶金","机械传动","水力驱动"};
    static final int[] REQUIRES = {0,1,1,6,8};
    static final int[] SECONDS = {30,60,120,120,180};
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
    static Cost iron(int n) { return c(Items.IRON_INGOT,n,"铁锭"); }
    static Cost fit(int n) { return c(FITTING,n,"铁件"); }
    static Cost gear(int n) { return c(GEAR,n,"齿轮"); }
    static Cost shaft(int n) { return c(SHAFT,n,"木轴"); }
    static final Cost[][] STUDY = {
        {logs(2),c(Items.COBBLESTONE,4,"圆石")},
        {logs(3),iron(1)},
        {iron(2),c(Items.COPPER_INGOT,2,"铜锭")},
        {shaft(1),fit(2)},
        {logs(4),fit(2),gear(1)}
    };
    record Product(int tech, String name, ItemLike result, int count, Cost... costs) {}
    static final Product[] MAKE = {
        new Product(0,"石斧",Items.STONE_AXE,1, logs(1),c(Items.COBBLESTONE,3,"圆石")),
        new Product(1,"木轴",SHAFT,4,logs(1)),
        new Product(2,"铁件",FITTING,4,iron(1)),
        new Product(3,"手摇加工机",MILL,1,logs(3),shaft(2),fit(3)),
        new Product(4,"直驱水车",WHEEL,1,logs(4),shaft(2),gear(2)),
        new Product(3,"节铁漏斗",Items.HOPPER,1,c(Items.CHEST,1,"箱子"),gear(2),iron(1))
    };

    // Costs within each plan use non-overlapping ingredient sets.
    static boolean pay(Container bag, Cost[] costs) {
        for (var cost : costs) if (cost.have(bag) < cost.count()) return false;
        for (var cost : costs) cost.take(bag);
        bag.setChanged();
        return true;
    }
}
