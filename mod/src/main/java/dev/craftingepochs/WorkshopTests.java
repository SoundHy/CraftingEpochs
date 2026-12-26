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
        menu.tray.setItem(0,new ItemStack(Items.OAK_LOG,2));
        menu.tray.setItem(1,new ItemStack(Items.COBBLESTONE,4));
        h.assertTrue(!menu.clickMenuButton(player,Plans.COUNT+3),"locked mill crafted");
        h.assertTrue(menu.clickMenuButton(player,0) && menu.tray.isEmpty(),"tray payment");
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
        inv.add(new ItemStack(Items.BIRCH_LOG));
        inv.add(new ItemStack(Items.COBBLESTONE,3));
        h.assertTrue(other.clickMenuButton(player,Plans.COUNT) && inv.countItem(Items.STONE_AXE)==1,"assembly");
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
        h.assertTrue(team.ready(Plans.GATE) && mill.io.getStackInSlot(2).is(PRECISION.get()),"lost operator or precise output");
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
        BlockPos centre=pos.east(2);
        for(int x=-2;x<=2;x++){
            h.setBlock(centre.south(x),Blocks.STONE_BRICKS);
            h.setBlock(centre.south(x).above(4),x==0?Blocks.FURNACE:Blocks.BIRCH_PLANKS);
            if(Math.abs(x)==2)for(int y=1;y<=3;y++)h.setBlock(centre.south(x).above(y),Blocks.OAK_LOG);
        }
        Gate.inspect(level,desk,player,true);
        h.assertTrue(team.gate==null,"no core");
        bag.add(new ItemStack(CORE.get(),2));
        h.setBlock(centre.above(),Blocks.GLASS);
        var fail=Gate.check(level,desk,null);
        h.assertTrue(fail.errors()==1 && fail.message().contains("空气"),"opening not checked");
        Gate.inspect(level,desk,player,true);
        h.assertTrue(bag.countItem(CORE.get())==2 && team.gate==null,"failed check consumed core");
        h.setBlock(centre.above(),Blocks.AIR);
        Gate.inspect(level,desk,player,false);
        h.assertTrue(team.gate==null,"preview ignited gate");
        Gate.inspect(level,desk,player,true);
        h.assertTrue(h.absolutePos(centre).equals(team.gate) && bag.countItem(CORE.get())==1,"sideways gate failed");
        h.setBlock(centre.above(4),Blocks.AIR);
        h.assertTrue(Gate.check(level,desk,null).errors()==1 && team.gate!=null,"lost T1 on damage");
        h.setBlock(centre.above(4),Blocks.FURNACE);
        Gate.inspect(level,desk,player,true);
        h.assertTrue(bag.countItem(CORE.get())==1,"repeat ignition charged player");
        var reg=level.registryAccess();
        var t=Research.load(data.save(new CompoundTag(),reg),reg).get(player.getUUID(),level.getGameTime());
        h.assertTrue(t.machined && team.gate.equals(t.gate),"T1 not saved");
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
            desk.tray.setItem(0,new ItemStack(Items.OAK_LOG,2));
            desk.tray.setItem(1,new ItemStack(Items.COBBLESTONE,4));
        }
        h.assertTrue(member.clickMenuButton(b,0) && !leader.clickMenuButton(a,0),"queue not shared");
        h.assertTrue(member.tray.isEmpty() && leader.tray.getItem(0).getCount()==2,"wrong payment");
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
        p.setItemInHand(InteractionHand.OFF_HAND,axe);
        bag.add(new ItemStack(Items.COBBLESTONE,4));
        bag.add(new ItemStack(Items.OAK_LOG));
        menu.clickMenuButton(p,TerminalMenu.REPAIR);
        h.assertTrue(axe.getDamageValue()==11 && bag.countItem(Items.COBBLESTONE)==3,"repair");
        menu.clickMenuButton(p,TerminalMenu.AXE);
        h.assertTrue(bag.countItem(Items.STONE_AXE)==2 && axe.getDamageValue()==11 && bag.countItem(Items.COBBLESTONE)==0,"stone axe");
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
        menu.tray.setItem(0,new ItemStack(POT.get()));
        menu.tray.setItem(1,new ItemStack(FLOUR.get()));
        menu.tray.setItem(2,new ItemStack(Items.COOKED_BEEF));
        int stew=Plans.COUNT+15;
        h.assertTrue(!menu.clickMenuButton(p,stew) && menu.tray.getItem(0).is(POT.get()),"pottery bypass");
        var bag=p.getInventory();
        bag.add(new ItemStack(Items.CLAY_BALL,7));
        bag.add(new ItemStack(Items.COAL));
        h.assertTrue(data.start(p.getUUID(),now,Plans.POTTERY,()->Plans.pay(bag,Plans.STUDY[Plans.POTTERY])),"research");
        h.assertTrue(data.get(p.getUUID(),now+1200).learned(Plans.POTTERY),"timer");
        h.assertTrue(menu.clickMenuButton(p,stew) && menu.tray.isEmpty() && bag.countItem(STEW.get())==1,"stew assembly");
        h.assertTrue(menu.clickMenuButton(p,Plans.COUNT+12) && bag.countItem(CLAY_POT.get())==1,"pot shaping");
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
}
