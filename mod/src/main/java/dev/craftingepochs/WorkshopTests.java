package dev.craftingepochs;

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
}
