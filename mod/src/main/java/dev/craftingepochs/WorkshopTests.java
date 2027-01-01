package dev.craftingepochs;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.neoforged.neoforge.gametest.*;
import static dev.craftingepochs.Epochs.*;

@GameTestHolder(Epochs.ID)
@PrefixGameTestTemplate(false)
public final class WorkshopTests {
    @GameTest(template="test_room")
    public static void creativeCategories(GameTestHelper h){
        var level=h.getLevel();
        CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(),false,level.registryAccess());
        var registry=net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB;
        var items=new java.util.HashSet<Item>();
        int tabs=0, tested=0;
        for(var tab:registry){
            if(!ID.equals(registry.getKey(tab).getNamespace()))continue;
            tabs++;
            h.assertTrue(!tab.getIconItem().isEmpty() && !tab.getDisplayItems().isEmpty(),"empty creative tab");
            for(var stack:tab.getDisplayItems()){
                h.assertTrue(CreativeModeTabs.searchTab().contains(stack),"not searchable: "+stack);
                h.assertTrue(!registry.get(CreativeModeTabs.FUNCTIONAL_BLOCKS).contains(stack),"duplicate vanilla tab entry");
                var state=stack.getOrDefault(net.minecraft.core.component.DataComponents.BLOCK_STATE,
                    net.minecraft.world.item.component.BlockItemStateProperties.EMPTY);
                if(stack.is(RIG.asItem()) && Boolean.TRUE.equals(state.get(SteamRig.TESTED))){
                    tested++;
                    continue;
                }
                h.assertTrue(items.add(stack.getItem()),"duplicate creative item: "+stack);
            }
        }
        h.assertTrue(tabs==4 && tested==1,"missing creative category or tested boiler");
        for(var entry:ITEMS.getEntries())
            h.assertTrue(items.contains(entry.get()),"missing creative item: "+entry.getId());
        h.assertTrue(items.size()==ITEMS.getEntries().size(),"unexpected creative item");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void boilerPanel(GameTestHelper h){
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"PanelTest"));
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        var bag=p.getInventory();
        p.setPos(pos.getCenter());
        var data=Research.of(level);
        var team=data.get(p.getUUID(),level.getGameTime());
        level.setBlockAndUpdate(pos,RIG.get().defaultBlockState());
        var a=new PlantMenu(1,bag,pos,PlantMenu.Kind.BOILER,null);
        bag.setItem(9,new ItemStack(PIPE.get(),2));
        a.quickMoveStack(p,1);
        h.assertTrue(a.tray.getItem(0).getCount()==2 && !a.slots.get(0).mayPlace(new ItemStack(RATED.get())),"boiler input");
        a.clickMenuButton(p,PlantMenu.LOAD);
        h.assertTrue(a.data.get(3)==0 && a.tray.getItem(0).getCount()==2,"bypassed steam research");
        team.known=1<<Plans.STEAM;
        a.clickMenuButton(p,PlantMenu.LOAD);
        h.assertTrue(a.data.get(1)==0 && a.data.get(2)==0 && a.tray.getItem(0).getCount()==2,"cold or dry load");
        level.setBlockAndUpdate(pos.below(),Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT,true));
        level.setBlockAndUpdate(pos.east(),Blocks.WATER.defaultBlockState());
        h.assertTrue(a.clickMenuButton(p,PlantMenu.LOAD) && !a.clickMenuButton(p,PlantMenu.LOAD) && !a.clickMenuButton(p,PlantMenu.TAKE),"duplicate or premature action");
        h.assertTrue(a.tray.getItem(0).getCount()==1 && a.data.get(0)==1,"load not synced");
        for(int i=0;i<10;i++)RIG.get().tick(level.getBlockState(pos),level,pos,level.random);
        h.assertTrue(!a.clickMenuButton(p,PlantMenu.LOAD) && a.clickMenuButton(p,PlantMenu.TAKE) && !a.clickMenuButton(p,PlantMenu.TAKE),"stale button");
        h.assertTrue(team.tested && bag.countItem(RATED.get())==1,"no trial credit");
        level.removeBlock(pos,false);
        h.assertTrue(!a.clickMenuButton(p,PlantMenu.LOAD) && a.tray.getItem(0).getCount()==1,"removed station consumed material");
        a.removed(p);
        h.assertTrue(a.tray.isEmpty() && bag.countItem(PIPE.get())==1,"input return");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void drivePanel(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        p.setPos(pos.getCenter());
        level.setBlockAndUpdate(pos,WIND.get().defaultBlockState().setValue(Machine.FACE,Direction.NORTH));
        level.setBlockAndUpdate(pos.north(),Blocks.STONE.defaultBlockState());
        var wind=new PlantMenu(1,p.getInventory(),pos,PlantMenu.Kind.WIND,null);
        h.assertTrue(wind.data.get(0)==0 && wind.data.get(3)==-1,"wrong blocker");
        level.removeBlock(pos.north(),false);
        wind.broadcastChanges();
        h.assertTrue(wind.data.get(0)==1,"wind not idling");
        level.setBlockAndUpdate(pos.east(),MILL.get().defaultBlockState());
        wind.broadcastChanges();
        h.assertTrue(wind.data.get(0)==2 && wind.data.get(1)==1,"wind target");
        level.setBlockAndUpdate(pos,WHEEL.get().defaultBlockState());
        var water=new PlantMenu(2,p.getInventory(),pos,PlantMenu.Kind.WATER,null);
        h.assertTrue(!wind.stillValid(p) && water.data.get(0)==0,"stale wind or dry wheel");
        level.setBlockAndUpdate(pos.below(),Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,3));
        water.broadcastChanges();
        h.assertTrue(water.data.get(0)==2 && !water.clickMenuButton(p,PlantMenu.TAKE),"water status/action");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void dispatchPanel(GameTestHelper h){
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"PanelTest"));
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,2,3));
        p.setPos(pos.getCenter());
        level.setBlockAndUpdate(pos,DISPATCH.get().defaultBlockState());
        var dispatch=new PlantMenu(1,p.getInventory(),pos,PlantMenu.Kind.DISPATCH,null);
        var slot=dispatch.slots.get(0);
        h.assertTrue(slot.mayPlace(new ItemStack(Items.WHEAT)) && !slot.mayPlace(new ItemStack(Items.IRON_PICKAXE)),"dispatch filter");
        dispatch.tray.setItem(0,new ItemStack(Items.WHEAT,12));
        dispatch.clickMenuButton(p,PlantMenu.SEND);
        h.assertTrue(dispatch.tray.getItem(0).getCount()==12 && !dispatch.clickMenuButton(p,PlantMenu.LOAD),"invalid shipment");
        dispatch.removed(p);
        h.assertTrue(p.getInventory().countItem(Items.WHEAT)==12,"returned wrong stack");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void portableProgress(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TERMINAL.get()));
        var level=h.getLevel();
        var data=Research.of(level);
        var menu=new TerminalMenu(1,bag,InteractionHand.MAIN_HAND,TerminalMenu.roster(p,0));
        h.assertTrue(menu.slots.stream().filter(slot->slot.isActive()).count()==36,"inventory not visible on open");
        menu.tray.setItem(0,new ItemStack(DRAWING.get(),2));
        menu.clickMenuButton(p,TerminalMenu.NOTES);
        menu.clickMenuButton(p,TerminalMenu.NOTES);
        menu.broadcastChanges();
        h.assertTrue(menu.tray.getItem(0).getCount()==1 && (menu.data.get(6)&4)!=0 && !Plans.usable(menu.known(),Plans.MACHINING),"drawing state");
        var reg=level.registryAccess();
        var team=Research.load(data.save(new CompoundTag(),reg),reg).get(p.getUUID(),level.getGameTime());
        h.assertTrue(team.fromDrawing && team.learned(Plans.MACHINING),"drawing provenance");
        var chest=new ItemStack(Items.IRON_CHESTPLATE);
        chest.setDamageValue(100);
        bag.add(new ItemStack(Items.IRON_INGOT));
        menu.tray.setItem(0,chest);
        menu.clickMenuButton(p,TerminalMenu.REPAIR);
        h.assertTrue(chest.getDamageValue()==100 && bag.countItem(Items.IRON_INGOT)==1,"charged for incomplete repair");
        bag.add(new ItemStack(Items.IRON_INGOT));
        menu.clickMenuButton(p,TerminalMenu.REPAIR);
        h.assertTrue(!chest.isDamaged() && bag.countItem(Items.IRON_INGOT)==0,"armor price");
        var hook=new ItemStack(HOOK.get());
        hook.setDamageValue(100);
        h.assertTrue(FieldTools.quote(hook,bag,0).cost()==null && FieldTools.quote(hook,bag,1<<Plans.SURVEY).cost().item()==Items.IRON_INGOT,"hook repair");
        var plans=java.util.List.of(Plans.MAKE);
        var matches=Plans.visible(plans,bag,0,Plans.Category.ALL,"挖矿",p1->true);
        h.assertTrue(matches.size()==6 && Plans.visible(plans,bag,0,Plans.Category.ALL,"制齿",p1->true).isEmpty(),"purpose search bypassed unlock");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void guideDelivery(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        GuideBook.grant(p);
        GuideBook.grant(p);
        h.assertTrue(bag.countItem(GUIDE.get())==1,"duplicate login grant");
        bag.clearContent();
        GuideBook.grant(p);
        h.assertTrue(bag.countItem(GUIDE.get())==0,"book reissued after loss");
        var input=net.minecraft.world.item.crafting.CraftingInput.of(2,1,
            java.util.List.of(new ItemStack(Items.BIRCH_PLANKS),new ItemStack(Items.PAPER)));
        var match=h.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,h.getLevel());
        h.assertTrue(match.isPresent() && match.get().value().assemble(input,h.getLevel().registryAccess()).is(GUIDE.get()),"missing recovery recipe");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void guideTeam(GameTestHelper h){
        var data=new Research();
        var host=UUID.randomUUID();
        var member=UUID.randomUUID();
        var solo=data.get(member,0);
        solo.known=1<<Plans.MACHINING;
        h.assertTrue(GuideBook.Goal.PRECISION.done(GuideBook.flags(solo)) && !GuideBook.Goal.BLANK.done(GuideBook.flags(solo)),"drawing bypassed drive");
        data.mark(solo,GuideBook.DESK_OPEN);
        h.assertTrue(data.parties.offer(host,host,member,0) && data.parties.accept(member,host,"A",member,"B",1),"team creation");
        var shared=data.get(member,1);
        data.mark(shared,GuideBook.SENT);
        shared.tested=true;
        shared.known=(1<<Plans.COUNT)-1;
        var bits=GuideBook.flags(data.get(host,1));
        h.assertTrue(GuideBook.Goal.values().length<=64 && GuideBook.Goal.DELIVERY.done(bits) && GuideBook.Goal.PRESSURE.done(bits),"team progress");
        h.assertTrue(!GuideBook.Goal.GEAR.done(bits) && !GuideBook.Goal.IGNITION.done(bits),"research awarded physical actions");
        var reg=h.getLevel().registryAccess();
        var copy=Research.load(data.save(new CompoundTag(),reg),reg);
        h.assertTrue(GuideBook.flags(copy.get(member,2))==bits,"progress lost");
        h.assertTrue(copy.parties.remove(member,member) && GuideBook.flags(copy.get(member,2))==GuideBook.flags(solo),"team leaked after leaving");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void millGuide(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var level=h.getLevel();
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,MILL.get());
        p.setPos(h.absolutePos(pos).getCenter());
        Workshop w=h.getBlockEntity(pos);
        w.assign(p);
        var menu=new BenchMenu(1,p.getInventory(),w);
        var team=Research.of(level).get(p.getUUID(),level.getGameTime());
        menu.clickMenuButton(p,BenchMenu.INSTALL);
        h.assertTrue(!GuideBook.Goal.ROTOR.done(GuideBook.flags(team)),"phantom install");
        p.getInventory().add(new ItemStack(RELIC.get()));
        menu.clickMenuButton(p,BenchMenu.INSTALL);
        h.assertTrue(GuideBook.Goal.ROTOR.done(GuideBook.flags(team)) && menu.data.get(3)==1,"real install");
        w.items.setStackInSlot(0,new ItemStack(SHAFT.get()));
        h.assertTrue(w.issue()==1,"no fitting");
        w.items.setStackInSlot(1,new ItemStack(FITTING.get()));
        w.impulse=40;
        for(int i=0;i<39;i++)w.tick(level,w.getBlockState());
        menu.broadcastChanges();
        h.assertTrue(menu.data.get(0)==78 && menu.data.get(4)==1 && !GuideBook.Goal.GEAR.done(GuideBook.flags(team)),"early award");
        w.tick(level,w.getBlockState());
        h.assertTrue(GuideBook.Goal.GEAR.done(GuideBook.flags(team)) && w.items.getStackInSlot(2).is(GEAR.get()),"gear completion");
        w.items.setStackInSlot(0,new ItemStack(Items.WHEAT));
        h.assertTrue(w.issue()==2,"output obstruction");
        w.items.setStackInSlot(2,ItemStack.EMPTY);
        w.impulse=2;
        w.tick(level,w.getBlockState());
        menu.broadcastChanges();
        h.assertTrue(menu.data.get(0)==2,"wrong wheat progress");
        w.items.setStackInSlot(0,new ItemStack(BLANK.get()));
        w.items.setStackInSlot(1,new ItemStack(FITTING.get()));
        menu.broadcastChanges();
        h.assertTrue(menu.data.get(0)==0 && menu.data.get(1)==3,"old progress or hand-powered precision");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void archive(GameTestHelper h) {
        Research data=new Research();
        var user=UUID.randomUUID();
        var bag=h.makeMockPlayer(GameType.SURVIVAL).getInventory();
        bag.add(new ItemStack(Items.BIRCH_LOG,4));
        h.assertTrue(!data.start(user,0,3,()->true),"bypassed dependencies");
        h.assertTrue(!data.start(user,0,0,()->Plans.pay(bag,Plans.STUDY[0])),"missing stone");
        h.assertTrue(bag.countItem(Items.BIRCH_LOG)==4,"partial charge");
        bag.add(new ItemStack(Items.COBBLESTONE,8));
        h.assertTrue(data.start(user,0,0,()->Plans.pay(bag,Plans.STUDY[0])),"research failed");
        h.assertTrue(!data.start(user,0,0,()->Plans.pay(bag,Plans.STUDY[0])),"duplicate submission");
        h.assertTrue(bag.countItem(Items.BIRCH_LOG)==2,"double charge");
        var reg=h.getLevel().registryAccess();
        var restored=Research.load(data.save(new CompoundTag(),reg),reg);
        h.assertTrue(!restored.get(user,599).learned(0),"premature unlock");
        h.assertTrue(restored.get(user,600).ready(1),"timer failed after reload");
        h.assertTrue(!restored.get(UUID.randomUUID(),601).learned(0),"technology leaked");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void mill(GameTestHelper h) {
        BlockPos p=new BlockPos(2,2,2), wheel=p.east();
        h.setBlock(p,MILL.get());
        var level=h.getLevel();
        Workshop w=h.getBlockEntity(p);
        var port=w.port(Direction.DOWN);
        h.assertTrue(port.insertItem(2,new ItemStack(GEAR.get()),false).getCount()==1,"output injection");
        port.insertItem(0,new ItemStack(SHAFT.get(),2),false);
        port.insertItem(1,new ItemStack(FITTING.get(),2),false);
        h.assertTrue(port.extractItem(0,1,false).isEmpty(),"hopper stole input");
        w.crank(h.makeMockPlayer(GameType.SURVIVAL));
        for(int i=0;i<25;i++) w.tick(level,w.getBlockState());
        h.assertTrue(w.progress==20,"manual stroke");
        CompoundTag saved=w.saveWithoutMetadata(level.registryAccess());
        w.items.setStackInSlot(0,ItemStack.EMPTY);
        w.progress=0;
        w.loadWithComponents(saved,level.registryAccess());
        h.assertTrue(w.progress==20 && w.items.getStackInSlot(0).getCount()==2,"lost state on reload");
        h.setBlock(wheel,WHEEL.get());
        h.setBlock(wheel.below(),Blocks.WATER);
        h.assertTrue(!w.powered(),"source powers wheel");
        var water=Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,2);
        h.setBlock(wheel.below(),water);
        for(int i=0;i<30;i++) w.tick(level,w.getBlockState());
        h.setBlock(wheel.below(),Blocks.AIR);
        w.tick(level,w.getBlockState());
        h.assertTrue(w.progress==50,"lost progress on outage");
        h.setBlock(wheel.below(),water);
        w.items.setStackInSlot(2,new ItemStack(GEAR.get(),64));
        w.tick(level,w.getBlockState());
        h.assertTrue(w.progress==50 && w.items.getStackInSlot(1).getCount()==2,"blocked output consumed inputs");
        port.extractItem(2,64,false);
        for(int i=0;i<30;i++) w.tick(level,w.getBlockState());
        h.assertTrue(port.extractItem(2,64,false).is(GEAR.get()),"no physical gear");
        h.assertTrue(port.getStackInSlot(0).getCount()==1 && port.getStackInSlot(1).getCount()==1,"wrong cost");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void bench(GameTestHelper h) {
        var pos=new BlockPos(1,1,1);
        h.setBlock(pos,DESK.get());
        Workshop w=h.getBlockEntity(pos);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var a=h.absolutePos(pos);
        player.setPos(a.getX()+0.5,a.getY()+1,a.getZ()+0.5);
        var menu=w.createMenu(1,player.getInventory(),player);
        menu.bag.setItem(0,new ItemStack(Items.OAK_LOG,2));
        menu.bag.setItem(1,new ItemStack(Items.COBBLESTONE,4));
        h.assertTrue(!menu.clickMenuButton(player,Plans.COUNT+3),"locked mill crafted");
        h.assertTrue(menu.clickMenuButton(player,0) && menu.bag.isEmpty(),"inventory payment");
        h.assertTrue(!menu.clickMenuButton(player,0),"duplicate button");
        h.setBlock(pos,Blocks.AIR);
        h.assertTrue(!menu.stillValid(player),"broken desk usable");
        var data=Research.of(h.getLevel());
        long now=h.getLevel().getServer().overworld().getGameTime();
        h.assertTrue(data.get(player.getUUID(),now+600).learned(0),"broken desk lost team tech");
        h.setBlock(pos,DESK.get());
        Workshop second=h.getBlockEntity(pos);
        var inv=player.getInventory();
        var other=second.createMenu(2,inv,player);
        inv.add(new ItemStack(Items.STICK,2));
        inv.add(new ItemStack(Items.COBBLESTONE,3));
        h.assertTrue(produce(h,other,player,Plans.COUNT) && inv.countItem(Items.STONE_AXE)==1,"assembly");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void hopper(GameTestHelper h){
        BlockPos p=new BlockPos(2,2,2);
        h.setBlock(p.below(),Blocks.HOPPER);
        h.setBlock(p,MILL.get());
        h.setBlock(p.east(),WHEEL.get());
        h.setBlock(p.east().below(),Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,2));
        Workshop mill=h.getBlockEntity(p);
        var inv=mill.port(Direction.UP);
        inv.insertItem(0,new ItemStack(Items.RAW_IRON),false);
        for(int i=0;i<80;i++) mill.tick(h.getLevel(),mill.getBlockState());
        net.minecraft.world.level.block.entity.HopperBlockEntity hopper=h.getBlockEntity(p.below());
        h.assertTrue(net.minecraft.world.level.block.entity.HopperBlockEntity.suckInItems(h.getLevel(),hopper),"hopper extraction");
        h.assertTrue(hopper.countItem(Items.IRON_NUGGET)==1 && inv.getStackInSlot(2).getCount()==9,"iron yield");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void wind(GameTestHelper h) {
        BlockPos p=new BlockPos(2,2,4), wind=p.east(), obstacle=wind.north(2).west();
        h.setBlock(p,MILL.get());
        h.setBlock(wind,WIND.get());
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        Workshop mill=h.getBlockEntity(p);
        mill.assign(player);
        var level=h.getLevel();
        var data=Research.of(level);
        var team=data.get(player.getUUID(),level.getGameTime());
        team.known=15;
        h.assertTrue(!team.ready(Plans.MACHINING),"no source researched");
        team.known|=1<<5;
        h.assertTrue(team.ready(Plans.MACHINING) && Plans.ready(1<<4,Plans.MACHINING),"alternative power branch");
        team.known|=1<<Plans.MACHINING;
        h.assertTrue(!team.ready(Plans.GATE),"missing production proof");
        mill.io.insertItem(0,new ItemStack(BLANK.get()),false);
        mill.io.insertItem(1,new ItemStack(FITTING.get()),false);
        h.assertTrue(mill.drive()==2,"windmill failed to drive");
        for(int i=0;i<40;i++)mill.tick(level,mill.getBlockState());
        h.setBlock(obstacle,Blocks.GLASS);
        mill.crank(player);
        mill.tick(level,mill.getBlockState());
        h.assertTrue(mill.issue()==3 && mill.progress==40 && !team.machined,"wind obstruction or crank bypass");
        CompoundTag saved=mill.saveWithoutMetadata(level.registryAccess());
        h.setBlock(p,Blocks.AIR);
        h.setBlock(p,MILL.get());
        mill=h.getBlockEntity(p);
        mill.loadWithComponents(saved,level.registryAccess());
        h.setBlock(obstacle,Blocks.AIR);
        for(int i=0;i<40;i++)mill.tick(level,mill.getBlockState());
        h.assertTrue(team.machined && !team.ready(Plans.GATE) && mill.io.getStackInSlot(2).is(PRECISION.get()),"lost operator or precise output");
        h.assertTrue(mill.io.getStackInSlot(0).isEmpty() && mill.io.getStackInSlot(1).isEmpty(),"free part");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void gate(GameTestHelper h) {
        var level=h.getLevel();
        var pos=new BlockPos(2,1,3);
        h.setBlock(pos,DESK.get().defaultBlockState().setValue(Machine.FACE,Direction.WEST));
        Workshop desk=h.getBlockEntity(pos);
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=player.getInventory();
        var data=Research.of(level);
        var team=data.get(player.getUUID(),level.getGameTime());
        team.known=(1<<Plans.COUNT)-1;
        team.machined=true;
        team.tested=true;
        BlockPos centre=pos.east(2);
        for(int x=-2;x<=2;x++){
            h.setBlock(centre.south(x),Blocks.STONE_BRICKS);
            h.setBlock(centre.south(x).above(4),x==0?RIG.get():Blocks.BIRCH_PLANKS);
            if(Math.abs(x)==2)for(int y=1;y<=3;y++)h.setBlock(centre.south(x).above(y),Blocks.OAK_LOG);
        }
        h.assertTrue(Gate.check(level,desk).errors()==1,"untested boiler accepted");
        h.setBlock(centre.above(4),RIG.get().defaultBlockState().setValue(SteamRig.TESTED,true));
        Gate.inspect(level,desk,player,true,()->true);
        h.assertTrue(team.gate==null,"no core");
        bag.add(new ItemStack(CORE.get(),2));
        h.setBlock(centre.above(),Blocks.GLASS);
        var fail=Gate.check(level,desk);
        h.assertTrue(fail.mismatch()==(1<<7),"wrong opening marker");
        h.setBlock(centre.above(4).south(2),Blocks.AIR);
        var view=new BenchMenu(1,bag,desk);
        h.assertTrue(view.errors()==((1<<24)|(1<<7)) && !view.canIgnite(),"gate preview lost upper bits");
        h.setBlock(centre.above(4).south(2),Blocks.BIRCH_PLANKS);
        h.assertTrue(fail.errors()==1 && fail.message().contains("空气"),"opening not checked");
        Gate.inspect(level,desk,player,true,()->true);
        h.assertTrue(bag.countItem(CORE.get())==2 && team.gate==null,"failed check consumed core");
        h.setBlock(centre.above(),Blocks.AIR);
        Gate.inspect(level,desk,player,false);
        h.assertTrue(team.gate==null,"preview ignited gate");
        // Vanilla GameTestServer bakes FLAT with an empty dimension registry. Exercise both preflight results.
        Gate.inspect(level,desk,player,true,()->false);
        h.assertTrue(team.gate==null && bag.countItem(CORE.get())==2,"missing dimension consumed core");
        Gate.inspect(level,desk,player,true,()->true);
        h.assertTrue(h.absolutePos(centre).equals(team.gate) && bag.countItem(CORE.get())==1,"sideways gate failed");
        h.assertTrue(Expedition.canDepart(level,team.gate.above(),player.getUUID())
            && !Expedition.canDepart(level,team.gate.above().east(),player.getUUID()),"depart outside gate");
        player.setPos(team.gate.getCenter());
        h.assertTrue(Gate.grant(level,player) && player.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SPEED),"missing wonder bonus");
        player.removeEffect(net.minecraft.world.effect.MobEffects.DIG_SPEED);
        h.setBlock(centre.above(4),Blocks.AIR);
        h.assertTrue(!Gate.grant(level,player),"broken gate bonus");
        h.assertTrue(!Expedition.canDepart(level,team.gate.above(),player.getUUID()),"damaged gate travel");
        h.assertTrue(Gate.check(level,desk).errors()==1 && team.gate!=null,"lost T1 on damage");
        h.setBlock(centre.above(4),RIG.get().defaultBlockState().setValue(SteamRig.TESTED,true));
        h.assertTrue(Gate.active(level,data.portals.door(player.getUUID(),false)),"repaired gate");
        Gate.inspect(level,desk,player,true,()->true);
        h.assertTrue(bag.countItem(CORE.get())==1,"repeat ignition charged player");
        var reg=level.registryAccess();
        var t=Research.load(data.save(new CompoundTag(),reg),reg).get(player.getUUID(),level.getGameTime());
        h.assertTrue(t.machined && team.gate.equals(t.gate),"T1 not saved");
        var id=player.getUUID();
        var links=data.portals;
        var restored=Research.load(data.save(new CompoundTag(),reg),reg).portals;
        var door=restored.door(id,false);
        h.assertTrue(door!=null && door.sideways() && door.base().equals(team.gate) && Gate.active(level,door),"personal gate reload");
        h.assertTrue(TrailAtlas.map(player).pins().getFirst().portal(),"missing portal marker");
        var guest=h.makeMockPlayer(GameType.SURVIVAL);
        var other=guest.getUUID();
        data.parties.offer(id,id,other,0);data.parties.accept(other,id,"A",other,"B",0);
        h.assertTrue(data.get(other,0)==team && links.door(other,false)==null && !links.paid(other),"team inherited portal");
        h.assertTrue(!Expedition.canDepart(level,door.base().above(),other),"team walked through another player’s gate");
        var top=door.base().above(4);
        for(var actor:java.util.List.of(guest,player)){
            actor.setPos(top.getCenter());actor.setShiftKeyDown(true);
            actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(WRENCH.get()));
            h.assertTrue(!Dismantle.attempt(level,top,actor),"first click removed boiler");
            h.assertTrue(Dismantle.attempt(level,top,actor)==(actor==player),"owner gate detach");
        }
        h.assertTrue(level.isEmptyBlock(door.base().above())&&level.getBlockState(door.at(2,4)).is(Blocks.BIRCH_PLANKS)
            && links.paid(id)&&links.door(id,false)==null,"recovery after removal");
        h.setBlock(centre.above(4),RIG.get().defaultBlockState().setValue(SteamRig.TESTED,true));
        Gate.inspect(level,desk,player,true,()->true);
        h.assertTrue(Gate.active(level,links.door(id,false)) && bag.countItem(CORE.get())==0,"relight without core");
        var old=data.save(new CompoundTag(),reg);
        old.remove("doors");
        h.assertTrue(Research.load(old,reg).portals.paid(id),"lost legacy entitlement");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void valleySpacing(GameTestHelper h){
        var reg=h.getLevel().registryAccess();
        var id=java.util.UUID.randomUUID();
        var mock=new CompoundTag();
        var list=new net.minecraft.nbt.ListTag();
        var old=new CompoundTag();
        old.putUUID("owner",id);
        var centre=new BlockPos(-8,71,8);
        old.putLong("valley",centre.asLong());
        list.add(old);mock.put("doors",list);
        var links=new PortalLinks(()->{});
        links.load(mock,reg);
        h.assertTrue(!links.spaced(new net.minecraft.world.level.ChunkPos(0,1))
            && !links.spaced(new net.minecraft.world.level.ChunkPos(-1,0))
            && links.spaced(new net.minecraft.world.level.ChunkPos(1,0)),"valley spacing");
        var saved=new CompoundTag();links.save(saved);
        var copy=new PortalLinks(()->{});copy.load(saved,reg);
        h.assertTrue(copy.paid(id)&&copy.door(id,false)==null&&centre.equals(copy.door(id,true).base()),"detached valley lost on reload");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void teams(GameTestHelper h){
        var level=h.getLevel();
        var a=h.makeMockPlayer(GameType.SURVIVAL);
        var b=h.makeMockPlayer(GameType.SURVIVAL);
        var host=a.getUUID();
        var guest=b.getUUID();
        var data=Research.of(level);
        var party=data.parties;
        long now=level.getServer().overworld().getGameTime();
        var pos=new BlockPos(1,1,1);
        h.setBlock(pos,DESK.get());
        h.setBlock(pos.east(),DESK.get());
        Workshop first=h.getBlockEntity(pos),second=h.getBlockEntity(pos.east());
        var point=h.absolutePos(pos);
        for(var player:java.util.List.of(a,b))player.setPos(point.getX()+.5,point.getY()+1,point.getZ()+.5);
        data.get(guest,now).known=3;
        var old=second.createMenu(1,b.getInventory(),b);
        h.assertTrue(party.offer(host,host,guest,now-1200),"missing invitation");
        h.assertTrue(!party.accept(guest,host,"A",guest,"B",now),"expired invitation");
        h.assertTrue(party.offer(guest,host,guest,now),"missing application");
        h.assertTrue(!party.accept(guest,host,"A",guest,"B",now),"self approval");
        h.assertTrue(party.accept(host,host,"A",guest,"B",now),"approval failed");
        h.assertTrue(!old.stillValid(b) && !party.offer(host,guest,host,now),"stale desk or cycle");
        var leader=first.createMenu(2,a.getInventory(),a);
        var member=second.createMenu(2,b.getInventory(),b);
        for(var desk:java.util.List.of(leader,member)){
            desk.bag.setItem(0,new ItemStack(Items.OAK_LOG,2));
            desk.bag.setItem(1,new ItemStack(Items.COBBLESTONE,4));
        }
        h.assertTrue(member.clickMenuButton(b,0) && !leader.clickMenuButton(a,0),"queue not shared");
        h.assertTrue(member.bag.isEmpty() && leader.bag.getItem(0).getCount()==2,"wrong payment");
        var reg=level.registryAccess();
        var saved=data.save(new CompoundTag(),reg);
        var copy=Research.load(saved,reg);
        h.assertTrue(copy.get(host,now)==copy.get(guest,now) && copy.get(guest,now+600).known==1,"shared timer lost");
        h.assertTrue(!copy.parties.remove(UUID.randomUUID(),guest) && copy.parties.remove(guest,guest),"leave rules");
        h.assertTrue(copy.get(guest,now+600).known==3 && copy.get(host,now+600).known==1,"solo archive overwritten");
        h.assertTrue(party.remove(host,guest)&&!member.stillValid(b),"removed player retained desk");
        saved.putInt("schemaVersion",1);
        saved.remove("members");
        h.assertTrue(Research.load(saved,reg).get(guest,now).known==3,"legacy solo load");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void terminal(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TERMINAL.get()));
        bag.add(new ItemStack(DRAWING.get(),2));
        var data=Research.of(h.getLevel());
        var team=data.get(p.getUUID(),0);
        var menu=new TerminalMenu(1,bag,InteractionHand.MAIN_HAND,TerminalMenu.roster(p,0));
        h.assertTrue(!menu.clickMenuButton(p,BenchMenu.TAKE),"remote withdrawal");
        menu.tray.setItem(0,bag.removeItem(bag.findSlotMatchingItem(new ItemStack(DRAWING.get())),1));
        h.assertTrue(menu.clickMenuButton(p,TerminalMenu.NOTES),"recording failed");
        data.recordDrawing(p.getUUID(),0,bag);
        h.assertTrue(team.learned(Plans.MACHINING) && bag.countItem(DRAWING.get())==1,"duplicate notes consumed");
        h.assertTrue(!Plans.usable(team.known,Plans.MACHINING) && !Plans.ready(team.known,Plans.GATE),"power bypass");
        team.known|=31;
        h.assertTrue(Plans.usable(team.known,Plans.MACHINING),"failed to unlock after obtaining power");
        var other=UUID.randomUUID();
        data.get(other,0).known=31;
        h.assertTrue(data.start(other,0,Plans.MACHINING,()->true),"missing research");
        data.recordDrawing(other,1,bag);
        h.assertTrue(bag.countItem(DRAWING.get())==1,"consumed while researching");
        var axe=new ItemStack(Items.STONE_AXE);
        axe.setDamageValue(55);
        menu.tray.setItem(0,axe);
        bag.add(new ItemStack(Items.COBBLESTONE,5));
        bag.add(new ItemStack(Items.STICK,2));
        menu.clickMenuButton(p,TerminalMenu.REPAIR);
        h.assertTrue(axe.getDamageValue()==0 && bag.countItem(Items.COBBLESTONE)==3,"repair");
        bag.add(menu.tray.removeItem(0,1));
        menu.clickMenuButton(p,TerminalMenu.AXE);
        h.assertTrue(bag.countItem(Items.STONE_AXE)==2 && axe.getDamageValue()==0 && bag.countItem(Items.COBBLESTONE)==0,"stone axe");
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        h.assertTrue(!menu.stillValid(p),"stale terminal");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void rotor(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        var host=p.getUUID();
        var guest=UUID.randomUUID();
        var data=new Research();
        data.parties.offer(host,host,guest,0);
        data.parties.accept(guest,host,"A",guest,"B",0);
        var reg=h.getLevel().registryAccess();
        var rotor=new ItemStack(RELIC.get());
        rotor.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("R-01"));
        bag.add(rotor);
        data.deposit(guest,0,bag);
        data.withdraw(guest,0,bag);
        h.assertTrue(data.get(host,0).relicCount()==1 && bag.countItem(RELIC.get())==0,"unauthorized retrieval");
        var copy=Research.load(data.save(new CompoundTag(),reg),reg);
        for(int i=0;i<36;i++)bag.setItem(i,new ItemStack(Items.DIRT,64));
        copy.withdraw(host,1,bag);
        h.assertTrue(copy.get(guest,1).relicCount()==1,"full bag lost rotor");
        bag.clearContent();
        copy.withdraw(host,2,bag);
        copy.withdraw(host,2,bag);
        h.assertTrue(bag.countItem(RELIC.get())==1 && copy.get(host,2).relicCount()==0,"duplicate rotor");
        var pos=new BlockPos(2,2,2);
        h.setBlock(pos,MILL.get());
        Workshop mill=h.getBlockEntity(pos);
        mill.toggleRotor(bag,true);
        var saved=mill.saveWithoutMetadata(reg);
        mill.loadWithComponents(saved,reg);
        mill.items.setStackInSlot(0,new ItemStack(SHAFT.get()));
        mill.items.setStackInSlot(1,new ItemStack(FITTING.get()));
        mill.impulse=40;
        for(int i=0;i<39;i++)mill.tick(h.getLevel(),mill.getBlockState());
        h.assertTrue(mill.progress==78 && mill.items.getStackInSlot(2).isEmpty(),"early completion");
        mill.tick(h.getLevel(),mill.getBlockState());
        h.assertTrue(mill.items.getStackInSlot(2).is(GEAR.get()),"rotor speed");
        mill.toggleRotor(bag,false);
        mill.toggleRotor(bag,false);
        h.assertTrue(bag.countItem(RELIC.get())==1 && bag.getItem(0).getHoverName().getString().equals("R-01"),"lost original");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void treasure(GameTestHelper h){
        var level=h.getLevel();
        var params=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,net.minecraft.world.phys.Vec3.ZERO)
            .create(LootContextParamSets.CHEST);
        for(var key:java.util.List.of(BuiltInLootTables.VILLAGE_PLAINS_HOUSE,BuiltInLootTables.ABANDONED_MINESHAFT,
                BuiltInLootTables.SIMPLE_DUNGEON,BuiltInLootTables.DESERT_PYRAMID)){
            var table=level.getServer().reloadableRegistries().getLootTable(key);
            boolean notes=false,rotor=false;
            for(long seed=1;seed<=160;seed++){
                for(var item:table.getRandomItems(params,seed)){
                    notes|=item.is(DRAWING.get());
                    rotor|=item.is(RELIC.get());
                }
            }
            h.assertTrue(notes==(key==BuiltInLootTables.VILLAGE_PLAINS_HOUSE),"notes pool "+key);
            h.assertTrue(rotor==(key==BuiltInLootTables.ABANDONED_MINESHAFT||key==BuiltInLootTables.SIMPLE_DUNGEON),"rotor pool "+key);
        }
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void harvest(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=new BlockPos(3,2,3);
        h.setBlock(pos.below(),Blocks.FARMLAND);
        var glove=new ItemStack(GLOVE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND,glove);
        var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(pos)),Direction.UP,h.absolutePos(pos),false);
        var ctx=new net.minecraft.world.item.context.UseOnContext(p,InteractionHand.MAIN_HAND,hit);
        h.setBlock(pos,Blocks.WHEAT);
        GLOVE.get().useOn(ctx);
        h.assertTrue(glove.getDamageValue()==0 && p.getInventory().countItem(Items.WHEAT)==0,"immature crop");
        var wheat=(net.minecraft.world.level.block.CropBlock)Blocks.WHEAT;
        h.setBlock(pos,wheat.getStateForAge(wheat.getMaxAge()));
        h.assertTrue(GLOVE.get().useOn(ctx).consumesAction(),"wheat harvest");
        h.assertTrue(h.getBlockState(pos).equals(wheat.getStateForAge(0)) && p.getInventory().countItem(Items.WHEAT)==1,"replant");
        GLOVE.get().useOn(ctx);
        h.assertTrue(glove.getDamageValue()==1 && p.getInventory().countItem(Items.WHEAT)==1,"double harvest");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void flour(GameTestHelper h){
        var pos=new BlockPos(3,2,3);
        h.setBlock(pos,MILL.get());
        Workshop mill=h.getBlockEntity(pos);
        var io=mill.port(Direction.UP);
        h.assertTrue(io.insertItem(0,new ItemStack(Items.WHEAT,2),false).isEmpty(),"wheat intake");
        io.insertItem(1,new ItemStack(FITTING.get()),false);
        mill.impulse=81;
        mill.items.setStackInSlot(2,new ItemStack(GEAR.get()));
        mill.tick(h.getLevel(),mill.getBlockState());
        h.assertTrue(mill.progress==0 && io.getStackInSlot(0).getCount()==2,"mixed output");
        io.extractItem(2,1,false);
        for(int i=0;i<80;i++)mill.tick(h.getLevel(),mill.getBlockState());
        h.assertTrue(io.extractItem(2,1,false).is(FLOUR.get()) && io.getStackInSlot(0).getCount()==1,"wheat yield");
        h.assertTrue(io.getStackInSlot(1).is(FITTING.get()),"wasted fitting");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void pottery(GameTestHelper h){
        var pos=new BlockPos(2,2,2);
        h.setBlock(pos,DESK.get());
        Workshop desk=h.getBlockEntity(pos);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var a=h.absolutePos(pos);
        p.setPos(a.getX()+0.5,a.getY()+1,a.getZ()+0.5);
        var menu=desk.createMenu(1,p.getInventory(),p);
        var level=h.getLevel();
        long now=level.getServer().overworld().getGameTime();
        var data=Research.of(level);
        var team=data.get(p.getUUID(),now);
        team.known=1|(1<<Plans.PROVISIONS);
        menu.bag.setItem(0,new ItemStack(POT.get()));
        menu.bag.setItem(1,new ItemStack(FLOUR.get()));
        menu.bag.setItem(2,new ItemStack(Items.COOKED_BEEF));
        int stew=Plans.COUNT+15;
        h.assertTrue(!produce(h,menu,p,stew) && menu.bag.countItem(POT.get())==1,"pottery bypass");
        var bag=p.getInventory();
        bag.add(new ItemStack(Items.CLAY_BALL,7));
        bag.add(new ItemStack(Items.COAL));
        h.assertTrue(data.start(p.getUUID(),now,Plans.POTTERY,()->Plans.pay(bag,Plans.STUDY[Plans.POTTERY])),"research");
        h.assertTrue(data.get(p.getUUID(),now+1200).learned(Plans.POTTERY),"timer");
        h.assertTrue(produce(h,menu,p,stew) && bag.countItem(POT.get())==0 && bag.countItem(STEW.get())==1,"stew assembly");
        h.assertTrue(produce(h,menu,p,Plans.COUNT+12) && bag.countItem(CLAY_POT.get())==1,"pot shaping");
        var input=new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(CLAY_POT.get()));
        var fired=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,input,level);
        h.assertTrue(fired.isPresent() && fired.get().value().assemble(input,level.registryAccess()).is(POT.get()),"firing recipe");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void meals(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.getFoodData().setFoodLevel(1);
        var ration=new ItemStack(RATION.get(),2);
        RATION.get().finishUsingItem(ration,h.getLevel(),p);
        h.assertTrue(ration.getCount()==1 && p.hasEffect(TrailMeal.TRAIL) && p.getFoodData().getFoodLevel()==7,"ration");
        p.getFoodData().setExhaustion(1f);
        TrailMeal.refund(p,100);
        h.assertTrue(Math.abs(p.getFoodData().getExhaustionLevel()-0.95f)<0.001f,"sprint discount");
        var pot=STEW.get().finishUsingItem(new ItemStack(STEW.get()),h.getLevel(),p);
        h.assertTrue(pot.is(POT.get()) && !p.hasEffect(TrailMeal.TRAIL) && p.hasEffect(TrailMeal.MINER),"stew swap");
        var speed=new net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed(p,Blocks.STONE.defaultBlockState(),4f,null);
        var logs=new net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed(p,Blocks.OAK_LOG.defaultBlockState(),4f,null);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(speed);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(logs);
        h.assertTrue(speed.getNewSpeed()==5f && logs.getNewSpeed()==4f,"mining bonus");
        RATION.get().finishUsingItem(ration,h.getLevel(),p);
        h.assertTrue(!p.hasEffect(TrailMeal.MINER) && p.hasEffect(TrailMeal.TRAIL),"second meal swap");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void travel(GameTestHelper h){
        var a=h.makeMockPlayer(GameType.SURVIVAL);
        var b=h.makeMockPlayer(GameType.SURVIVAL);
        var kit=new ItemStack(PACK.get());
        TravelPack.install(a,kit);
        var pack=TravelPack.storage(a);
        h.assertTrue(kit.isEmpty() && pack.getContainerSize()==27,"first kit");
        var item=new ItemStack(Items.IRON_PICKAXE);
        item.setDamageValue(42);
        item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Ridge"));
        pack.setItem(26,item);
        for(int i=0;i<26;i++)pack.setItem(i,new ItemStack(Items.WHEAT,64));
        kit=new ItemStack(PACK.get());
        TravelPack.install(a,kit);
        h.assertTrue(!kit.isEmpty() && a.getData(TravelPack.SIZE)==27,"early upgrade");
        var data=Research.of(h.getLevel());
        data.parties.offer(b.getUUID(),b.getUUID(),a.getUUID(),0);
        data.parties.accept(a.getUUID(),b.getUUID(),"B",a.getUUID(),"A",0);
        data.get(b.getUUID(),1).gate=BlockPos.ZERO;
        TravelPack.install(a,kit);
        h.assertTrue(kit.isEmpty() && !pack.stillValid(a) && TravelPack.storage(b).isEmpty(),"inventory shared");
        data.parties.remove(a.getUUID(),a.getUUID());
        var after=h.makeMockPlayer(GameType.SURVIVAL);
        after.load(a.saveWithoutId(new CompoundTag()));
        var restored=TravelPack.storage(after);
        h.assertTrue(restored.getContainerSize()==54 && restored.countItem(Items.WHEAT)==26*64
            && ItemStack.matches(restored.getItem(26),item),"metadata or inventory lost");
        var spare=new ItemStack(PACK.get());
        TravelPack.install(after,spare);
        h.assertTrue(!spare.isEmpty(),"extra upgrade charged");
        restored.removeItem(0,1);
        h.assertTrue(TravelPack.storage(after).countItem(Items.WHEAT)==26*64-1,"withdrawal lost");
        var drops=new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        var event=new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(after,after.damageSources().generic(),drops,false);
        TravelPack.onDrops(event);
        TravelPack.onDrops(event);
        boolean keep=h.getLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
        h.assertTrue(drops.size()==(keep?0:27) && TravelPack.storage(after).isEmpty()!=keep && after.getData(TravelPack.SIZE)==54,"death policy");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void survey(GameTestHelper h){
        var pos=new BlockPos(2,2,2);
        h.setBlock(pos,DESK.get());
        Workshop desk=h.getBlockEntity(pos);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var a=h.absolutePos(pos);
        p.setPos(a.getX()+0.5,a.getY()+1,a.getZ()+0.5);
        var menu=desk.createMenu(1,p.getInventory(),p);
        var data=Research.of(h.getLevel());
        var team=data.get(p.getUUID(),0);
        var bag=p.getInventory();
        bag.add(new ItemStack(SHAFT.get(),3));
        bag.add(new ItemStack(Items.BLUE_WOOL,2));
        bag.add(new ItemStack(Items.PAPER,2));
        bag.add(new ItemStack(Items.TORCH,4));
        int flag=Plans.COUNT+16;
        h.assertTrue(!produce(h,menu,p,flag)&&!team.ready(Plans.SURVEY),"early surveying");
        team.known=3;
        long now=h.getLevel().getGameTime();
        h.assertTrue(data.start(p.getUUID(),now,Plans.SURVEY,()->Plans.pay(bag,Plans.STUDY[Plans.SURVEY])),"study cost");
        h.assertTrue(!data.get(p.getUUID(),now+1199).learned(Plans.SURVEY),"early finish");
        data.get(p.getUUID(),now+1200);
        h.assertTrue(produce(h,menu,p,flag)&&produce(h,menu,p,flag+1),"marker plans");
        h.assertTrue(bag.countItem(FLAG.get().asItem())==1 && bag.countItem(SIGNAL.get().asItem())==4
            && bag.countItem(SHAFT.get())==0 && bag.countItem(Items.TORCH)==0,"yield or payment");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void trailPrivacy(GameTestHelper h){
        var level=h.getLevel();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var host=p.getUUID();
        var guest=UUID.randomUUID();
        var group=Research.of(level).parties;
        group.offer(host,host,guest,0);
        group.accept(guest,host,"A",guest,"B",0);
        var atlas=TrailAtlas.of(level);
        var pos=h.absolutePos(new BlockPos(2,2,2));
        long t=level.getGameTime();
        atlas.add(pos,guest,"北坡营地",0);
        atlas.toggle(pos,host,group,t);
        h.assertTrue(atlas.visible(host,pos,group,t).pins().isEmpty(),"non-owner sharing");
        atlas.toggle(pos,guest,group,t);
        var chart=atlas.visible(host,pos,group,t);
        var pin=chart.pins().getFirst();
        h.assertTrue(!pin.mine() && pin.shared() && pin.label().equals("北坡营地"),"no shared flag");
        h.assertTrue(atlas.visible(UUID.randomUUID(),pos,group,t).pins().isEmpty(),"outsider");
        var nether=level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether!=null && TrailAtlas.of(nether).visible(guest,pos,group,t).pins().isEmpty(),"dimension leak");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TERMINAL.get()));
        var menu=new TerminalMenu(1,p.getInventory(),InteractionHand.MAIN_HAND,TerminalMenu.roster(p,0),chart);
        group.remove(guest,guest);
        menu.broadcastChanges();
        h.assertTrue(menu.data.get(4)==1 && atlas.visible(host,pos,group,t).pins().isEmpty(),"stale pin after leaving");
        h.assertTrue(!atlas.visible(guest,pos,group,t).pins().getFirst().shared(),"former group");
        atlas.remove(pos);
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void trailLifecycle(GameTestHelper h){
        var level=h.getLevel();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var owner=p.getUUID();
        var group=Research.of(level).parties;
        var atlas=TrailAtlas.of(level);
        var target=new BlockPos(2,2,2);
        var pos=h.absolutePos(target);
        h.setBlock(target.below(),Blocks.STONE);
        h.setBlock(target,FLAG.get());
        var flag=new ItemStack(FLAG.get());
        flag.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("营地"));
        FLAG.get().setPlacedBy(level,pos,level.getBlockState(pos),p,flag);
        long t=level.getGameTime();
        h.assertTrue(atlas.visible(owner,pos,group,t).pins().getFirst().label().equals("营地"),"name not recorded");
        level.removeBlock(pos.below(),false);
        h.assertTrue(level.isEmptyBlock(pos)&&atlas.visible(owner,pos,group,t).pins().isEmpty(),"unsupported flag");
        h.setBlock(target.below(),Blocks.STONE);
        h.setBlock(target,SIGNAL.get());
        SIGNAL.get().setPlacedBy(level,pos,level.getBlockState(pos),p,new ItemStack(SIGNAL.get()));
        h.assertTrue(atlas.remaining(pos,t)==TrailAtlas.LIFETIME && level.getBlockState(pos).getLightEmission(level,pos)==14,"torch registration");
        atlas.add(pos,owner,"",t+2);
        h.runAfterDelay(24,()->{
            h.assertTrue(level.isEmptyBlock(pos)&&atlas.visible(owner,pos,group,level.getGameTime()).pins().isEmpty(),"burnout");
            h.succeed();
        });
    }

    @GameTest(template="test_room")
    public static void trailStorage(GameTestHelper h){
        var a=new TrailAtlas();
        var group=new Parties(()->{});
        var owner=UUID.randomUUID();
        var origin=new BlockPos(-22000000,100,15000000);
        for(int i=0;i<TrailAtlas.LIMIT;i++)a.add(origin.east(i),owner,"",i==0?400:0);
        var reg=h.getLevel().registryAccess();
        var restored=TrailAtlas.load(a.save(new CompoundTag(),reg),reg);
        var chart=restored.visible(owner,origin,group,399);
        h.assertTrue(chart.pins().getFirst().pos().equals(origin) && !restored.room(owner,399),"position or limit");
        var buf=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),reg);
        try{
            chart.write(buf);
            h.assertTrue(chart.equals(TrailAtlas.Chart.read(buf)) && !buf.isReadable(),"wire format");
        }finally{buf.release();}
        h.assertTrue(restored.room(owner,400) && restored.visible(owner,origin,group,400).pins().size()==TrailAtlas.LIMIT-1,"unloaded torch expiry");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void metallurgy(GameTestHelper h){
        var level=h.getLevel();
        var pos=new BlockPos(3,2,3);
        h.setBlock(pos,MILL.get());
        Workshop mill=h.getBlockEntity(pos);
        h.assertTrue(!mill.io.insertItem(0,new ItemStack(Items.COPPER_INGOT),true).isEmpty(),"ingot loop");
        h.assertTrue(mill.io.insertItem(0,new ItemStack(Items.RAW_COPPER,2),false).isEmpty(),"raw copper rejected");
        for(int i=0;i<160;i++){
            mill.impulse=1;
            mill.tick(level,mill.getBlockState());
        }
        var sand=mill.io.extractItem(2,64,false);
        h.assertTrue(sand.is(GRIT.get()) && sand.getCount()==4 && mill.items.getStackInSlot(0).isEmpty(),"ore yield");
        var deskPos=pos.east();
        h.setBlock(deskPos,DESK.get());
        Workshop desk=h.getBlockEntity(deskPos);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var a=h.absolutePos(pos);
        p.setPos(a.getX()+.5,a.getY()+1,a.getZ()+.5);
        var bag=p.getInventory();
        var menu=desk.createMenu(1,bag,p);
        var team=Research.of(level).get(p.getUUID(),0);
        team.known=7;
        bag.setItem(0,sand);
        bag.setItem(1,new ItemStack(Items.CHARCOAL));
        h.assertTrue(!produce(h,menu,p,Plans.COUNT+21) && sand.getCount()==4,"unresearched smelting");
        team.known|=1<<Plans.ORES;
        h.assertTrue(produce(h,menu,p,Plans.COUNT+21) && bag.countItem(GRIT.get())==0 && bag.countItem(Items.COPPER_INGOT)==3,"concentrate");
        h.assertTrue(!team.ready(Plans.CASTING) && !team.ready(Plans.METALS),"missing pottery");
        team.known|=1<<Plans.POTTERY;
        bag.add(new ItemStack(Items.CLAY_BALL,4));
        bag.add(new ItemStack(Items.SAND));
        h.assertTrue(team.ready(Plans.CASTING) && produce(h,menu,p,Plans.COUNT+18),"mould unlocked");
        var input=new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(RAW_MOLD.get()));
        var fired=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,input,level);
        h.assertTrue(fired.isPresent() && bag.countItem(RAW_MOLD.get())==2,"mould firing");
        bag.add(fired.get().value().assemble(input,level.registryAccess()));
        team.known|=1<<Plans.CASTING;
        h.assertTrue(team.ready(Plans.METALS)&&produce(h,menu,p,Plans.COUNT+20)
            && bag.countItem(PIPE.get())==2 && bag.countItem(MOLD.get())==0 && bag.countItem(Items.COPPER_INGOT)==1,"casting");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void steamTrial(GameTestHelper h){
        var level=h.getLevel();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        var a=new BlockPos(3,2,3);
        var pos=h.absolutePos(a);
        var water=a.east();
        h.setBlock(a,RIG.get());
        var heat=Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT,true);
        var data=Research.of(level);
        var team=data.get(p.getUUID(),0);
        team.known=(1<<Plans.COUNT)-1;
        team.machined=true;
        h.assertTrue(!team.ready(Plans.GATE),"untested gate");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(PIPE.get(),2));
        SteamRig.use(level,pos,p);
        h.setBlock(a.below(),heat);
        SteamRig.use(level,pos,p);
        h.assertTrue(bag.countItem(PIPE.get())==2,"charged without heat or water");
        h.setBlock(water,Blocks.WATER);
        SteamRig.use(level,pos,p);
        SteamRig.use(level,pos,p);
        h.assertTrue(bag.countItem(PIPE.get())==1,"double charge");
        h.setBlock(water,Blocks.AIR);
        RIG.get().tick(level.getBlockState(pos),level,pos,level.random);
        h.setBlock(water,Blocks.WATER);
        h.setBlock(a.below(),Blocks.FURNACE.defaultBlockState());
        RIG.get().tick(level.getBlockState(pos),level,pos,level.random);
        h.assertTrue(level.getBlockState(pos).getValue(SteamRig.STEP)==1,"ran dry or cold");
        h.setBlock(a.below(),heat);
        for(int i=0;i<10;i++)RIG.get().tick(level.getBlockState(pos),level,pos,level.random);
        h.assertTrue(!team.tested && level.getBlockState(pos).getValue(SteamRig.STEP)==SteamRig.DONE,"trial end");
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        SteamRig.use(level,pos,p);
        SteamRig.use(level,pos,p);
        h.assertTrue(team.ready(Plans.GATE) && bag.countItem(RATED.get())==1,"trial proof or repeat collection");
        var reg=level.registryAccess();
        var restored=Research.load(data.save(new CompoundTag(),reg),reg).get(p.getUUID(),0);
        h.assertTrue(restored.tested && restored.ready(Plans.GATE),"forgot proof");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void industrialPath(GameTestHelper h){
        h.assertTrue(Plans.COUNT==Plans.STUDY_ORDER.length && java.util.Arrays.stream(Plans.STUDY_ORDER).distinct().count()==Plans.COUNT
            && Plans.COUNT==Plans.SECONDS.length && Plans.COUNT==Plans.STUDY.length && Plans.COUNT==Plans.UNLOCK.length
            && Plans.COUNT==Plans.REQUIRES.length && Plans.COUNT+Plans.MAKE.length<=BenchMenu.INSPECT,"menu index layout");
        int earlier=0;
        for(int id:Plans.STUDY_ORDER){
            h.assertTrue(Plans.ready(earlier,id),"unreachable "+id);
            earlier|=1<<id;
        }
        var data=new Research();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var owner=p.getUUID();
        var team=data.get(owner,0);
        var bag=p.getInventory();
        long t=0;
        for(int id:new int[]{0,1,2,3,4,Plans.MACHINING,Plans.POTTERY,Plans.ORES,Plans.CASTING,
                Plans.METALS,Plans.STRUCTURE,Plans.STEAM,Plans.GATE,Plans.MODULE}){
            if(id==Plans.STRUCTURE){
                h.assertTrue(!team.ready(id),"skipped own production");
                team.machined=true;
            }
            if(id==Plans.GATE){
                h.assertTrue(!team.ready(id),"skipped rig");
                team.tested=true;
            }
            var costs=Plans.STUDY[id];
            for(var cost:costs)bag.add(new ItemStack(cost.item(),cost.count()));
            h.assertTrue(data.start(owner,t,id,()->Plans.pay(bag,costs)) && bag.isEmpty(),"blocked "+Plans.TECH[id]);
            t+=Plans.SECONDS[id]*20;
            h.assertTrue(data.get(owner,t).learned(id),"timing "+id);
        }
        var actual=Research.of(h.getLevel()).get(owner,0);
        actual.known=team.known;
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TERMINAL.get()));
        var term=new TerminalMenu(1,bag,InteractionHand.MAIN_HAND,TerminalMenu.roster(p,0));
        term.data.set(0,(short)term.data.get(0));
        h.assertTrue(term.known()==team.known && !team.learned(Plans.LEATHER),"truncated tech or forced side branch");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void rigBreak(GameTestHelper h){
        var pos=new BlockPos(3,2,3);
        var level=h.getLevel();
        var abs=h.absolutePos(pos);
        var box=new net.minecraft.world.phys.AABB(abs).inflate(1);
        for(int step:new int[]{3,SteamRig.DONE}){
            h.setBlock(pos,RIG.get().defaultBlockState().setValue(SteamRig.STEP,step));
            level.removeBlock(abs,false);
        }
        var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,box);
        h.assertTrue(drops.size()==2 && drops.stream().filter(e->e.getItem().is(PIPE.get())).count()==1
            && drops.stream().filter(e->e.getItem().is(RATED.get())).count()==1,"wrong return on disassembly");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void landings(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var level=h.getLevel();
        var feet=h.absolutePos(new BlockPos(3,2,3));
        for(var hazard:new net.minecraft.world.level.block.Block[]{Blocks.LAVA,Blocks.MAGMA_BLOCK,Blocks.CAMPFIRE,
                Blocks.CACTUS,Blocks.POWDER_SNOW,Blocks.OAK_LEAVES,Blocks.WATER,Blocks.AIR}){
            level.setBlock(feet.below(),hazard.defaultBlockState(),2);
            h.assertTrue(!Expedition.safe(level,feet),"unsafe floor "+hazard);
        }
        level.setBlockAndUpdate(feet.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(feet.above(),Blocks.STONE.defaultBlockState());
        h.assertTrue(!Expedition.safe(level,feet),"head collision");
        level.removeBlock(feet.above(),false);
        h.assertTrue(Expedition.safe(level,feet),"safe return rejected");
        p.getPersistentData().putLong("craftingepochs_return",feet.asLong());
        var restored=h.makeMockPlayer(GameType.SURVIVAL);
        restored.load(p.saveWithoutId(new CompoundTag()));
        h.assertTrue(feet.equals(Expedition.landing(level,Expedition.homeAnchor(level,restored),true)),"return anchor lost after reload");
        level.setBlockAndUpdate(feet,Blocks.GLASS.defaultBlockState());
        var alternate=Expedition.landing(level,Expedition.homeAnchor(level,restored),true);
        h.assertTrue(alternate!=null && !alternate.equals(feet) && Expedition.safe(level,alternate)
            && level.getBlockState(feet).is(Blocks.GLASS),"blocked home overwrite");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void cargoRules(GameTestHelper h){
        for(Item i:new Item[]{Items.CARROT,Items.BEEF,Items.OAK_LOG,Items.RAW_COPPER,Items.ANCIENT_DEBRIS,
                Items.CHORUS_FRUIT,FLOUR.get(),GRIT.get()})
            h.assertTrue(Cargo.allowed(new ItemStack(i)),"missing raw material "+i);
        for(Item i:new Item[]{Items.COOKED_BEEF,Items.IRON_PICKAXE,Items.SHULKER_BOX,Items.LAVA_BUCKET,
                RELIC.get(),DRAWING.get(),MILL.asItem(),CORE.get(),PACK.get(),RATION.get(),TERMINAL.get()})
            h.assertTrue(!Cargo.allowed(new ItemStack(i)),"non-material "+i);
        var renamed=new ItemStack(Items.WHEAT);
        renamed.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("A"));
        h.assertTrue(!Cargo.allowed(renamed),"modified cargo");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void cargoCapacity(GameTestHelper h){
        var data=new Cargo();
        var id=UUID.randomUUID();
        var pos=BlockPos.ZERO;
        h.assertTrue(data.bind(id,pos) && !data.bind(id,pos.above()) && !data.bind(UUID.randomUUID(),pos),"anchor uniqueness");
        var v=data.active(id);
        for(int i=0;i<27;i++)v.setItem(i,new ItemStack(Items.WHEAT,i<2?62:64));
        var held=new ItemStack(Items.WHEAT,5);
        h.assertTrue(!v.canFit(held) && !v.insert(held) && held.getCount()==5 && v.countItem(Items.WHEAT)==1724,"partial dispatch");
        held.shrink(1);
        h.assertTrue(v.canFit(held) && v.insert(held) && held.isEmpty() && v.countItem(Items.WHEAT)==1728,"exact fit");
        var reg=h.getLevel().registryAccess();
        var loaded=Cargo.load(data.save(new CompoundTag(),reg),reg);
        h.assertTrue(loaded.active(id).getItem(26).getCount()==64,"last slot lost");
        loaded.detach(pos);
        var moved=Cargo.load(loaded.save(new CompoundTag(),reg),reg);
        h.assertTrue(moved.active(id)==null && moved.bind(id,pos.east()) && moved.active(id).countItem(Items.WHEAT)==1728,"rebind lost inventory");
        var other=UUID.randomUUID();
        h.assertTrue(moved.bind(other,pos) && moved.active(other).isEmpty(),"anchor leaked inventory");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void cargoTeam(GameTestHelper h){
        var l=h.getLevel();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var q=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=h.absolutePos(new BlockPos(2,1,2));
        p.setPos(pos.getCenter());
        q.setPos(pos.getCenter());
        l.setBlockAndUpdate(pos,DEPOT.get().defaultBlockState());
        DEPOT.get().setPlacedBy(l,pos,l.getBlockState(pos),p,new ItemStack(DEPOT.get()));
        var id=p.getUUID();
        var guest=q.getUUID();
        var v=Cargo.of(l).active(id);
        var party=Research.of(l).parties;
        h.assertTrue(v!=null && v.stillValid(p) && !v.stillValid(q),"warehouse access");
        h.assertTrue(party.offer(id,id,guest,3) && party.accept(guest,id,"A",guest,"B",4) && v.stillValid(q),"team access");
        v.setItem(0,new ItemStack(Items.APPLE));
        var first=new PlantMenu(1,p.getInventory(),pos,PlantMenu.Kind.DEPOT,v);
        var second=new PlantMenu(2,q.getInventory(),pos,PlantMenu.Kind.DEPOT,v);
        first.quickMoveStack(p,0);
        second.quickMoveStack(q,0);
        h.assertTrue(p.getInventory().countItem(Items.APPLE)==1 && q.getInventory().countItem(Items.APPLE)==0,"double withdrawal");
        h.assertTrue(party.remove(id,guest) && !second.stillValid(q),"former member kept access");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WHEAT,2));
        Cargo.send(l,p,pos);
        h.assertTrue(p.getMainHandItem().getCount()==2 && v.isEmpty(),"overworld upload");
        h.assertTrue(!GuideBook.Goal.DELIVERY.done(GuideBook.flags(Research.of(l).get(id,l.getGameTime()))),"failed upload awarded");
        l.removeBlock(pos,false);
        h.assertTrue(Cargo.of(l).active(id)==null && !first.stillValid(p),"opened detached warehouse");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void scheduling(GameTestHelper h){
        var r=new Research();
        UUID leader=UUID.randomUUID(), guest=UUID.randomUUID();
        var t=r.get(leader,0);
        var speed=new ItemStack(SPEED_KIT.get(),2);
        var queue=new ItemStack(QUEUE_KIT.get(),2);
        r.install(leader,0,speed);
        h.assertTrue(speed.getCount()==2 && !t.speed,"installed before research");
        t.known=15 | (1<<Plans.RESEARCH);
        r.parties.offer(leader,leader,guest,0);
        r.parties.accept(guest,leader,"a",guest,"b",1);
        r.install(guest,1,queue);
        h.assertTrue(!t.queue && queue.getCount()==2,"guest installed kit");
        var charges=new java.util.concurrent.atomic.AtomicInteger();
        java.util.function.BooleanSupplier pay=()->charges.incrementAndGet()>0;
        h.assertTrue(r.start(guest,2,4,pay) && !r.start(leader,3,5,pay),"initial capacity");
        r.install(leader,4,queue);
        r.install(leader,5,queue);
        h.assertTrue(!r.start(leader,6,4,pay) && !r.start(leader,6,Plans.MACHINING,pay),"duplicate / readiness");
        h.assertTrue(r.start(leader,7,5,pay) && !r.start(guest,8,Plans.POTTERY,pay) && charges.get()==2,"queue charge");
        r.install(leader,101,speed);
        r.install(leader,102,speed);
        h.assertTrue(speed.getCount()==1 && queue.getCount()==1 && t.due==1852 && t.waiting==5,"retroactive speed");
        var reg=h.getLevel().registryAccess();
        var saved=r.save(new CompoundTag(),reg);
        var restored=Research.load(saved,reg);
        h.assertTrue(!restored.get(guest,1851).learned(4) && restored.get(leader,1852).job==5,"handover");
        h.assertTrue(!restored.get(guest,3651).learned(5) && restored.get(guest,3652).learned(5),"queued duration");
        var idle=Research.load(saved,reg).get(leader,5000);
        h.assertTrue(idle.learned(4) && idle.learned(5) && idle.job==-1 && idle.waiting==-1 && idle.upgrades()==3,"unloaded timer");
        r.parties.remove(leader,guest);
        h.assertTrue(r.get(guest,103).upgrades()==0 && r.get(guest,103).job==-1,"team leaked");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void queueNotes(GameTestHelper h){
        var r=new Research();
        var id=UUID.randomUUID();
        var team=r.get(id,0);
        team.known=31 | (1<<Plans.RESEARCH);
        r.install(id,0,new ItemStack(QUEUE_KIT.get()));
        h.assertTrue(r.start(id,0,5,()->true) && r.start(id,1,Plans.MACHINING,()->true),"queue setup");
        var source=new net.minecraft.world.SimpleContainer(new ItemStack(DRAWING.get()));
        r.recordDrawing(id,2,source);
        h.assertTrue(!source.isEmpty() && !team.learned(Plans.MACHINING),"queued drawing consumed");
        var reg=h.getLevel().registryAccess();
        var old=r.save(new CompoundTag(),reg);
        old.putInt("schemaVersion",2);
        var n=old.getList("teams",10).getCompound(0);
        for(String field:new String[]{"queue","speed","waiting"})n.remove(field);
        var legacy=Research.load(old,reg).get(id,2);
        h.assertTrue(legacy.job==5 && legacy.due==3600 && legacy.waiting==-1 && legacy.upgrades()==0,"legacy job import");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void fieldService(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TERMINAL.get()));
        var team=Research.of(h.getLevel()).get(p.getUUID(),0);
        var menu=new TerminalMenu(1,bag,InteractionHand.MAIN_HAND,TerminalMenu.roster(p,0));
        int dagger=-1;
        for(int i=0;i<FieldTools.LIST.size();i++){
            var result=FieldTools.LIST.get(i).plan().result();
            h.assertTrue(!(result.asItem() instanceof BlockItem) && result!=RELIC && result!=CORE,"remote block or relic");
            if(result==DAGGER)dagger=i;
        }
        h.assertTrue(dagger>=0 && FieldTools.LIST.size()==50,"portable tools");
        bag.add(new ItemStack(Items.IRON_INGOT,3));
        bag.add(new ItemStack(Items.LEATHER,1));
        bag.add(new ItemStack(FITTING.get(),1));
        menu.clickMenuButton(p,TerminalMenu.TOOLS+dagger);
        h.assertTrue(bag.countItem(Items.IRON_INGOT)==3 && bag.countItem(DAGGER.get())==0,"unlearned equipment");
        team.known=7 | 1<<Plans.ARMS;
        menu.clickMenuButton(p,TerminalMenu.TOOLS+dagger);
        h.assertTrue(bag.countItem(Items.IRON_INGOT)==2 && bag.countItem(DAGGER.get())==1,"portable forge");
        var blade=bag.removeItem(bag.findSlotMatchingItem(new ItemStack(DAGGER.get())),1);
        blade.setDamageValue(90);
        blade.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("A"));
        menu.tray.setItem(0,blade);
        menu.clickMenuButton(p,TerminalMenu.REPAIR);
        h.assertTrue(bag.countItem(Items.IRON_INGOT)==1 && blade.getDamageValue()==0 && blade.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME),"repair reset item");
        h.assertTrue(!menu.clickMenuButton(p,TerminalMenu.TOOLS+FieldTools.LIST.size()),"forged item id");
        var pos=new BlockPos(2,1,2);
        h.setBlock(pos,DESK.get());
        p.setPos(h.absolutePos(pos).getCenter());
        var desk=new BenchMenu(2,bag,(Workshop)h.getLevel().getBlockEntity(h.absolutePos(pos)));
        blade.setDamageValue(25);
        bag.add(new ItemStack(Items.IRON_INGOT));
        desk.tray.setItem(0,menu.tray.removeItem(0,1));
        desk.clickMenuButton(p,BenchMenu.REPAIR);
        h.assertTrue(bag.countItem(Items.IRON_INGOT)==1 && !desk.tray.getItem(0).isDamaged(),"workbench repair");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void wrench(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var pos=h.absolutePos(new BlockPos(2,1,2));
        var level=h.getLevel();
        p.setPos(pos.getCenter());
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(WRENCH.get()));
        level.setBlockAndUpdate(pos,MILL.get().defaultBlockState());
        var mill=(Workshop)level.getBlockEntity(pos);
        mill.items.setStackInSlot(0,new ItemStack(SHAFT.get(),3));
        mill.progress=40;
        FieldTools.rotate(level,pos,level.getBlockState(pos),p);
        h.assertTrue(level.getBlockState(pos).getValue(Machine.FACE)==Direction.EAST && p.getMainHandItem().getDamageValue()==1,"wrench turn");
        h.assertTrue(level.getBlockEntity(pos)==mill && mill.items.getStackInSlot(0).getCount()==3 && mill.progress==40,"lost milling progress");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void weaponRoles(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var target=h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.COW,2,1,2);
        target.setYRot(0);
        target.setXRot(0);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(DAGGER.get()));
        p.setPos(target.position().add(0,0,-1));
        target.hurt(p.damageSources().playerAttack(p),2);
        h.assertTrue(target.getHealth()==6,"dagger backstab "+target.getHealth());
        p.setPos(target.position().add(0,0,1));
        target.invulnerableTime=0;
        target.hurt(p.damageSources().playerAttack(p),2);
        h.assertTrue(target.getHealth()==4,"dagger front "+target.getHealth());
        target.setHealth(10);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(16);
        target.invulnerableTime=0;
        target.hurt(p.damageSources().playerAttack(p),4);
        float reduction=target.getHealth()-6;
        target.setHealth(10);
        target.invulnerableTime=0;
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HAMMER.get()));
        target.hurt(p.damageSources().playerAttack(p),4);
        h.assertTrue(reduction>0 && Math.abs(target.getHealth()-6-reduction/2)<0.001,"hammer armour reduction");
        h.succeed();
    }
    @GameTest(template="river_hamlet")
    public static void village(GameTestHelper h){
        // GameTest places templates one block above its structure controller.
        h.assertTrue(h.getBlockState(new BlockPos(15,3,6)).is(MILL.get()),"missing mill");
        h.assertTrue(h.getBlockState(new BlockPos(5,3,4)).is(Blocks.COMPOSTER),"missing composter");
        var box=net.minecraft.world.phys.AABB.encapsulatingFullBlocks(h.absolutePos(BlockPos.ZERO.above()),h.absolutePos(new BlockPos(20,10,14)));
        var visitors=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,box);
        h.assertTrue(visitors.size()==2,"village population "+visitors.size());
        boolean farmer=false,smith=false;
        for(var v:visitors){
            var job=v.getVillagerData().getProfession();
            var offers=v.getOffers();
            h.assertTrue(offers.size()==(job==net.minecraft.world.entity.npc.VillagerProfession.FARMER?4:3),"unexpected offers "+offers.size());
            if(job==net.minecraft.world.entity.npc.VillagerProfession.FARMER){
                var wheat=new ItemStack(Items.WHEAT,8);
                farmer=offers.get(0).take(wheat,ItemStack.EMPTY) && wheat.isEmpty() && offers.get(0).getResult().is(FLOUR.get())
                    && offers.get(1).getResult().is(RATION.get()) && offers.get(3).getResult().is(RECIPE_NOTE.get());
            }
            if(job==net.minecraft.world.entity.npc.VillagerProfession.TOOLSMITH){
                var gears=new ItemStack(GEAR.get(),2);
                smith=offers.get(1).take(gears,ItemStack.EMPTY) && gears.isEmpty() && offers.get(1).getResult().is(Items.EMERALD)
                    && offers.get(2).getResult().is(MOLD.get());
            }
        }
        h.assertTrue(farmer && smith,"trade mismatch");
        h.succeed();
    }
    @GameTest(template="old_pump")
    public static void pumpReturn(GameTestHelper h){
        var level=h.getLevel();
        var center=h.absolutePos(new BlockPos(8,3,8));
        var button=center.north(6).above();
        var exit=center.south(7);
        var data=PumpRoom.of(level);
        var run=data.room(center);
        run.active=run.defeated=run.claimed=run.looted=true;
        run.valves=2;
        run.door=exit.west(2);
        level.setBlockAndUpdate(button,RETURN.get().defaultBlockState());
        var a=h.makeMockPlayer(GameType.SURVIVAL);
        var b=h.makeMockPlayer(GameType.SURVIVAL);
        var outside=h.makeMockPlayer(GameType.SURVIVAL);
        var roster=java.util.List.of(a,b,outside);
        a.setPos(center.north(5).getBottomCenter());
        b.setPos(center.north(4).getBottomCenter());
        outside.setPos(center.east(10).getBottomCenter());
        data.confirm(level,center,button,run,outside,roster);
        h.assertTrue(run.ready.isEmpty(),"outsider voted");
        data.confirm(level,center,button,run,a,roster);
        data.confirm(level,center,button,run,a,roster);
        long now=level.getGameTime();
        h.assertTrue(run.active && run.ready.size()==1 && run.ready.get(a.getUUID())==now+600,"duplicate vote reset room");
        run.ready.put(a.getUUID(),now);
        data.confirm(level,center,button,run,b,roster);
        h.assertTrue(run.active && run.ready.size()==1 && !run.ready.containsKey(a.getUUID()),"expired vote counted");
        level.setBlockAndUpdate(exit,Blocks.STONE.defaultBlockState());
        data.confirm(level,center,button,run,a,roster);
        h.assertTrue(run.active && !a.blockPosition().equals(exit) && !b.blockPosition().equals(exit),"blocked exit reset room");
        level.setBlockAndUpdate(exit,Blocks.AIR.defaultBlockState());
        data.confirm(level,center,button,run,a,roster);
        h.assertTrue(!run.active && run.ready.isEmpty() && run.claimed && !run.looted && level.getBlockState(button).is(PUMP_CORE.get()),"bad group reset");
        h.assertTrue(a.blockPosition().equals(exit) && b.blockPosition().equals(exit) && outside.blockPosition().equals(center.east(10)),"wrong return group");
        h.succeed();
    }
    @GameTest(template="old_pump")
    public static void pump(GameTestHelper h){
        var l=h.getLevel();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var data=PumpRoom.of(l);
        var c=h.absolutePos(new BlockPos(8,3,8));
        var run=data.room(c);
        var core=c.north(6).above();
        var door=c.south(7).west(2);
        var inlet=c.west(6);
        var outlet=c.east(6);
        h.assertTrue(l.getBlockState(core).is(PUMP_CORE.get()) && l.getBlockState(door).is(ENTRANCE.get()),"station anchors");
        p.setPos(door.getCenter());
        data.use(l,p,c,core);
        h.assertTrue(!run.claimed && !run.active,"early access");
        h.assertTrue(data.use(l,p,c,door).contains("精英"),"briefing");
        // GameTest may use peaceful difficulty. Supply a tracked test guardian directly.
        run.active=true;
        run.door=door;
        var elite=h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK,8,3,6);
        run.elite=elite.getUUID();
        run.guards.add(run.elite);
        elite.getPersistentData().putLong(PumpRoom.ORIGIN,c.asLong());
        data.use(l,p,c,outlet);
        h.assertTrue(run.valves==0,"bypassed valve sequence");
        data.use(l,p,c,inlet);
        data.use(l,p,c,outlet);
        data.use(l,p,c,c);
        data.use(l,p,c,c);
        data.use(l,p,c,core);
        h.assertTrue(p.getInventory().countItem(RATION.get())==2 && !run.claimed,"cache repeated or elite skipped");
        elite.hurt(p.damageSources().playerAttack(p),100);
        h.assertTrue(run.complete(),"elite death not recorded");
        for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.DIRT,64));
        data.use(l,p,c,core);
        h.assertTrue(!run.claimed && l.getBlockState(core).is(PUMP_CORE.get()),"full inventory lost relic");
        p.getInventory().clearContent();
        data.use(l,p,c,core);
        data.use(l,p,c,core);
        h.assertTrue(GuideBook.Goal.PUMP.done(GuideBook.flags(Research.of(l).get(p.getUUID(),l.getGameTime()))),"pump guide missing");
        h.assertTrue(run.claimed && l.getBlockState(core).is(RETURN.get()) && p.getInventory().countItem(RELIC.get())==1,"core claim");
        var reg=l.registryAccess();
        var copy=PumpRoom.load(data.save(new CompoundTag(),reg),reg);
        var saved=copy.room(c);
        h.assertTrue(saved.complete() && saved.claimed && saved.looted,"core record lost");
        saved.reset();
        h.assertTrue(saved.claimed && !saved.active && !saved.looted && !saved.defeated && saved.valves==0,"bad reset");
        saved.active=saved.defeated=true;
        saved.valves=2;
        l.setBlockAndUpdate(core,PUMP_CORE.get().defaultBlockState());
        copy.use(l,p,c,c);
        copy.use(l,p,c,core);
        h.assertTrue(p.getInventory().countItem(RELIC.get())==1 && p.getInventory().countItem(RATION.get())==2 && l.getBlockState(core).is(RETURN.get()),"repeat core or no resupply");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void tea(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var l=h.getLevel();
        p.setHealth(10);
        p.getFoodData().setFoodLevel(10);
        RATION.get().finishUsingItem(new ItemStack(RATION.get()),l,p);
        var tea=new ItemStack(TEA.get(),2);
        TEA.get().finishUsingItem(tea,l,p);
        h.assertTrue(p.hasEffect(TrailMeal.TRAIL) && p.hasEffect(TrailMeal.HONEY) && tea.getCount()==1
            && p.getInventory().countItem(Items.GLASS_BOTTLE)==1,"tea stack or meal");
        TrailMeal.HONEY.get().applyEffectTick(p,0);
        h.assertTrue(p.getHealth()==11,"tea recovery");
        var swim=net.neoforged.neoforge.common.NeoForgeMod.SWIM_SPEED;
        double base=p.getAttributeValue(swim);
        var bottle=JUICE.get().finishUsingItem(new ItemStack(JUICE.get()),l,p);
        h.assertTrue(bottle.is(Items.GLASS_BOTTLE) && p.hasEffect(TrailMeal.TRAIL) && !p.hasEffect(TrailMeal.HONEY)
            && p.hasEffect(TrailMeal.BERRY) && Math.abs(p.getAttributeValue(swim)-1.25*base)<0.001,"drink swap");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void dining(GameTestHelper h){
        var pos=h.absolutePos(new BlockPos(2,2,2));
        var l=h.getLevel();
        l.setBlockAndUpdate(pos,TABLE_BLOCK.get().defaultBlockState());
        var a=h.makeMockPlayer(GameType.SURVIVAL);
        var b=h.makeMockPlayer(GameType.SURVIVAL);
        a.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(TEA.get(),5));
        MealTable.serve(l,pos,a);
        b.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(STEW.get()));
        MealTable.serve(l,pos,b);
        h.assertTrue(b.getMainHandItem().is(STEW.get()),"mixed servings");
        for(int i=0;i<4;i++)MealTable.serve(l,pos,a);
        h.assertTrue(a.getMainHandItem().getCount()==1 && l.getBlockState(pos).getValue(MealTable.TRAY)==12,"overfilled tray");
        for(int i=0;i<5;i++){
            b.getInventory().selected=i;
            b.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            MealTable.serve(l,pos,b);
        }
        h.assertTrue(b.getInventory().countItem(TEA.get())==4 && l.getBlockState(pos).getValue(MealTable.TRAY)==0,"servings lost");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void professions(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var l=h.getLevel();
        var pos=h.absolutePos(new BlockPos(2,1,2));
        p.setPos(pos.getCenter());
        var reach=net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE;
        double base=p.getAttributeValue(reach);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,new ItemStack(BELT.get()));
        Gear.update(p,l);
        Gear.update(p,l);
        h.assertTrue(p.getAttributeValue(reach)==base+2,"belt stacked");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,ItemStack.EMPTY);
        Gear.update(p,l);
        h.assertTrue(p.getAttributeValue(reach)==base,"belt leaked");
        l.setBlockAndUpdate(pos,MILL.get().defaultBlockState());
        var mill=(Workshop)l.getBlockEntity(pos);
        mill.items.setStackInSlot(0,new ItemStack(Items.WHEAT));
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(MITT.get()));
        mill.crank(p);
        h.assertTrue(mill.impulse==80,"artisan charge");
        for(int i=0;i<80;i++)mill.tick(l,l.getBlockState(pos));
        h.assertTrue(mill.items.getStackInSlot(2).is(FLOUR.get()) && mill.impulse==0,"artisan output");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void armour(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var chest=net.minecraft.world.entity.EquipmentSlot.CHEST;
        var feet=net.minecraft.world.entity.EquipmentSlot.FEET;
        var move=net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
        double base=p.getAttributeValue(move);
        p.setItemSlot(chest,new ItemStack(RUNNER_CHESTPLATE.get()));
        p.setItemSlot(feet,new ItemStack(KNIGHT_BOOTS.get()));
        Gear.update(p,h.getLevel());
        h.assertTrue(Gear.suit(p)==null && p.getAttributeValue(move)==base,"mixed suit");
        p.setItemSlot(feet,new ItemStack(RUNNER_BOOTS.get()));
        Gear.update(p,h.getLevel());
        var fall=new net.neoforged.neoforge.event.entity.living.LivingFallEvent(p,8,1);
        Gear.land(fall);
        h.assertTrue(fall.getDistance()==4 && Math.abs(p.getAttributeValue(move)-base*1.12)<0.0001,"light gear");
        p.setItemSlot(chest,new ItemStack(KNIGHT_CHESTPLATE.get()));
        p.setItemSlot(feet,new ItemStack(KNIGHT_BOOTS.get()));
        Gear.update(p,h.getLevel());
        var hit=new net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent(p,1,1,1);
        Gear.brace(hit);
        h.assertTrue(hit.getStrength()==.5f && p.getAttributeValue(move)==base,"knight gear");
        p.setItemSlot(chest,new ItemStack(RANGER_CHESTPLATE.get()));
        p.setItemSlot(feet,new ItemStack(RANGER_BOOTS.get()));
        var arrow=h.spawn(net.minecraft.world.entity.EntityType.ARROW,1,2,1);
        var cow=h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.COW,2,1,2);
        cow.hurt(p.damageSources().arrow(arrow,p),4);
        h.assertTrue(cow.getHealth()==5,"ranger arrow");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void hunter(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var l=h.getLevel();
        var type=net.minecraft.world.entity.EntityType.HUSK;
        var monster=h.spawnWithNoFreeWill(type,3,1,3);
        p.setPos(monster.position().add(1,0,0));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(HUNTER_CHESTPLATE.get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,new ItemStack(HUNTER_BOOTS.get()));
        var animal=h.spawn(net.minecraft.world.entity.EntityType.COW,3,1,5);
        float health=monster.getHealth();
        p.hurt(l.damageSources().mobAttack(monster),5);
        h.assertTrue(monster.getHealth()<health && animal.getHealth()==animal.getMaxHealth(),"no animal response");
        health=monster.getHealth();
        p.invulnerableTime=monster.invulnerableTime=0;
        p.hurt(l.damageSources().mobAttack(monster),5);
        h.assertTrue(monster.getHealth()==health,"defense cooldown");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void climbing(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var l=h.getLevel();
        var start=h.absolutePos(new BlockPos(3,1,1));
        p.setPos(start.getBottomCenter());
        p.setYRot(0);
        p.setXRot(0);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(HOOK.get()));
        var wall=start.south(5).above();
        l.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
        HOOK.get().use(l,p,InteractionHand.MAIN_HAND);
        h.assertTrue(p.getDeltaMovement().z>1 && p.getDeltaMovement().y>0 && p.getMainHandItem().getDamageValue()==1,"no pull");
        HOOK.get().use(l,p,InteractionHand.MAIN_HAND);
        h.assertTrue(p.getMainHandItem().getDamageValue()==1 && l.getBlockState(wall).is(Blocks.STONE),"hook spamming or terrain damage");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void returnAnchor(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var l=h.getLevel();
        var start=h.absolutePos(new BlockPos(2,2,2));
        var away=start.east(3);
        l.setBlockAndUpdate(start.below(),Blocks.STONE.defaultBlockState());
        p.setPos(start.getBottomCenter());
        p.setOnGround(true);
        var anchor=new ItemStack(RECALL.get());
        p.setItemInHand(InteractionHand.MAIN_HAND,anchor);
        p.setShiftKeyDown(true);
        RECALL.get().use(l,p,InteractionHand.MAIN_HAND);
        var reg=l.registryAccess();
        var saved=ItemStack.parse(reg,anchor.save(reg)).orElseThrow();
        h.assertTrue(saved.has(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER) && !saved.isDamaged(),"mark lost");
        p.setItemInHand(InteractionHand.MAIN_HAND,saved);
        p.setShiftKeyDown(false);
        p.setPos(away.getBottomCenter());
        l.setBlockAndUpdate(start.above(),Blocks.STONE.defaultBlockState());
        RECALL.get().use(l,p,InteractionHand.MAIN_HAND);
        h.assertTrue(!saved.isDamaged() && p.blockPosition().equals(away),"obstructed recall");
        l.removeBlock(start.above(),false);
        RECALL.get().use(l,p,InteractionHand.MAIN_HAND);
        h.assertTrue(saved.getDamageValue()==1 && p.blockPosition().equals(start),"return failed");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void insulation(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var l=h.getLevel();
        p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(THERMAL.get()));
        p.hurt(l.damageSources().inFire(),4);
        h.assertTrue(p.getHealth()==18 && p.getOffhandItem().getDamageValue()==1,"heat reduction");
        p.invulnerableTime=0;
        p.hurt(l.damageSources().generic(),4);
        h.assertTrue(p.getHealth()==14 && p.getOffhandItem().getDamageValue()==1,"non-fire reduction");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void terrace(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var l=h.getLevel();
        var center=h.absolutePos(new BlockPos(3,2,3));
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            l.setBlockAndUpdate(center.offset(x,-1,z),(x==0 && z==0?Blocks.WATER:x*z==0?TILES.get():Blocks.HAY_BLOCK).defaultBlockState());
        l.setBlockAndUpdate(center,TERRACE.get().defaultBlockState());
        p.setPos(center.south(17).getCenter());
        h.assertTrue(!Terrace.bless(center,p),"outside harvest radius");
        p.setPos(center.south(2).getCenter());
        h.assertTrue(Terrace.problem(l,center).isEmpty() && Terrace.bless(center,p),"no blessing");
        Terrace.bless(center,p);
        var crop=center.east(2);
        l.setBlockAndUpdate(crop.below(),Blocks.FARMLAND.defaultBlockState());
        l.setBlockAndUpdate(crop,((net.minecraft.world.level.block.CropBlock)Blocks.WHEAT).getStateForAge(7));
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(GLOVE.get()));
        var hit=new net.minecraft.world.phys.BlockHitResult(crop.getCenter(),Direction.UP,crop,false);
        GLOVE.get().useOn(new net.minecraft.world.item.context.UseOnContext(p,InteractionHand.MAIN_HAND,hit));
        h.assertTrue(p.getInventory().countItem(Items.WHEAT)==2,"bonus missing or stacked");
        l.removeBlock(center.below().east(),false);
        h.assertTrue(!Terrace.problem(l,center).isEmpty(),"damaged wonder");
        h.succeed();
    }
    /** No mod items or research are granted. Use a fixed stock of collected vanilla resources. */
    @GameTest(template="test_room",timeoutTicks=300)
    public static void fullWorkshop(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        var level=h.getLevel();
        var archive=Research.of(level);
        var owner=p.getUUID();
        long now=level.getGameTime();
        var team=archive.get(owner,now);
        h.assertTrue(team.known==0 && bag.isEmpty(),"fresh player");
        var origin=new BlockPos(3,1,2);
        var machine=origin.west(2);
        var wheel=machine.east();
        var boiler=origin.east(2).above();
        class Route {
            BenchMenu menu;
            void supply(Item item,int n){
                h.assertTrue(bag.add(new ItemStack(item,n)),"supply "+item);
            }
            ItemStack take(net.minecraft.world.level.ItemLike item,int n){
                var stack=new ItemStack(item,n);
                int slot=bag.findSlotMatchingItem(stack);
                h.assertTrue(slot>=0 && bag.getItem(slot).getCount()>=n,"missing "+stack);
                return bag.removeItem(slot,n);
            }
            void place(BlockPos pos,net.minecraft.world.level.block.Block block){
                take(block,1);
                h.setBlock(pos,block);
            }
            void fire(int ticks){
                net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity kiln=h.getBlockEntity(boiler.below());
                var pos=kiln.getBlockPos();
                for(int i=0;i<ticks;i++)
                    net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level,pos,level.getBlockState(pos),kiln);
            }
            void study(int id){
                h.assertTrue(menu.clickMenuButton(p,id),"cannot research "+Plans.TECH[id]);
                h.assertTrue(archive.get(owner,team.due).learned(id),"not learned "+Plans.TECH[id]);
            }
            void make(net.minecraft.world.level.ItemLike item,int count){
                for(int i=0;i<Plans.MAKE.length;i++)if(Plans.MAKE[i].result().asItem()==item.asItem()){
                    var site=Plans.MAKE[i].site();
                    var station=switch(site){
                        case ASSEMBLY -> origin.north();
                        case FORGE -> origin.north().east();
                        case OVEN -> origin.north().west();
                        default -> origin;
                    };
                    for(int k=0;k<count;k++)h.assertTrue(site==WorkSite.RESEARCH?menu.clickMenuButton(p,Plans.COUNT+i):
                        runJob(h,p,h.absolutePos(station),site,i),"cannot make "+item+" batch "+k);
                    return;
                }
                h.fail("missing recipe "+item);
            }
            void batch(net.minecraft.world.level.ItemLike input,net.minecraft.world.level.ItemLike output,int n){
                Workshop w=h.getBlockEntity(machine);
                w.assign(p);
                w.items.setStackInSlot(0,take(input,n));
                if(input!=Items.RAW_COPPER)w.items.setStackInSlot(1,take(FITTING,n));
                for(int ticks=0;ticks<n*Workshop.CYCLE;ticks++){
                    if(!w.powered() && ticks%20==0)w.crank(p);
                    w.tick(level,w.getBlockState());
                }
                var result=w.items.extractItem(2,64,false);
                h.assertTrue(result.is(output.asItem()) && bag.add(result),"mill failed "+output);
            }
        }
        var r=new Route();
        r.supply(Items.OAK_LOG,34);
        r.supply(Items.OAK_PLANKS,6);
        r.supply(Items.COBBLESTONE,11);
        r.supply(Items.STONE_BRICKS,9);
        r.supply(Items.CRAFTING_TABLE,2);
        r.supply(Items.IRON_INGOT,27);
        r.supply(Items.COPPER_INGOT,24);
        r.supply(Items.RAW_IRON,1);
        r.supply(Items.RAW_COPPER,5);
        r.supply(Items.CLAY_BALL,16);
        r.supply(Items.BRICK,10);
        r.supply(Items.SAND,6);
        r.supply(Items.COAL,6);
        r.supply(Items.PAPER,1);
        r.supply(Items.WATER_BUCKET,1);
        r.supply(Items.FURNACE,1);
        r.supply(Items.WATER_BUCKET,1);
        var input=net.minecraft.world.item.crafting.CraftingInput.of(2,2,java.util.List.of(r.take(Items.CRAFTING_TABLE,1),
            r.take(Items.IRON_INGOT,1),r.take(Items.OAK_PLANKS,1),r.take(Items.OAK_PLANKS,1)));
        var recipe=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,level).orElseThrow();
        bag.add(recipe.value().assemble(input,level.registryAccess()));
        var assembly=net.minecraft.world.item.crafting.CraftingInput.of(2,2,java.util.List.of(
            r.take(Items.CRAFTING_TABLE,1),r.take(Items.OAK_LOG,1),r.take(Items.OAK_LOG,1),ItemStack.EMPTY));
        var bench=level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,assembly,level).orElseThrow();
        bag.add(bench.value().assemble(assembly,level.registryAccess()));
        r.place(origin.north(),ASSEMBLY_BLOCK.get());
        r.place(origin,DESK.get());
        Workshop desk=h.getBlockEntity(origin);
        p.setPos(h.absolutePos(origin).above().getBottomCenter());
        r.menu=desk.createMenu(1,bag,p);
        r.study(0); r.make(TERMINAL,1); r.study(1); r.study(2);
        r.make(FORGE_BLOCK,1); r.place(origin.north().east(),FORGE_BLOCK.get());
        r.make(SHAFT,6); r.make(FITTING,10);
        r.study(3); r.make(MILL,1); r.place(machine,MILL.get());
        Workshop firstMill=h.getBlockEntity(machine);
        firstMill.createMenu(2,bag,p);
        r.batch(SHAFT,GEAR,3);
        r.study(4);r.make(WHEEL,1);r.place(wheel,WHEEL.get());
        r.take(Items.WATER_BUCKET,1);
        h.setBlock(wheel.below(),Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL,3));
        r.batch(SHAFT,GEAR,7);
        r.study(Plans.MACHINING);
        r.make(BLANK,5);r.batch(BLANK,PRECISION,5);
        h.assertTrue(team.machined,"production proof");
        r.study(Plans.POTTERY);r.study(Plans.ORES);
        r.make(OVEN_BLOCK,1); r.place(origin.north().west(),OVEN_BLOCK.get());
        r.make(RAW_MOLD,3);r.make(LINING,3);
        r.place(boiler.below(),Blocks.FURNACE);
        net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity kiln=h.getBlockEntity(boiler.below());
        kiln.setItem(0,r.take(RAW_MOLD,6));
        kiln.setItem(1,r.take(Items.COAL,1));
        r.fire(1650);
        var molds=kiln.removeItem(2,64);
        h.assertTrue(molds.is(MOLD.get()) && molds.getCount()==6 && bag.add(molds),"firing clay moulds");
        r.study(Plans.CASTING);r.make(PIPE,4);
        r.batch(Items.RAW_COPPER,GRIT,3);
        r.study(Plans.METALS);r.make(BEARING,3);
        r.study(Plans.STRUCTURE);r.make(Items.PISTON,4);
        r.study(Plans.STEAM);r.make(RIG,1);r.make(VALVE,1);
        r.place(boiler,RIG.get());
        kiln.setItem(0,r.take(Items.COBBLESTONE,3));
        kiln.setItem(1,r.take(Items.COAL,1));
        r.fire(1);
        r.take(Items.WATER_BUCKET,1);
        h.setBlock(boiler.east(),Blocks.WATER);
        bag.pickSlot(bag.findSlotMatchingItem(new ItemStack(PIPE.get())));
        var pos=h.absolutePos(boiler);
        for(int i=0;i<2;i++){
            SteamRig.use(level,pos,p);
            for(int s=0;s<10;s++){
                r.fire(20);
                RIG.get().tick(level.getBlockState(pos),level,pos,level.random);
            }
            SteamRig.use(level,pos,p);
        }
        h.assertTrue(team.tested && bag.countItem(RATED.get())==2,"two pressure proofs");
        r.study(Plans.GATE);r.study(Plans.MODULE);r.make(CORE,1);
        BlockPos centre=origin.south(2);
        for(int x=-2;x<=2;x++){
            r.place(centre.east(x),Blocks.STONE_BRICKS);
            if(x!=0)r.place(centre.east(x).above(4),Blocks.OAK_PLANKS);
            if(Math.abs(x)==2)for(int y=1;y<=3;y++)r.place(centre.east(x).above(y),Blocks.OAK_LOG);
        }
        var cap=level.getBlockState(pos);
        level.removeBlock(pos,false);
        h.setBlock(centre.above(4),cap);
        String result=Gate.inspect(level,desk,p,true,()->true);
        long completed=GuideBook.flags(team);
        for(var goal:java.util.EnumSet.range(GuideBook.Goal.DESK,GuideBook.Goal.IGNITION))
            h.assertTrue(goal.done(completed),"main guide incomplete: "+goal);
        h.assertTrue(team.gate!=null && bag.countItem(TERMINAL.get())==1 && bag.countItem(CORE.get())==0 && Gate.active(level,Research.of(level).portals.door(p.getUUID(),false)),result);
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void catalogue(GameTestHelper h){
        var bag=h.makeMockPlayer(GameType.SURVIVAL).getInventory();
        var plans=java.util.List.of(Plans.MAKE);
        var ids=Plans.visible(plans,bag,0,Plans.Category.ALL,"",p->true);
        h.assertTrue(ids.size()==46 && ids.stream().allMatch(i->plans.get(i).category()==Plans.Category.VANILLA),"locked recipe leaked");
        h.assertTrue(Plans.visible(plans,bag,0,Plans.Category.INDUSTRY,"加工机",p->true).isEmpty(),"search leaked locked machine");
        int all=(1<<Plans.COUNT)-1;
        var industry=Plans.visible(plans,bag,all,Plans.Category.INDUSTRY,"",p->true);
        h.assertTrue(industry.containsAll(java.util.List.of(3,4,26,27,28,29)),"machine/logistics/modules split");
        var gear=Plans.visible(plans,bag,all,Plans.Category.EQUIPMENT,"",p->true);
        h.assertTrue(gear.containsAll(java.util.List.of(31,34,42,50)) && !gear.contains(0),"equipment merge");
        bag.add(new ItemStack(Items.IRON_INGOT,2));
        bag.add(new ItemStack(Items.STICK,1));
        var results=Plans.visible(plans,bag,0,Plans.Category.ALL,"",p->true);
        h.assertTrue(results.getFirst()==33 && results.size()==ids.size(),"ready first; missing still visible");
        boolean missing=false;
        for(int id:results){
            if(!plans.get(id).canMake(bag,0))missing=true;
            else h.assertTrue(!missing,"unstable craftability sort");
        }
        h.assertTrue(Plans.visible(plans,bag,0,Plans.Category.VANILLA,"铁剑",p->true).equals(java.util.List.of(33)),"wrong original recipe index");
        h.assertTrue(plans.get(33).craft(bag,0) && bag.countItem(Items.IRON_SWORD)==1,"wrong selected output");
        h.assertTrue(Plans.visible(plans,bag,0,Plans.Category.VANILLA,"",p->true).getFirst()==0,"sort did not refresh");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void toolPrices(GameTestHelper h){
        int optimized=1<<Plans.OPTIMIZE;
        var bag=h.makeMockPlayer(GameType.SURVIVAL).getInventory();
        for(var plan:Plans.MAKE)if(plan.category()==Plans.Category.VANILLA){
            for(int flags:new int[]{0,optimized}){
                bag.clearContent();
                for(var cost:plan.costs(flags))bag.add(new ItemStack(cost.item(),cost.count()));
                h.assertTrue(plan.craft(bag,flags) && bag.countItem(plan.result().asItem())==plan.count(),"failed recipe "+plan.name());
                for(var cost:plan.costs(flags)){
                    boolean kept=flags!=0 && (cost.item()==Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE || cost.item()==Items.FLINT);
                    h.assertTrue(cost.have(bag)==(kept?1:0),"wrong price "+plan.name());
                }
            }
        }
        bag.clearContent();
        bag.add(new ItemStack(Items.BLACKSTONE));
        bag.add(new ItemStack(Items.STICK));
        h.assertTrue(!Plans.MAKE[30].craft(bag,0) && bag.countItem(Items.STICK)==1,"discount without research");
        h.assertTrue(Plans.MAKE[30].craft(bag,optimized),"stone tag or cost");
        bag.clearContent();
        var upgrade=java.util.Arrays.stream(Plans.MAKE).filter(p->p.result()==Items.NETHERITE_PICKAXE).findFirst().orElseThrow();
        var pick=new ItemStack(Items.DIAMOND_PICKAXE);
        pick.setDamageValue(31);
        var name=net.minecraft.core.component.DataComponents.CUSTOM_NAME;
        pick.set(name,net.minecraft.network.chat.Component.literal("my pick"));
        bag.setItem(0,pick);
        bag.setItem(1,new ItemStack(Items.NETHERITE_INGOT));
        h.assertTrue(!upgrade.craft(bag,optimized),"no template");
        bag.setItem(2,new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        bag.setItem(3,new ItemStack(Items.DIAMOND_PICKAXE));
        h.assertTrue(!upgrade.craft(bag,optimized) && bag.countItem(Items.NETHERITE_INGOT)==1,"ambiguous base");
        bag.removeItem(3,1);
        h.assertTrue(upgrade.craft(bag,optimized) && bag.items.stream().anyMatch(s->s.is(Items.NETHERITE_PICKAXE)
            && s.getDamageValue()==31 && s.has(name)),"lost components");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void instantResearch(GameTestHelper h){
        var r=new Research();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        var t=r.get(p.getUUID(),0);
        t.instant=true;
        h.assertTrue(!r.submit(p,0,0),"instant waived payment");
        bag.add(new ItemStack(Items.OAK_LOG,2));
        bag.add(new ItemStack(Items.COBBLESTONE,4));
        h.assertTrue(r.submit(p,0,0)&&bag.isEmpty()&&t.learned(0)&&t.job<0,"instant timer or payment");
        var creative=h.makeMockPlayer(GameType.CREATIVE);
        h.assertTrue(!r.submit(creative,0,Plans.OPTIMIZE),"creative bypassed prerequisites");
        h.assertTrue(r.submit(creative,0,0) && r.submit(creative,0,1) && r.submit(creative,0,Plans.OPTIMIZE),"creative timer");
        t.instant=false;t.queue=true;
        h.assertTrue(r.start(p.getUUID(),0,1,()->true)&&r.start(p.getUUID(),0,2,()->true),"normal queue");
        r.unlock(t,12,1);
        h.assertTrue(t.job==2 && t.waiting<0 && t.due==12+t.duration(2),"prepaid job lost");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void protectedTools(GameTestHelper h){
        var bag=h.makeMockPlayer(GameType.SURVIVAL).getInventory();
        var name=net.minecraft.core.component.DataComponents.CUSTOM_NAME;
        for(var result:java.util.List.of(Items.CARROT_ON_A_STICK,Items.MAP)){
            var plan=java.util.Arrays.stream(Plans.MAKE).filter(p->p.result()==result).findFirst().orElseThrow();
            bag.clearContent();
            for(var cost:plan.base())bag.add(new ItemStack(cost.item(),cost.count()));
            bag.getItem(0).set(name,net.minecraft.network.chat.Component.literal("keep"));
            h.assertTrue(!plan.craft(bag,0) && bag.getItem(0).has(name),"took named equipment");
        }
        bag.clearContent();
        var pick=new ItemStack(Items.IRON_PICKAXE);
        pick.setDamageValue(100);
        bag.add(new ItemStack(Items.IRON_INGOT));
        FieldTools.repair(bag,0,pick);
        h.assertTrue(pick.getDamageValue()==100 && bag.countItem(Items.IRON_INGOT)==1,"partial repair");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void bulkTools(GameTestHelper h){
        var pos=new BlockPos(1,1,1);
        h.setBlock(pos,DESK.get());
        Workshop w=h.getBlockEntity(pos);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(h.absolutePos(pos).getCenter());
        var bag=p.getInventory();
        var menu=w.createMenu(1,bag,p);
        bag.add(new ItemStack(Items.STICK,20));
        bag.add(new ItemStack(Items.COBBLESTONE,30));
        h.assertTrue(!menu.clickMenuButton(p,Plans.BATCH_MAX+3) && bag.countItem(Items.STICK)==20,"forged bulk research");
        int id=Plans.COUNT+30;
        h.assertTrue(!produce(h,menu,p,Plans.BATCH_EIGHT+id) && !produce(h,menu,p,Plans.BATCH_MAX+id),"obsolete batch");
        h.assertTrue(produce(h,menu,p,Plans.BATCH_STACK+id) && bag.countItem(Items.STONE_PICKAXE)==1
            && bag.countItem(Items.COBBLESTONE)==27,"unstackable");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void stackCrafting(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var bag=p.getInventory();
        var shaft=java.util.Arrays.stream(Plans.MAKE).filter(plan->plan.result()==SHAFT).findFirst().orElseThrow();
        bag.add(new ItemStack(Items.OAK_LOG,22));
        h.assertTrue(shaft.craft(bag,2,Plans.BATCH_STACK)&&bag.countItem(SHAFT.get())==64&&bag.countItem(Items.OAK_LOG)==6,"one stack");
        h.assertTrue(shaft.craft(bag,2,Plans.BATCH_STACK)&&bag.countItem(SHAFT.get())==88,"partial stack");
        bag.clearContent();bag.add(new ItemStack(Items.STICK,10));bag.add(new ItemStack(Items.COBBLESTONE,15));
        h.assertTrue(Plans.MAKE[30].craft(bag,0,Plans.BATCH_STACK)&&bag.countItem(Items.STONE_PICKAXE)==1,"unstackable");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void packAssembly(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=player.getInventory();
        player.setData(TravelPack.SIZE,54);
        var pack=TravelPack.storage(player);
        var pos=h.absolutePos(new BlockPos(2,2,2));
        h.getLevel().setBlockAndUpdate(pos,ASSEMBLY_BLOCK.get().defaultBlockState());
        player.setPos(pos.getCenter());
        var team=Research.of(h.getLevel()).get(player.getUUID(),0);
        var machine=java.util.Arrays.stream(Plans.MAKE).filter(v->v.result()==MILL).findFirst().orElseThrow();
        int id=java.util.List.of(Plans.MAKE).indexOf(machine);
        bag.setItem(5,new ItemStack(Items.OAK_LOG));
        bag.setItem(35,new ItemStack(FITTING.get(),3));
        pack.setItem(0,new ItemStack(Items.BIRCH_LOG,5));
        pack.setItem(53,new ItemStack(SHAFT.get(),2));
        pack.setItem(38,new ItemStack(FITTING.get(),6));
        h.assertTrue(!runJob(h,player,pos,WorkSite.ASSEMBLY,id),"pack bypassed tech");
        team.known=15;
        h.assertTrue(machine.canMake(bag,team.known) && Plans.logs(1).have(bag)==6,"joined counts");
        h.assertTrue(runJob(h,player,pos,WorkSite.ASSEMBLY,id),"assembly failed");
        var remaining=TravelPack.storage(player);
        h.assertTrue(bag.countItem(MILL.asItem())==1 && bag.countItem(FITTING.get())==0 && bag.countItem(Items.OAK_LOG)==0
            && remaining.getItem(0).getCount()==3 && remaining.getItem(38).getCount()==6 && remaining.getItem(53).isEmpty(),"wrong payment order");
        h.assertTrue(!runJob(h,player,pos,WorkSite.ASSEMBLY,id) && TravelPack.storage(player).getItem(0).getCount()==3,"charged missing input");
        var other=h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(Plans.logs(1).have(other.getInventory())==0,"shared materials");
        var restored=h.makeMockPlayer(GameType.SURVIVAL);
        restored.load(player.saveWithoutId(new CompoundTag()));
        h.assertTrue(TravelPack.storage(restored).getItem(38).getCount()==6 && TravelPack.storage(restored).getItem(53).isEmpty(),"reload rolled back");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void packStackAndSpace(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var bag=p.getInventory();
        p.setData(TravelPack.SIZE,27);
        var shaft=java.util.Arrays.stream(Plans.MAKE).filter(v->v.result()==SHAFT).findFirst().orElseThrow();
        TravelPack.storage(p).setItem(26,new ItemStack(Items.BIRCH_LOG,17));
        for(int i=0;i<36;i++)bag.setItem(i,new ItemStack(Items.STONE,64));
        h.assertTrue(!shaft.craft(bag,2) && Plans.logs(1).have(bag)==17,"overflow charged");
        bag.setItem(9,new ItemStack(Items.OAK_LOG));
        h.assertTrue(shaft.craft(bag,2) && bag.getItem(9).is(SHAFT.get()) && Plans.logs(1).have(bag)==17,"payment frees slot");
        bag.clearContent();
        bag.setItem(0,new ItemStack(Items.OAK_LOG,2));
        h.assertTrue(shaft.stackBatches(bag,2)==16 && shaft.craft(bag,2,Plans.BATCH_STACK)
            && bag.countItem(SHAFT.get())==64 && TravelPack.storage(p).getItem(26).getCount()==3,"shift cross-pack cap");
        h.assertTrue(shaft.craft(bag,2,Plans.BATCH_STACK) && bag.countItem(SHAFT.get())==76 && TravelPack.storage(p).isEmpty(),"last batch");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void packTools(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var bag=p.getInventory();
        p.setData(TravelPack.SIZE,27);
        var pack=TravelPack.storage(p);
        var upgrade=java.util.Arrays.stream(Plans.MAKE).filter(v->v.result()==Items.NETHERITE_PICKAXE).findFirst().orElseThrow();
        int optimized=1<<Plans.OPTIMIZE;
        var pick=new ItemStack(Items.DIAMOND_PICKAXE);
        pick.setDamageValue(17);
        var enchant=h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY);
        pick.enchant(enchant,3);
        var name=net.minecraft.core.component.DataComponents.CUSTOM_NAME;
        pick.set(name,net.minecraft.network.chat.Component.literal("Deep"));
        pack.setItem(2,pick);
        pack.setItem(6,new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        pack.setItem(9,new ItemStack(Items.NETHERITE_INGOT));
        bag.setItem(0,new ItemStack(Items.DIAMOND_PICKAXE));
        h.assertTrue(!upgrade.craft(bag,optimized) && TravelPack.storage(p).getItem(9).getCount()==1,"ambiguous upgrade");
        bag.clearContent();
        var rod=new ItemStack(Items.FISHING_ROD);
        rod.set(name,net.minecraft.network.chat.Component.literal("Keep"));
        pack.setItem(3,rod);
        var summary=TravelPack.materialSummary(p.getData(TravelPack.CONTENTS));
        h.assertTrue(!summary.stream().anyMatch(s->s.is(Items.FISHING_ROD)||s.has(name))
            && summary.stream().anyMatch(s->s.is(Items.DIAMOND_PICKAXE)),"unsafe preview");
        h.assertTrue(upgrade.craft(bag,optimized) && bag.items.stream().anyMatch(s->s.is(Items.NETHERITE_PICKAXE)
            && s.getDamageValue()==17 && s.has(name) && s.getEnchantments().getLevel(enchant)==3),"upgrade lost components");
        var left=TravelPack.storage(p);
        h.assertTrue(left.getItem(6).getCount()==1 && left.getItem(2).isEmpty() && left.getItem(9).isEmpty()
            && ItemStack.matches(left.getItem(3),rod),"template or protected item lost");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void packResearchAndRepair(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var bag=p.getInventory();
        p.setData(TravelPack.SIZE,27);
        var pack=TravelPack.storage(p);
        pack.setItem(0,new ItemStack(Items.OAK_LOG,2));
        pack.setItem(1,new ItemStack(Items.COBBLESTONE,3));
        var research=new Research();
        h.assertTrue(!research.submit(p,0,0) && Plans.logs(1).have(bag)==2,"partial study charge");
        bag.setItem(10,new ItemStack(Items.COBBLESTONE));
        h.assertTrue(research.submit(p,0,0) && bag.isEmpty() && TravelPack.storage(p).isEmpty(),"study payment");
        var tool=new ItemStack(Items.IRON_PICKAXE);
        tool.setDamageValue(5);
        TravelPack.storage(p).setItem(7,new ItemStack(Items.IRON_INGOT));
        h.assertTrue(FieldTools.quote(tool,bag,0).ok(),"missing repair preview");
        FieldTools.repair(bag,0,tool);
        h.assertTrue(!tool.isDamaged() && TravelPack.storage(p).isEmpty(),"pack repair");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void manualOven(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        p.setData(TravelPack.SIZE,27);
        var pack=TravelPack.storage(p);
        pack.setItem(0,new ItemStack(FLOUR.get(),4));
        pack.setItem(1,new ItemStack(Items.HONEY_BOTTLE,2));
        pack.setItem(2,new ItemStack(Items.CHARCOAL,2));
        var pos=h.absolutePos(new BlockPos(2,2,2));
        var l=h.getLevel();
        l.setBlockAndUpdate(pos,OVEN_BLOCK.get().defaultBlockState());
        p.setPos(pos.getCenter());
        var team=Research.of(l).get(p.getUUID(),l.getGameTime());
        team.known=1<<Plans.PROVISIONS;
        team.honeyRecipe=true;
        int id=indexFor(HONEY_LOAF);
        var menu=new CraftMenu(2,bag,pos,WorkSite.OVEN);
        var tray=menu.kitchen;
        bag.setItem(9,new ItemStack(FLOUR.get(),4));
        bag.setItem(10,new ItemStack(Items.HONEY_BOTTLE,2));
        bag.setItem(11,new ItemStack(Items.CHARCOAL,2));
        h.assertTrue(!Plans.MAKE[id].craft(bag,team.catalogue()) && !menu.clickMenuButton(p,id)
            && bag.countItem(FLOUR.get())==4,"auto-fed kitchen");
        h.assertTrue(!menu.getSlot(36).mayPlace(bag.getItem(11)) && !menu.getSlot(38).mayPlace(bag.getItem(9))
            && !menu.getSlot(39).mayPlace(bag.getItem(9)) && !menu.getSlot(40).mayPlace(bag.getItem(9)),"wrong slot access");
        menu.quickMoveStack(p,1);
        menu.quickMoveStack(p,0);
        h.assertTrue(!menu.clickMenuButton(p,id) && tray.inputs.countItem(FLOUR.get())==4,"took fuel from inventory");
        menu.quickMoveStack(p,2);
        h.assertTrue(tray.inputs.getItem(2).is(Items.CHARCOAL) && !menu.clickMenuButton(p,indexFor(Items.BREAD))
            && !menu.clickMenuButton(p,id+Plans.BATCH_EIGHT),"wrong recipe or batch");
        tray.outputs.setItem(1,new ItemStack(Items.GLASS_BOTTLE,64));
        h.assertTrue(!menu.clickMenuButton(p,id) && tray.inputs.countItem(Items.HONEY_BOTTLE)==2,"bottle overflow");
        tray.outputs.removeItem(1,1);
        h.assertTrue(menu.clickMenuButton(p,id+Plans.BATCH_STACK) && tray.outputs.countItem(HONEY_LOAF.get())==2
            && tray.outputs.countItem(Items.GLASS_BOTTLE)==64 && tray.inputs.countItem(Items.CHARCOAL)==1,"bottle batch cap");
        menu.quickMoveStack(p,40);
        h.assertTrue(menu.clickMenuButton(p,id) && tray.inputs.isEmpty() && !menu.clickMenuButton(p,id),"double charge");
        menu.quickMoveStack(p,39);
        h.assertTrue(bag.countItem(HONEY_LOAF.get())==4 && tray.outputs.countItem(Items.GLASS_BOTTLE)==1
            && TravelPack.storage(p).countItem(FLOUR.get())==4 && TravelPack.storage(p).countItem(Items.CHARCOAL)==2,"pack or result changed");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void kitchenAllRecipes(GameTestHelper h){
        int known=((1<<Plans.COUNT)-1)|Plans.HONEY_KNOWN;
        for(var plan:Plans.MAKE)if(plan.site().kitchen()){
            var tray=new KitchenTray(plan.site());
            for(var c:plan.costs(known)){
                var stack=new ItemStack(c.item(),c.count()*2);
                int i=0;
                while(i<3 && (!tray.inputs.getItem(i).isEmpty() || !tray.accepts(i,stack)))i++;
                h.assertTrue(i<3,"unplaceable ingredient "+plan.name());
                tray.inputs.setItem(i,stack);
            }
            h.assertTrue(tray.cook(plan,0,true,false)==0,"locked kitchen recipe");
            tray.outputs.setItem(0,new ItemStack(Items.STONE));
            h.assertTrue(tray.cook(plan,known,true,false)==0,"overwrote output");
            tray.outputs.clearContent();
            int limit=Math.min(2,new ItemStack(plan.result()).getMaxStackSize()/plan.count());
            h.assertTrue(tray.cook(plan,known,true,true)==limit
                && tray.outputs.countItem(plan.result().asItem())==limit*plan.count(),"kitchen batch "+plan.name());
            if(limit==1){
                h.assertTrue(tray.cook(plan,known,true,false)==0,"stacked non-stackable meal");
                tray.outputs.removeItem(0,1);
                h.assertTrue(tray.cook(plan,known,true,false)==1,"second serving lost");
            }
            h.assertTrue(tray.inputs.isEmpty(),"unpaid meal");
        }
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void packTerminal(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);var bag=p.getInventory();
        p.setData(TravelPack.SIZE,27);
        var storage=TravelPack.storage(p);
        var terminal=new ItemStack(TERMINAL.get());
        storage.setItem(0,terminal.copy());
        h.assertTrue(TravelPack.stranded(p),"legacy retrieval");
        var m=new PackMenu(4,bag,storage);
        h.assertTrue(!m.getSlot(0).mayPlace(terminal)&&!storage.canPlaceItem(0,terminal),"direct insertion");
        m.quickMoveStack(p,0);
        h.assertTrue(!TravelPack.stranded(p)&&TerminalMenu.hasTerminal(p),"failed rescue");
        for(int i=27;i<m.slots.size();i++)if(m.getSlot(i).getItem().is(TERMINAL.get()))
            h.assertTrue(m.quickMoveStack(p,i).isEmpty(),"terminal quick moved");
        h.assertTrue(storage.isEmpty() && m.getSlot(0).mayPlace(new ItemStack(Items.PAPER)),"pack filter");
        var term=new TerminalMenu(2,bag,null,TerminalMenu.roster(p,0));
        h.assertTrue(term.stillValid(p)&&!term.clickMenuButton(p,9),"retired travel action");
        bag.clearContent();h.assertTrue(!term.stillValid(p),"missing terminal");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void flagStyles(GameTestHelper h){
        var a=new TrailAtlas();var level=h.getLevel();
        var owner=UUID.randomUUID();var other=UUID.randomUUID();var group=Research.of(level).parties;
        a.add(BlockPos.ZERO,owner,"old",0);
        a.configure(BlockPos.ZERO,other,"forged",1,1,false,group);
        a.configure(BlockPos.ZERO,owner,"bad",99,0,false,group);
        h.assertTrue(a.visible(owner,BlockPos.ZERO,group,0).pins().getFirst().name().equals("old"),"unauthorized flag edit");
        a.configure(BlockPos.ZERO,owner,"北门",4,3,false,group);
        var reg=level.registryAccess();
        var pin=TrailAtlas.load(a.save(new CompoundTag(),reg),reg).visible(owner,BlockPos.ZERO,group,0).pins().getFirst();
        h.assertTrue(pin.name().equals("北门")&&pin.color()==4&&pin.shape()==3,"lost style");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void wrenchBoiler(GameTestHelper h){
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        var level=h.getLevel();var pos=h.absolutePos(new BlockPos(2,2,2));
        player.setPos(pos.getCenter());player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(WRENCH.get()));
        level.setBlockAndUpdate(pos,RIG.get().defaultBlockState().setValue(SteamRig.TESTED,true));
        level.setBlockAndUpdate(pos.east(),MILL.get().defaultBlockState());
        h.assertTrue(!Dismantle.attempt(level,pos,player)&&!Dismantle.attempt(level,pos.east(),player),"target changed");
        h.assertTrue(!Dismantle.attempt(level,pos,player)&&Dismantle.attempt(level,pos,player)&&level.isEmptyBlock(pos),"double use");
        var drops=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(1));
        h.assertTrue(drops.size()==1,"boiler drop");
        var stack=drops.getFirst().getItem();
        h.assertTrue(stack.is(RIG.get().asItem()) && !ItemStack.isSameItemSameComponents(stack,new ItemStack(RIG.get())),"untested merged");
        var props=stack.get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
        h.assertTrue(props!=null&&Boolean.TRUE.equals(props.get(SteamRig.TESTED)),"lost qualification");
        h.succeed();
    }
    private static boolean produce(GameTestHelper h,BenchMenu desk,net.minecraft.world.entity.player.Player p,int button){
        int id=(button&255)-Plans.COUNT;
        var site=Plans.MAKE[id].site();
        if(site==WorkSite.RESEARCH)return desk.clickMenuButton(p,button);
        h.assertTrue(!desk.clickMenuButton(p,button),"desk bypassed "+site);
        var pos=h.absolutePos(new BlockPos(3,3,3));
        var block=switch(site){
            case FORGE -> FORGE_BLOCK.get();
            case ASSEMBLY -> ASSEMBLY_BLOCK.get();
            case KETTLE -> KETTLE_BLOCK.get();
            case OVEN -> OVEN_BLOCK.get();
            default -> throw new IllegalStateException();
        };
        var level=h.getLevel();
        if(site==WorkSite.KETTLE)level.setBlockAndUpdate(pos.below(),Blocks.CAMPFIRE.defaultBlockState());
        level.setBlockAndUpdate(pos,block.defaultBlockState());
        return runJob(h,p,pos,site,id+(button&~255));
    }
    private static boolean runJob(GameTestHelper h,net.minecraft.world.entity.player.Player p,BlockPos pos,WorkSite site,int id){
        var station=new CraftMenu(8,p.getInventory(),pos,site);
        if(station.kitchen!=null){
            for(var cost:Plans.MAKE[id&255].costs(station.known())){
                for(int i=0;i<36;i++)if(cost.match(station.slots.get(i).getItem())){
                    station.quickMoveStack(p,i);
                    break;
                }
            }
        }
        boolean ok=station.clickMenuButton(p,id);
        // Mock players do not receive vanilla clearContainer returns. Explicitly collect every stack.
        for(int i=36;i<station.slots.size();i++)station.quickMoveStack(p,i);
        station.removed(p);
        return ok;
    }

    @GameTest(template="test_room")
    public static void kitchen(GameTestHelper h){
        var l=h.getLevel();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        var pos=h.absolutePos(new BlockPos(2,2,2));
        p.setPos(pos.east().getCenter());
        var team=Research.of(l).get(p.getUUID(),l.getGameTime());
        team.known=1<<Plans.PROVISIONS|1<<Plans.POTTERY;
        l.setBlockAndUpdate(pos,KETTLE_BLOCK.get().defaultBlockState());
        bag.add(new ItemStack(POT.get()));bag.add(new ItemStack(FLOUR.get()));bag.add(new ItemStack(Items.COOKED_BEEF));
        var menu=new CraftMenu(2,bag,pos,WorkSite.KETTLE);
        for(int i=27;i<30;i++)menu.quickMoveStack(p,i);
        h.assertTrue(!menu.clickMenuButton(p,15) && menu.kitchen.inputs.countItem(POT.get())==1,"cold pot");
        l.setBlockAndUpdate(pos.below(),Blocks.CAMPFIRE.defaultBlockState());
        h.assertTrue(menu.clickMenuButton(p,15) && menu.kitchen.outputs.countItem(STEW.get())==1 && bag.countItem(STEW.get())==0,"missing serving");
        menu.quickMoveStack(p,39);
        h.assertTrue(bag.countItem(STEW.get())==1 && bag.countItem(POT.get())==0,"collect stew");
        h.assertTrue(!menu.clickMenuButton(p,15),"charged twice");
        long now=l.getGameTime();
        bag.add(new ItemStack(POT.get()));bag.add(new ItemStack(FLOUR.get()));bag.add(new ItemStack(Items.COOKED_BEEF));
        l.setBlockAndUpdate(pos.below(),Blocks.AIR.defaultBlockState());
        h.assertTrue(!menu.clickMenuButton(p,15) && bag.countItem(POT.get())==1,"cold pot charged");
        menu.removed(p);
        l.setBlockAndUpdate(pos.below(),Blocks.CAMPFIRE.defaultBlockState());
        h.assertTrue(!menu.clickMenuButton(p,15) && bag.countItem(POT.get())==1,"closed pot");
        l.setBlockAndUpdate(pos,OVEN_BLOCK.get().defaultBlockState());
        int loaf=0;
        for(int i=0;i<Plans.MAKE.length;i++)if(Plans.MAKE[i].result()==HONEY_LOAF)loaf=i;
        bag.add(new ItemStack(FLOUR.get(),2));bag.add(new ItemStack(Items.HONEY_BOTTLE));bag.add(new ItemStack(Items.CHARCOAL));
        h.assertTrue(!runJob(h,p,pos,WorkSite.OVEN,loaf),"unknown recipe");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(RECIPE_NOTE.get(),2));
        RECIPE_NOTE.get().use(l,p,InteractionHand.MAIN_HAND);
        RECIPE_NOTE.get().use(l,p,InteractionHand.MAIN_HAND);
        h.assertTrue(p.getMainHandItem().getCount()==1 && team.honeyRecipe,"duplicate note");
        var restored=Research.load(Research.of(l).save(new CompoundTag(),l.registryAccess()),l.registryAccess());
        h.assertTrue(restored.get(p.getUUID(),now).honeyRecipe,"lost recipe");
        h.assertTrue(runJob(h,p,pos,WorkSite.OVEN,loaf) && bag.countItem(HONEY_LOAF.get())==2
            && bag.countItem(Items.GLASS_BOTTLE)==1 && bag.countItem(Items.CHARCOAL)==0,"oven");
        h.succeed();
    }
    @GameTest(template="test_room")
    public static void workstations(GameTestHelper h){
        var l=h.getLevel();
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        var pos=h.absolutePos(new BlockPos(2,2,2));
        p.setPos(pos.east().getCenter());
        var team=Research.of(l).get(p.getUUID(),l.getGameTime());
        team.known=7;
        for(var plan:Plans.MAKE)h.assertTrue(plan.site()!=null,"unassigned "+plan.name());
        l.setBlockAndUpdate(pos,ASSEMBLY_BLOCK.get().defaultBlockState());
        bag.add(new ItemStack(Items.OAK_LOG,20));bag.add(new ItemStack(Items.IRON_INGOT));bag.add(new ItemStack(WRENCH.get()));
        var menu=new CraftMenu(2,bag,pos,WorkSite.ASSEMBLY);
        h.assertTrue(!menu.clickMenuButton(p,2) && menu.clickMenuButton(p,1),"wrong site");
        h.assertTrue(bag.countItem(SHAFT.get())==4 && bag.countItem(Items.OAK_LOG)==19,"instant output");
        h.assertTrue(!menu.clickMenuButton(p,250) && !menu.clickMenuButton(p,251),"obsolete job buttons");
        h.assertTrue(runJob(h,p,pos,WorkSite.ASSEMBLY,1+Plans.BATCH_STACK) && bag.countItem(SHAFT.get())==68,"stack order");
        h.assertTrue(menu.clickMenuButton(p,1),"next job");
        l.setBlockAndUpdate(pos,MILL.get().defaultBlockState());
        h.assertTrue(!menu.clickMenuButton(p,1) && bag.countItem(Items.OAK_LOG)==2,"broken station");
        Workshop mill=(Workshop)l.getBlockEntity(pos);
        mill.assign(p);
        mill.items.setStackInSlot(0,new ItemStack(Items.TERRACOTTA));
        h.assertTrue(mill.issue()==4,"pottery bypass");
        team.known|=1<<Plans.POTTERY;
        for(int i=0;i<Workshop.CYCLE;i++){
            if(i%20==0)mill.crank(p);
            mill.tick(l,mill.getBlockState());
        }
        var out=mill.items.getStackInSlot(2);
        h.assertTrue(out.is(TILES.asItem()) && out.getCount()==2,"finished tiles");
        h.succeed();
    }
    private static int indexFor(net.minecraft.world.level.ItemLike item){
        for(int i=0;i<Plans.MAKE.length;i++)if(Plans.MAKE[i].result()==item)return i;
        throw new AssertionError("missing plan "+item);
    }

    @GameTest(template="test_room")
    public static void instantDeskAndHooks(GameTestHelper h){
        var l=h.getLevel();
        var pos=h.absolutePos(new BlockPos(3,1,3));
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var bag=p.getInventory();
        p.setPos(pos.east().getCenter());
        var team=Research.of(l).get(p.getUUID(),l.getGameTime());
        l.setBlockAndUpdate(pos,DESK.get().defaultBlockState());
        var desk=new BenchMenu(1,bag,(Workshop)l.getBlockEntity(pos));
        int button=Plans.COUNT+indexFor(ASSEMBLY_BLOCK);
        bag.add(new ItemStack(Items.CRAFTING_TABLE));
        bag.add(new ItemStack(Items.BIRCH_LOG,2));
        team.known=0;
        h.assertTrue(!desk.clickMenuButton(p,button),"desk bypassed research");
        team.known=1;
        h.assertTrue(desk.clickMenuButton(p,button) && bag.countItem(ASSEMBLY_BLOCK.asItem())==1
            && bag.countItem(Items.CRAFTING_TABLE)==0 && bag.countItem(Items.BIRCH_LOG)==0,"desk assembly");
        l.setBlockAndUpdate(pos,ASSEMBLY_BLOCK.get().defaultBlockState());
        var m=new CraftMenu(2,bag,pos,WorkSite.ASSEMBLY);
        var hook=new ItemStack(HOOK.get());
        hook.setDamageValue(22);
        hook.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("river"));
        bag.add(hook);bag.add(new ItemStack(BEARING.get()));bag.add(new ItemStack(Items.STRING,2));
        int swing=indexFor(SWING_HOOK);
        h.assertTrue(!m.clickMenuButton(p,swing),"early swing");
        team.known=(1<<Plans.COUNT)-1;
        h.assertTrue(m.clickMenuButton(p,swing) && bag.countItem(HOOK.get())==0 && bag.countItem(SWING_HOOK.get())==1,"upgrade 1");
        bag.add(new ItemStack(PRECISION.get()));bag.add(new ItemStack(GEAR.get(),2));
        h.assertTrue(m.clickMenuButton(p,indexFor(REEL_HOOK)) && bag.countItem(SWING_HOOK.get())==0,"upgrade 2");
        var upgraded=bag.items.stream().filter(it->it.is(REEL_HOOK.get())).findFirst().orElseThrow();
        h.assertTrue(upgraded.getDamageValue()==22 && upgraded.getHoverName().getString().equals("river"),"lost components");
        h.assertTrue(FieldTools.quote(upgraded,bag,team.known).cost().item()==Items.IRON_INGOT,"repair consumes hook");
        h.succeed();
    }

    @GameTest(template="test_room")
    public static void grapple(GameTestHelper h){
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        var l=h.getLevel();
        var start=h.absolutePos(new BlockPos(3,1,1));
        var wall=start.south(5).above();
        l.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
        p.setPos(start.getBottomCenter());p.setYRot(0);p.setXRot(0);
        var hand=InteractionHand.MAIN_HAND;
        p.setItemInHand(hand,new ItemStack(SWING_HOOK.get()));
        SWING_HOOK.get().use(l,p,hand);
        h.assertTrue(p.isUsingItem() && p.hasData(SwingHook.LINE),"missing anchor");
        var rope=p.getData(SwingHook.LINE);
        double before=rope.length;
        SwingHook.input(p,0,1,1);
        h.assertTrue(rope.length==before,"winding without reel");
        SWING_HOOK.get().onUseTick(l,p,p.getUseItem(),72000);
        var momentum=p.getDeltaMovement();
        h.assertTrue(momentum.x>0 && momentum.length()<1.36,"directional swing");
        p.releaseUsingItem();
        h.assertTrue(!p.hasData(SwingHook.LINE) && p.getDeltaMovement().equals(momentum),"release lost velocity");
        p.setItemInHand(hand,new ItemStack(REEL_HOOK.get()));
        REEL_HOOK.get().use(l,p,hand);
        var winch=p.getData(SwingHook.LINE);
        SwingHook.input(p,0,0,1);
        h.assertTrue(winch.length<before,"reel failed");
        double shorter=winch.length;
        SwingHook.input(p,0,0,1);
        h.assertTrue(winch.length==shorter,"unbounded input");
        for(int i=1;i<=30;i++)winch.control(l.getGameTime()+i*2,0,0,-1,true);
        h.assertTrue(winch.length==18,"maximum length");
        for(int i=31;i<=64;i++)winch.control(l.getGameTime()+i*2,0,0,1,true);
        h.assertTrue(winch.length==2,"minimum length");
        l.removeBlock(wall,false);
        REEL_HOOK.get().onUseTick(l,p,p.getUseItem(),71999);
        h.assertTrue(!p.isUsingItem() && !p.hasData(SwingHook.LINE),"lost surface");
        h.succeed();
    }
}
