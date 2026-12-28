package dev.craftingepochs;

import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

final class TerminalItem extends Item {
    TerminalItem(Properties properties){super(properties);}
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand){
        if(!level.isClientSide && !player.isSpectator()){
            GuideBook.mark(player,GuideBook.TERMINAL_USED);
            TerminalMenu.open(player,hand,0);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
}
