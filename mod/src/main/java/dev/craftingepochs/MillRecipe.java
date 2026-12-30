package dev.craftingepochs;

import net.minecraft.world.item.*;
import net.minecraft.world.level.ItemLike;
import static dev.craftingepochs.Epochs.*;

// Stable keys are also used by partly completed jobs in older worlds.
enum MillRecipe {
    GEARS("gear",SHAFT,true,GEAR,1),
    FINE("precision",BLANK,true,PRECISION,1),
    IRON("grind",Items.RAW_IRON,false,Items.IRON_NUGGET,10),
    COPPER("copper",Items.RAW_COPPER,false,GRIT,2),
    WHEAT("flour",Items.WHEAT,false,FLOUR,1),
    TILES_RECIPE("tiles",Items.TERRACOTTA,false,TILES,2);

    final String key;
    final ItemLike input,output;
    final boolean fitting;
    final int count;
    MillRecipe(String key,ItemLike input,boolean fitting,ItemLike output,int count){
        this.key=key;this.input=input;this.fitting=fitting;this.output=output;this.count=count;
    }
    ItemStack product(){return new ItemStack(output,count);}
    static MillRecipe find(ItemStack stack){
        if(!stack.isEmpty())for(var r:values())if(stack.is(r.input.asItem()))return r;
        return null;
    }
}
