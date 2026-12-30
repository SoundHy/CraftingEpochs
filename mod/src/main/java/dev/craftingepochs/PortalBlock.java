package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

final class PortalBlock extends Block {
    static final BooleanProperty SIDE=BooleanProperty.create("sideways");
    static Properties locked(){return Properties.of().strength(-1,3600000).noLootTable().pushReaction(PushReaction.BLOCK);}
    static final class Frame extends Block {
        static final IntegerProperty MATERIAL=IntegerProperty.create("part",0,2);
        Frame(){super(locked().sound(SoundType.METAL));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(MATERIAL);}
    }
    PortalBlock(){super(locked().noCollission().noOcclusion().lightLevel(s->11).sound(SoundType.GLASS));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(SIDE);}
    @Override protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext ctx){
        return s.getValue(SIDE)?box(5,0,0,11,16,16):box(0,0,5,16,16,11);
    }
    @Override protected void entityInside(BlockState s,Level l,BlockPos pos,Entity e){
        if(e instanceof ServerPlayer p && !p.isSpectator() && !p.isOnPortalCooldown() && p.blockPosition().equals(pos))
            Expedition.enter(p,pos);
    }
}
