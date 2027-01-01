package dev.craftingepochs;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.*;
import java.util.function.Supplier;

@Mod(Epochs.ID)
public final class Epochs {
    public static final String ID = "craftingepochs";
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);

    static final DeferredBlock<PumpRoom.Console> ENTRANCE=BLOCKS.register("pump_entrance",PumpRoom.Console::new);
    static final DeferredBlock<PumpRoom.Console> INLET=BLOCKS.register("pump_inlet",PumpRoom.Console::new);
    static final DeferredBlock<PumpRoom.Console> OUTLET=BLOCKS.register("pump_outlet",PumpRoom.Console::new);
    static final DeferredBlock<PumpRoom.Console> PUMP_CORE=BLOCKS.register("pump_core",PumpRoom.Console::new);
    static final DeferredBlock<PumpRoom.Console> CACHE=BLOCKS.register("pump_cache",PumpRoom.Console::new);
    static final DeferredBlock<PumpRoom.Console> RETURN=BLOCKS.register("pump_return",PumpRoom.Console::new);
    static final DeferredBlock<PortalBlock> PORTAL=BLOCKS.register("valley_portal",PortalBlock::new);
    static final DeferredBlock<PortalBlock.Frame> FRAME_BLOCK=BLOCKS.register("gate_frame",PortalBlock.Frame::new);
    private static DeferredBlock<CraftStation> station(String id,WorkSite site){
        var b=BLOCKS.register(id,()->new CraftStation(site));
        ITEMS.registerSimpleBlockItem(b);
        return b;
    }
    static final DeferredBlock<CraftStation> ASSEMBLY_BLOCK=station("assembly_bench",WorkSite.ASSEMBLY),
        FORGE_BLOCK=station("artisan_forge",WorkSite.FORGE), KETTLE_BLOCK=station("camp_kettle",WorkSite.KETTLE),
        OVEN_BLOCK=station("clay_oven",WorkSite.OVEN);
    static final DeferredItem<RecipeNote> RECIPE_NOTE=ITEMS.registerItem("honey_recipe",RecipeNote::new);
    static final DeferredItem<Item> HONEY_LOAF=ITEMS.registerSimpleItem("honey_flatbread",new Item.Properties().food(
        new net.minecraft.world.food.FoodProperties.Builder().nutrition(7).saturationModifier(.7f)
            .effect(()->new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION,100),1f).build()));
    static final DeferredBlock<Machine> DESK = machine("desk");
    static final DeferredBlock<Machine> MILL = machine("mill");
    static final DeferredBlock<Machine> WHEEL = machine("wheel");
    static final DeferredBlock<Machine> WIND = machine("windmill");
    static final DeferredBlock<Cargo.Station> DEPOT = BLOCKS.register("depot",()->new Cargo.Station(true));
    static final DeferredBlock<Cargo.Station> DISPATCH = BLOCKS.register("dispatch",()->new Cargo.Station(false));
    static { ITEMS.registerSimpleBlockItem(DEPOT); ITEMS.registerSimpleBlockItem(DISPATCH); }
    static final DeferredBlock<TrailMarker> FLAG = BLOCKS.register("trail_flag",()->new TrailMarker(false));
    static final DeferredBlock<TrailMarker> SIGNAL = BLOCKS.register("signal_torch",()->new TrailMarker(true));
    static { ITEMS.registerSimpleBlockItem(FLAG); ITEMS.registerSimpleBlockItem(SIGNAL); }
    static final DeferredItem<FieldKit> HOOK=ITEMS.registerItem("hook",p->new FieldKit(p,FieldKit.Kind.HOOK,128));
    static final DeferredItem<SwingHook> SWING_HOOK=ITEMS.registerItem("swing_hook",p->new SwingHook(p,false));
    static final DeferredItem<SwingHook> REEL_HOOK=ITEMS.registerItem("reel_hook",p->new SwingHook(p,true));
    static final DeferredItem<FieldKit> THERMAL=ITEMS.registerItem("thermal",p->new FieldKit(p,FieldKit.Kind.THERMAL,192));
    static final DeferredItem<FieldKit> RECALL=ITEMS.registerItem("recall",p->new FieldKit(p,FieldKit.Kind.RECALL,32));
    static final DeferredItem<Gear> HUNTER_CHESTPLATE=ITEMS.registerItem("hunter_chestplate",p->new Gear(p,Gear.Role.HUNTER,ArmorItem.Type.CHESTPLATE));
    static final DeferredItem<Gear> HUNTER_BOOTS=ITEMS.registerItem("hunter_boots",p->new Gear(p,Gear.Role.HUNTER,ArmorItem.Type.BOOTS));
    static final DeferredItem<Gear> RANGER_CHESTPLATE=ITEMS.registerItem("ranger_chestplate",p->new Gear(p,Gear.Role.RANGER,ArmorItem.Type.CHESTPLATE));
    static final DeferredItem<Gear> RANGER_BOOTS=ITEMS.registerItem("ranger_boots",p->new Gear(p,Gear.Role.RANGER,ArmorItem.Type.BOOTS));
    static final DeferredItem<Gear> KNIGHT_CHESTPLATE=ITEMS.registerItem("knight_chestplate",p->new Gear(p,Gear.Role.KNIGHT,ArmorItem.Type.CHESTPLATE));
    static final DeferredItem<Gear> KNIGHT_BOOTS=ITEMS.registerItem("knight_boots",p->new Gear(p,Gear.Role.KNIGHT,ArmorItem.Type.BOOTS));
    static final DeferredItem<Gear> RUNNER_CHESTPLATE=ITEMS.registerItem("runner_chestplate",p->new Gear(p,Gear.Role.RUNNER,ArmorItem.Type.CHESTPLATE));
    static final DeferredItem<Gear> RUNNER_BOOTS=ITEMS.registerItem("runner_boots",p->new Gear(p,Gear.Role.RUNNER,ArmorItem.Type.BOOTS));
    static final DeferredItem<Gear> LAMP=ITEMS.registerItem("lamp",p->new Gear(p,Gear.Role.MINER,ArmorItem.Type.HELMET));
    static final DeferredItem<Gear> BELT=ITEMS.registerItem("belt",p->new Gear(p,Gear.Role.BUILDER,ArmorItem.Type.LEGGINGS));
    static final DeferredItem<Item> MITT=material("artisan_mitt","副手佩戴 · 手摇一次储存 4 秒动力");
    static final DeferredItem<Item> WRENCH = ITEMS.registerItem("wrench",p->new Item(p){
        @Override public void appendHoverText(ItemStack stack,TooltipContext context,
                java.util.List<net.minecraft.network.chat.Component> lines,TooltipFlag flag){
            lines.add(net.minecraft.network.chat.Component.literal("右键转向 · 潜行右键两次拆下设备"));
        }
        @Override public net.minecraft.world.InteractionResult onItemUseFirst(ItemStack stack,net.minecraft.world.item.context.UseOnContext ctx){
            return Dismantle.use(ctx);
        }
    },new Item.Properties().durability(250));
    static final DeferredItem<FieldTools.Weapon> DAGGER = ITEMS.registerItem("dagger",p->new FieldTools.Weapon(p,true));
    static final DeferredItem<FieldTools.Weapon> HAMMER = ITEMS.registerItem("war_hammer",p->new FieldTools.Weapon(p,false));
    static final DeferredItem<Item> SPEED_KIT = material("speed_kit","队长手持右键研发台 · 团队研发速度翻倍");
    static final DeferredItem<Item> QUEUE_KIT = material("queue_kit","队长手持右键研发台 · 增加一个候补位");
    static final DeferredItem<Item> RAW_MOLD = material("raw_mold","放入熔炉烧制成陶模");
    static final DeferredItem<Item> MOLD = material("mold","用于金属铸造研究和铜管成形");
    static final DeferredItem<Item> GRIT = material("copper_grit","粗铜研磨所得 · 矿物加工后可提铜，或用于制作轴承");
    static final DeferredItem<Item> PIPE = material("copper_pipe","放入试验锅炉制成耐压铜管");
    static final DeferredItem<Item> LINING = material("lining","耐火陶瓷 · 用于高级冶金、试验锅炉和调节件");
    static final DeferredItem<Item> BEARING = material("bearing","用于精密结构、活塞和蒸汽调节件");
    static final DeferredItem<Item> RATED = material("rated_pipe","试压合格 · 用于门楼研究和蒸汽核心");
    static final DeferredItem<Item> VALVE = material("regulator","用于制造蒸汽工业核心模块");
    static final DeferredBlock<SteamRig> RIG = BLOCKS.register("steam_rig",SteamRig::new);
    static { ITEMS.registerSimpleBlockItem(RIG); }
    static final DeferredItem<Item> FLOUR = material("flour","单放小麦研磨 · 用于远行炊事、干粮和炖肉");
    static final DeferredItem<Item> CLAY_POT = material("clay_pot","用原版熔炉烧制为陶锅");
    static final DeferredItem<Item> POT = material("pot","与面粉、牛排在篝火铁锅做炖肉 · 吃完返还");
    static final DeferredBlock<net.minecraft.world.level.block.Block> TILES = BLOCKS.registerSimpleBlock("roof_tiles",
        net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.TERRACOTTA));
    static { ITEMS.registerSimpleBlockItem(TILES); }
    static final DeferredItem<HarvestGlove> GLOVE = ITEMS.registerItem("harvest_glove",HarvestGlove::new,new Item.Properties().durability(192));
    static final DeferredItem<TravelPack> PACK = ITEMS.registerItem("travel_pack",TravelPack::new,new Item.Properties().stacksTo(1));
    static final DeferredBlock<Terrace> TERRACE=BLOCKS.register("terrace",Terrace::new);
    static { ITEMS.registerSimpleBlockItem(TERRACE); }
    static final DeferredBlock<MealTable> TABLE_BLOCK=BLOCKS.register("meal_table",MealTable::new);
    static { ITEMS.registerSimpleBlockItem(TABLE_BLOCK); }
    static final DeferredItem<TrailDrink> TEA=ITEMS.registerItem("honey_tea",p->new TrailDrink(p,true));
    static final DeferredItem<TrailDrink> JUICE=ITEMS.registerItem("berry_drink",p->new TrailDrink(p,false));
    static final DeferredItem<TrailMeal> RATION = ITEMS.registerItem("ration",p->new TrailMeal(p,false));
    static final DeferredItem<TrailMeal> STEW = ITEMS.registerItem("miner_stew",p->new TrailMeal(p,true));
    static final DeferredItem<Item> DRAWING = material("machining_notes",
            "在研发台或便携终端录入，学会机械加工","掌握水力或风力后可装配精密坯件","精密坯件 + 铁件 → 直驱加工机 → 精密件");
    static final DeferredItem<Item> RELIC = described("tide_rotor",new Item.Properties().stacksTo(1),
            "加工机耗时减半，仍需动力","放在背包里，在加工机面板点击装回澜轮","可拆卸，无法制造");
    static final DeferredItem<GuideBook> GUIDE=ITEMS.registerItem("field_guide",GuideBook::new,new Item.Properties().stacksTo(1));
    static final DeferredItem<TerminalItem> TERMINAL = ITEMS.registerItem("terminal",TerminalItem::new,new Item.Properties().stacksTo(1));
    static final Supplier<MenuType<CraftMenu>> CRAFT_MENU=MENUS.register("craft_station",()->IMenuTypeExtension.create(CraftMenu::new));
    static final Supplier<MenuType<net.minecraft.world.inventory.ChestMenu>> PACK_MENU=MENUS.register("pack",()->IMenuTypeExtension.create(PackMenu::new));
    static final Supplier<MenuType<PlantMenu>> PLANT=MENUS.register("plant",
        () -> IMenuTypeExtension.create(PlantMenu::new));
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

    private static DeferredItem<Item> material(String name,String... hints){
        return described(name,new Item.Properties(),hints);
    }
    private static DeferredItem<Item> described(String name,Item.Properties properties,String... hints){
        return ITEMS.registerItem(name,props->new Item(props){
            @Override public void appendHoverText(ItemStack stack,TooltipContext context,
                    java.util.List<net.minecraft.network.chat.Component> lines,TooltipFlag flag){
                for(var hint:hints)lines.add(net.minecraft.network.chat.Component.literal(hint));
            }
        },properties);
    }
    private static DeferredBlock<Machine> machine(String id) {
        var block = BLOCKS.register(id, () -> new Machine());
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public Epochs(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ArchiveLoot.SERIALIZERS.register(bus);
        TravelPack.TYPES.register(bus);
        TrailMeal.EFFECTS.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(TravelPack::onDrops);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(TrailMeal::onMining);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Gate::pulse);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Expedition::commands);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(WorkshopCommands::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Expedition::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Expedition::stopped);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FieldTools::onAttack);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PumpRoom::guard);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PumpRoom::death);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PumpProtection::broken);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PumpProtection::placed);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PumpProtection::explode);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PumpProtection::piston);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Gear::tickPlayer);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Gear::arrows);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Gear::defend);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Gear::brace);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Gear::land);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(FieldKit::insulate);
        TYPES.register(bus);
        MENUS.register(bus);
        bus.addListener(GuideBook::network);
        bus.addListener(FieldNetwork::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PortalLinks::broken);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GuideBook::login);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(GuideBook::tick);
        bus.addListener(Epochs::ports);
        WorkshopTabs.register(bus);
    }

    static void ports(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TYPE.get(), Workshop::port);
    }
}
