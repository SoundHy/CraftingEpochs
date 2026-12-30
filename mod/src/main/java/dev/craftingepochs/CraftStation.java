package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class CraftStation extends Block {
    final WorkSite site;
    private final VoxelShape shape;
    CraftStation(WorkSite site){
        super(Properties.of().strength(2.5F).noOcclusion().sound(switch(site){
            case ASSEMBLY->SoundType.WOOD;
            case OVEN->SoundType.STONE;
            default->SoundType.METAL;
        }));
        this.site=site;
        shape=switch(site){
            case KETTLE->box(1,0,1,15,12,15);
            case FORGE->box(0,0,0,16,15,16);
            default->Shapes.block();
        };
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){return shape;}
    static boolean heated(Level level,BlockPos pos){
        var fire=level.getBlockState(pos.below());
        return fire.getBlock() instanceof CampfireBlock && fire.getValue(BlockStateProperties.LIT);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit){
        if(!l.isClientSide && !player.isSpectator()){
            player.openMenu(new SimpleMenuProvider((id,bag,who)->new CraftMenu(id,bag,p,site),
                Component.translatable(getDescriptionId())),buf->{buf.writeBlockPos(p);buf.writeEnum(site);});
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}
