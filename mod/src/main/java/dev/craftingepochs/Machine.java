package dev.craftingepochs;

import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import static dev.craftingepochs.Epochs.*;

final class Machine extends Block implements EntityBlock {
    static final DirectionProperty FACE = BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty MOVING = BooleanProperty.create("moving");

    Machine() {
        super(Properties.of().strength(2.5f).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACE,Direction.NORTH).setValue(MOVING,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACE, MOVING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FACE, c.getHorizontalDirection().getOpposite());
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                                      net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        if (!level.isClientSide && state.is(MILL.get()) && placer instanceof Player player &&
                level.getBlockEntity(pos) instanceof Workshop shop) shop.assign(player);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new Workshop(p,s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> type) {
        if (s.is(DESK.get()) || type != TYPE.get()) return null;
        return (level,pos,state,be) -> ((Workshop)be).tick(level,state);
    }
    @Override protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player player, BlockHitResult hit) {
        if (!l.isClientSide && l.getBlockEntity(p) instanceof Workshop w) {
            var held=player.getMainHandItem();
            if(held.is(WRENCH.get())){
                FieldTools.rotate(l,p,s,player);
            } else if(s.is(DESK.get()) && (held.is(SPEED_KIT.get()) || held.is(QUEUE_KIT.get()))){
                if(!player.isSpectator()){
                    var world=((net.minecraft.server.level.ServerLevel)l).getServer().overworld();
                    player.displayClientMessage(Component.literal(Research.of(world).install(player.getUUID(),world.getGameTime(),held)),false);
                }
            } else if (s.is(WHEEL.get()) || s.is(WIND.get())) {
                if(held.isEmpty()&&!player.isShiftKeyDown())PlantMenu.open(player,p,s.is(WIND.get())?PlantMenu.Kind.WIND:PlantMenu.Kind.WATER,null);
                else player.displayClientMessage(Component.literal(w.wheelInfo()),true);
            } else if (s.is(MILL.get()) && hit.getDirection()==s.getValue(FACE) && player.getMainHandItem().isEmpty() && !player.isShiftKeyDown()) {
                w.crank(player);
            } else {
                if (s.is(MILL.get())) w.assign(player);
                player.openMenu(w, buf -> { buf.writeBlockPos(p); buf.writeBoolean(s.is(DESK.get())); });
            }
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected void onRemove(BlockState s, Level l, BlockPos p, BlockState next, boolean moved) {
        if (!next.is(this) && !l.isClientSide && l.getBlockEntity(p) instanceof Workshop w){
            if(!w.rotor().isEmpty())Containers.dropItemStack(l,p.getX(),p.getY(),p.getZ(),w.rotor());
            for (int i=0; i<3; i++) Containers.dropItemStack(l,p.getX(),p.getY(),p.getZ(),w.items.getStackInSlot(i));
        }
        super.onRemove(s,l,p,next,moved);
    }
}
