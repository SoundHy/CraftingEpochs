package dev.craftingepochs;

import static dev.craftingepochs.Epochs.*;
import net.minecraft.world.item.Items;

/** The catalogue and the server must agree on where each product is made. */
enum WorkSite {
    RESEARCH("研发台"), ASSEMBLY("手工装配台"), FORGE("工匠锻造台"),
    KETTLE("篝火铁锅"), OVEN("陶制烤炉"), MILLING("手摇加工机");

    final String title;
    WorkSite(String title){this.title=title;}

    boolean kitchen(){return this==KETTLE || this==OVEN;}

    static WorkSite forPlan(Plans.Product p){
        var item=p.result();
        if(item==ASSEMBLY_BLOCK || item==TERMINAL || item==SPEED_KIT || item==QUEUE_KIT)return RESEARCH;
        if(item==Items.IRON_NUGGET || item==TILES || item==GEAR || item==FLOUR || item==PRECISION || item==GRIT)return MILLING;
        if(item==RATION || item==Items.BREAD || item==HONEY_LOAF || item==LINING)return OVEN;
        if(p.category()==Plans.Category.FOOD)return KETTLE;
        if(item==FITTING || item==PIPE || item==Items.COPPER_INGOT || item==BEARING || item==KETTLE_BLOCK)return FORGE;
        if(item==SWING_HOOK || item==REEL_HOOK || item==PACK || item==FLAG || item==SIGNAL || item==RECALL || item==HOOK)return ASSEMBLY;
        return switch(p.category()){
            case EQUIPMENT,VANILLA->FORGE;
            case INDUSTRY,MATERIAL,BUILD->ASSEMBLY;
            default->throw new IllegalStateException("Missing workstation for "+p.name());
        };
    }
}
