package dev.craftingepochs;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

final class RecipeNote extends Item {
    RecipeNote(Properties props){super(props);}
    @Override public InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level world,Player p,InteractionHand hand){
        var stack=p.getItemInHand(hand);
        if(world instanceof ServerLevel l && !p.isSpectator()){
            var data=Research.of(l);
            var team=data.get(p.getUUID(),l.getServer().overworld().getGameTime());
            if(team.honeyRecipe)p.displayClientMessage(Component.literal("已掌握蜂蜜烤饼，食谱已保留"),true);
            else{
                team.honeyRecipe=true;data.setDirty();
                if(!p.isCreative())stack.shrink(1);
                p.displayClientMessage(Component.literal("学会蜂蜜烤饼 · 研究远行炊事后在陶制烤炉制作"),false);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack,world.isClientSide);
    }
}
