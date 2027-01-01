package dev.craftingepochs;

import static dev.craftingepochs.Epochs.*;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Creative inventory layout is independent of survival recipes and research. */
final class WorkshopTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    static void register(IEventBus bus) {
        var workshop = tab("workshop", CreativeModeTabs.SPAWN_EGGS, DESK, (params, out) -> {
            add(out, GUIDE, TERMINAL, DESK, ASSEMBLY_BLOCK, FORGE_BLOCK, SPEED_KIT, QUEUE_KIT, DRAWING, RELIC, DEPOT, DISPATCH,
                WRENCH, MILL, WHEEL, WIND, RIG);
            // Same component as the survival drop, without a custom name or a new item ID.
            var tested = new ItemStack(RIG);
            tested.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(SteamRig.TESTED, true));
            out.accept(tested);
            out.accept(CORE);
        });
        var parts = tab("parts", workshop, GEAR, (params, out) ->
            add(out, SHAFT, FITTING, GEAR, BLANK, PRECISION, BEARING, PIPE, RATED, VALVE,
                RAW_MOLD, MOLD, GRIT, LINING));
        var expedition = tab("expedition", parts, HOOK, (params, out) ->
            add(out, PACK, FLAG, SIGNAL, HOOK, SWING_HOOK, REEL_HOOK, THERMAL, RECALL, DAGGER, HAMMER,
                HUNTER_CHESTPLATE, HUNTER_BOOTS, RANGER_CHESTPLATE, RANGER_BOOTS,
                KNIGHT_CHESTPLATE, KNIGHT_BOOTS, RUNNER_CHESTPLATE, RUNNER_BOOTS, LAMP, BELT, MITT));
        tab("living", expedition, STEW, (params, out) ->
            add(out, TERRACE, GLOVE, TABLE_BLOCK, KETTLE_BLOCK, OVEN_BLOCK, RECIPE_NOTE, HONEY_LOAF, FLOUR, CLAY_POT, POT, RATION, STEW, TEA, JUICE, TILES));
        TABS.register(bus);
    }

    private static ResourceKey<CreativeModeTab> tab(String name, ResourceKey<CreativeModeTab> previous,
            ItemLike icon, CreativeModeTab.DisplayItemsGenerator contents) {
        return TABS.register(name, () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup." + ID + "." + name))
            .icon(() -> new ItemStack(icon))
            .withTabsBefore(previous)
            .displayItems(contents)
            .build()).getKey();
    }

    private static void add(CreativeModeTab.Output out, ItemLike... items) {
        for (var item : items) out.accept(item);
    }
}
