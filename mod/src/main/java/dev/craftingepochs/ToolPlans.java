package dev.craftingepochs;

import java.util.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.*;
import static dev.craftingepochs.Plans.*;
import static net.minecraft.world.item.Items.*;

/** Vanilla tool costs for 1.21.1. The smithing template is a catalyst after optimisation. */
final class ToolPlans {
    private static Product tool(Item item,String name,Cost[] base,Cost... discounted){
        return new Product(-1,name,item,1,Category.VANILLA,base,discounted);
    }
    private static Cost sticks(int n){return c(STICK,n,"木棍");}
    private static Cost planks(int n){return new Cost(OAK_PLANKS,ItemTags.PLANKS,n,"木板");}
    private static Cost material(int tier,int n){
        return switch(tier){
            case 0 -> planks(n);
            case 1 -> new Cost(COBBLESTONE,ItemTags.STONE_TOOL_MATERIALS,n,"圆石类");
            case 2 -> iron(n);
            case 3 -> c(GOLD_INGOT,n,"金锭");
            case 4 -> c(DIAMOND,n,"钻石");
            default -> throw new IllegalArgumentException();
        };
    }
    static Product[] expand(Product[] original){
        var all=new ArrayList<>(Arrays.asList(original));
        String[] prefix={"木","石","铁","金","钻石","下界合金"}, suffix={"斧","镐","锹","锄","剑"};
        int[] heads={3,3,1,2,2};
        Item[][] tools={
            {WOODEN_AXE,WOODEN_PICKAXE,WOODEN_SHOVEL,WOODEN_HOE,WOODEN_SWORD},
            {STONE_AXE,STONE_PICKAXE,STONE_SHOVEL,STONE_HOE,STONE_SWORD},
            {IRON_AXE,IRON_PICKAXE,IRON_SHOVEL,IRON_HOE,IRON_SWORD},
            {GOLDEN_AXE,GOLDEN_PICKAXE,GOLDEN_SHOVEL,GOLDEN_HOE,GOLDEN_SWORD},
            {DIAMOND_AXE,DIAMOND_PICKAXE,DIAMOND_SHOVEL,DIAMOND_HOE,DIAMOND_SWORD},
            {NETHERITE_AXE,NETHERITE_PICKAXE,NETHERITE_SHOVEL,NETHERITE_HOE,NETHERITE_SWORD}
        };
        for(int t=0;t<tools.length;t++)for(int k=0;k<suffix.length;k++){
            Item result=tools[t][k];
            String name=prefix[t]+suffix[k];
            Product plan;
            if(t==5){
                var base=c(tools[4][k],1,prefix[4]+suffix[k]);
                var ingot=c(NETHERITE_INGOT,1,"下界合金锭");
                var template=c(NETHERITE_UPGRADE_SMITHING_TEMPLATE,1,"升级模板");
                plan=tool(result,name,new Cost[]{base,ingot,template},base,ingot,template);
            }else{
                int n=t<2?1:Math.max(1,heads[k]-1);
                plan=tool(result,name,new Cost[]{material(t,heads[k]),sticks(k==4?1:2)},material(t,n),sticks(1));
            }
            all.add(plan);
        }
        all.add(tool(SHEARS,"剪刀",new Cost[]{iron(2)},iron(1)));
        all.add(tool(FISHING_ROD,"钓鱼竿",new Cost[]{sticks(3),thread(2)},sticks(2),thread(1)));
        all.add(tool(FLINT_AND_STEEL,"打火石",new Cost[]{iron(1),c(FLINT,1,"燧石")},iron(1),c(FLINT,1,"燧石")));
        all.add(tool(BRUSH,"刷子",new Cost[]{c(FEATHER,1,"羽毛"),copper(1),sticks(1)},c(FEATHER,1,"羽毛"),copper(1)));
        all.add(tool(BOW,"弓",new Cost[]{sticks(3),thread(3)},sticks(2),thread(2)));
        var hook=c(TRIPWIRE_HOOK,1,"绊线钩");
        all.add(tool(CROSSBOW,"弩",new Cost[]{sticks(3),thread(2),iron(1),hook},sticks(2),thread(1),iron(1),hook));
        all.add(tool(SHIELD,"盾牌",new Cost[]{planks(6),iron(1)},planks(4),iron(1)));
        var dust=c(REDSTONE,1,"红石粉");
        all.add(tool(COMPASS,"指南针",new Cost[]{iron(4),dust},iron(3),dust));
        all.add(tool(CLOCK,"时钟",new Cost[]{c(GOLD_INGOT,4,"金锭"),dust},c(GOLD_INGOT,3,"金锭"),dust));
        var shard=c(AMETHYST_SHARD,1,"紫水晶碎片");
        all.add(tool(SPYGLASS,"望远镜",new Cost[]{copper(2),shard},copper(1),shard));
        all.add(tool(BUCKET,"桶",new Cost[]{iron(3)},iron(2)));
        var slime=c(SLIME_BALL,1,"黏液球");
        all.add(new Product(-1,"拴绳",LEAD,2,Category.VANILLA,new Cost[]{thread(4),slime},new Cost[]{thread(2),slime}));
        var compass=c(COMPASS,1,"普通指南针");
        all.add(tool(RECOVERY_COMPASS,"追溯指针",new Cost[]{compass,c(ECHO_SHARD,8,"回响碎片")},compass,c(ECHO_SHARD,6,"回响碎片")));
        all.add(tool(MAP,"空地图",new Cost[]{compass,c(PAPER,8,"纸")},compass,c(PAPER,6,"纸")));
        var rod=c(FISHING_ROD,1,"普通钓鱼竿");
        var carrot=c(CARROT,1,"胡萝卜");
        var fungus=c(WARPED_FUNGUS,1,"诡异菌");
        all.add(tool(CARROT_ON_A_STICK,"胡萝卜钓竿",new Cost[]{rod,carrot},sticks(1),thread(1),carrot));
        all.add(tool(WARPED_FUNGUS_ON_A_STICK,"诡异菌钓竿",new Cost[]{rod,fungus},sticks(1),thread(1),fungus));
        // Insert existing tools at their historical button indices.
        for(var slot:List.of(Map.entry(0,STONE_AXE),Map.entry(30,STONE_PICKAXE),Map.entry(32,IRON_PICKAXE),Map.entry(33,IRON_SWORD))){
            var tool=all.stream().filter(p->p.result()==slot.getValue()).findFirst().orElseThrow();
            all.remove(tool);
            all.add(slot.getKey(),tool);
        }
        all.addAll(Plans.workshopRecipes());
        return all.toArray(Product[]::new);
    }
}
