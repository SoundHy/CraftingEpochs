package dev.craftingepochs;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.*;
import java.util.function.Supplier;

@Mod(Epochs.ID)
public final class Epochs {
    public static final String ID = "craftingepochs";
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);

    static final DeferredBlock<Machine> DESK = machine("desk");
    static final DeferredBlock<Machine> MILL = machine("mill");
    static final DeferredBlock<Machine> WHEEL = machine("wheel");
    static final DeferredBlock<Machine> WIND = machine("windmill");
    static final DeferredItem<Item> DRAWING = ITEMS.registerSimpleItem("machining_notes");
    static final DeferredItem<Item> RELIC = ITEMS.registerSimpleItem("tide_rotor",new Item.Properties().stacksTo(1));
    static final DeferredItem<TerminalItem> TERMINAL = ITEMS.registerItem("terminal",TerminalItem::new,new Item.Properties().stacksTo(1));
    static final Supplier<MenuType<TerminalMenu>> PORTABLE = MENUS.register("terminal",
        () -> IMenuTypeExtension.create(TerminalMenu::new));
    static final DeferredItem<Item> BLANK = ITEMS.registerSimpleItem("blank");
    static final DeferredItem<Item> PRECISION = ITEMS.registerSimpleItem("precision");
    static final DeferredItem<Item> CORE = ITEMS.registerSimpleItem("steam_core");
    static final DeferredItem<Item> SHAFT = ITEMS.registerSimpleItem("shaft");
    static final DeferredItem<Item> FITTING = ITEMS.registerSimpleItem("fitting");
    static final DeferredItem<Item> GEAR = ITEMS.registerSimpleItem("gear");
    static final Supplier<BlockEntityType<Workshop>> TYPE = TYPES.register("workshop",
        () -> BlockEntityType.Builder.of(Workshop::new, DESK.get(), MILL.get(), WHEEL.get(), WIND.get()).build(null));
    static final Supplier<MenuType<BenchMenu>> MENU = MENUS.register("workshop",
        () -> IMenuTypeExtension.create(BenchMenu::new));

    private static DeferredBlock<Machine> machine(String id) {
        var block = BLOCKS.register(id, () -> new Machine());
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public Epochs(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ArchiveLoot.SERIALIZERS.register(bus);
        TYPES.register(bus);
        MENUS.register(bus);
        bus.addListener(Epochs::ports);
        bus.addListener(Epochs::creative);
    }

    static void ports(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TYPE.get(), Workshop::port);
    }

    static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS)
            ITEMS.getEntries().forEach(entry -> event.accept(entry.get()));
    }
}
