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
        h.assertTrue(!menu.clickMenuButton(player,8),"locked mill crafted");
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
        h.assertTrue(other.clickMenuButton(player,5) && inv.countItem(Items.STONE_AXE)==1,"assembly");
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
}
