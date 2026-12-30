package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.level.*;

/** Only the actual single structure piece is protected, not the terrain adaptation margin. */
final class PumpProtection {
    static final ResourceKey<Structure> KEY=ResourceKey.create(Registries.STRUCTURE,
        ResourceLocation.fromNamespaceAndPath(Epochs.ID,"old_pump"));
    static BlockPos center(LevelAccessor world,BlockPos pos){
        if(!(world instanceof ServerLevel level) || !level.hasChunkAt(pos))return null;
        var start=level.structureManager().getStructureWithPieceAt(pos,h->h.is(KEY));
        if(!start.isValid())return null;
        var box=start.getPieces().getFirst().getBoundingBox();
        return new BlockPos(box.minX()+8,box.minY()+2,box.minZ()+8);
    }
    static void broken(BlockEvent.BreakEvent e){
        if(center(e.getLevel(),e.getPos())!=null){
            e.setCanceled(true);
            e.getPlayer().displayClientMessage(Component.literal("旧泵站结构受保护 · 右键入口铭牌查看机关目标"),true);
        }
    }
    static void placed(BlockEvent.EntityPlaceEvent e){
        if(center(e.getLevel(),e.getPos())!=null)e.setCanceled(true);
        else if(e instanceof BlockEvent.EntityMultiPlaceEvent multi){
            for(var snapshot:multi.getReplacedBlockSnapshots())
                if(center(e.getLevel(),snapshot.getPos())!=null){e.setCanceled(true);return;}
        }
    }
    static void explode(ExplosionEvent.Detonate e){
        e.getAffectedBlocks().removeIf(pos->center(e.getLevel(),pos)!=null || e.getLevel() instanceof ServerLevel l && Research.of(l).portals.ownerAt(l,pos)!=null);
    }
    static void piston(PistonEvent.Pre e){
        var level=e.getLevel();
        if(center(level,e.getFaceOffsetPos())!=null){e.setCanceled(true);return;}
        var helper=e.getStructureHelper();
        if(helper==null || !helper.resolve())return;
        var direction=e.getPistonMoveType().isExtend?e.getDirection():e.getDirection().getOpposite();
        for(var pos:helper.getToPush()){
            if(center(level,pos)!=null || center(level,pos.relative(direction))!=null){
                e.setCanceled(true);return;
            }
        }
        for(var pos:helper.getToDestroy())if(center(level,pos)!=null){e.setCanceled(true);return;}
    }
}
