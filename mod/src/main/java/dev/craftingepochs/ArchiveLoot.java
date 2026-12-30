package dev.craftingepochs;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.*;
import net.neoforged.neoforge.registries.*;

final class ArchiveLoot extends LootModifier {
    static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS=
        DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,Epochs.ID);
    private static final MapCodec<ArchiveLoot> CODEC=RecordCodecBuilder.mapCodec(b->codecStart(b).apply(b,ArchiveLoot::new));
    static { SERIALIZERS.register("archives",()->CODEC); }
    private ArchiveLoot(LootItemCondition[] conditions){super(conditions);}
    @Override public MapCodec<? extends IGlobalLootModifier> codec(){return CODEC;}
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot,LootContext context){
        var table=context.getQueriedLootTableId();
        if(!table.getNamespace().equals("minecraft"))return loot;
        String path=table.getPath();
        if(path.startsWith("chests/village/") && context.getRandom().nextInt(5)==0)
            loot.add(new ItemStack(Epochs.DRAWING.get()));
        if(path.startsWith("chests/village/") && context.getRandom().nextInt(4)==0)
            loot.add(new ItemStack(Epochs.RECIPE_NOTE.get()));
        if((path.equals("chests/abandoned_mineshaft")||path.equals("chests/simple_dungeon"))
            && context.getRandom().nextInt(10)==0)loot.add(new ItemStack(Epochs.RELIC.get()));
        return loot;
    }
}
