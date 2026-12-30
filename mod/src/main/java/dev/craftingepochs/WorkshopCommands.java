package dev.craftingepochs;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import static net.minecraft.commands.Commands.*;
import static dev.craftingepochs.Epochs.*;

final class WorkshopCommands {
    static void register(RegisterCommandsEvent event){
        var root=literal("ce");
        root.then(literal("help").executes(c->tell(c,"/ce guide · /ce research list · /ce_return"
            +(c.getSource().hasPermission(2)?" · 管理员：/ce research、/ce give、/ce locate":""))));
        root.then(literal("guide").executes(c->GuideBook.open(c.getSource().getPlayerOrException())));
        var research=literal("research");
        research.then(literal("list").executes(c->{
            var p=c.getSource().getPlayerOrException();
            var t=Research.of(p.serverLevel()).get(p.getUUID(),p.server.overworld().getGameTime());
            for(int i:Plans.STUDY_ORDER)tell(c,i+" "+Plans.TECH[i]+(t.learned(i)?" 已掌握":""));
            return 1;
        }));
        research.then(literal("instant").requires(s->s.hasPermission(2))
            .then(argument("enabled",BoolArgumentType.bool()).executes(c->{
                var p=c.getSource().getPlayerOrException();
                var data=Research.of(p.serverLevel());
                var t=data.get(p.getUUID(),p.server.overworld().getGameTime());
                t.instant=BoolArgumentType.getBool(c,"enabled");
                data.setDirty();
                return tell(c,"当前团队生存模式即时研究已"+(t.instant?"开启":"关闭")+"，已排队的项目保持不变");
            })));
        research.then(literal("finish").requires(s->s.hasPermission(2)).executes(c->unlock(c,-1)));
        research.then(literal("unlockall").requires(s->s.hasPermission(2)).executes(c->unlock(c,-2)));
        research.then(literal("unlock").requires(s->s.hasPermission(2))
            .then(argument("id",IntegerArgumentType.integer(0,Plans.COUNT-1)).executes(c->unlock(c,IntegerArgumentType.getInteger(c,"id")))));
        root.then(research);
        var give=literal("give").requires(s->s.hasPermission(2));
        for(String kit:new String[]{"starter","workshop","gate"})
            give.then(literal(kit).executes(c->{
                ServerPlayer p=c.getSource().getPlayerOrException();
                ItemStack[] items=switch(kit){
                    case "starter" -> new ItemStack[]{new ItemStack(DESK.get()),new ItemStack(Items.OAK_LOG,16),
                        new ItemStack(Items.COBBLESTONE,16),new ItemStack(Items.STICK,16),new ItemStack(Items.IRON_INGOT,12),
                        new ItemStack(Items.COPPER_INGOT,8),new ItemStack(Items.PAPER,3)};
                    case "workshop" -> new ItemStack[]{new ItemStack(MILL.get()),new ItemStack(WHEEL.get()),new ItemStack(WIND.get()),
                        new ItemStack(SHAFT.get(),16),new ItemStack(FITTING.get(),16),new ItemStack(Items.WATER_BUCKET),new ItemStack(TERMINAL.get())};
                    default -> new ItemStack[]{new ItemStack(DESK.get()),new ItemStack(Items.STONE_BRICKS,5),new ItemStack(Items.OAK_LOG,6),
                        new ItemStack(Items.OAK_PLANKS,4),new ItemStack(RIG.get()),new ItemStack(CORE.get())};
                };
                for(var item:items)p.getInventory().placeItemBackInInventory(item);
                return tell(c,"已发放测试物资 "+kit+"，不会跳过生产和试压条件");
            }));
        root.then(give);
        var locate=literal("locate").requires(s->s.hasPermission(2));
        for(String type:new String[]{"village","dungeon"})
            locate.then(literal(type).executes(c->{
                var source=c.getSource();
                source.getServer().getCommands().performPrefixedCommand(source,"locate structure craftingepochs:"+
                    (type.equals("village")?"river_hamlet":"old_pump"));
                return 1;
            }));
        event.getDispatcher().register(root.then(locate));
    }
    private static int unlock(CommandContext<CommandSourceStack> c,int id)throws CommandSyntaxException{
        var p=c.getSource().getPlayerOrException();
        var data=Research.of(p.serverLevel());
        long now=p.server.overworld().getGameTime();
        var t=data.get(p.getUUID(),now);
        if(id==-1 && t.job<0){tell(c,"没有进行中的研究");return 0;}
        if(id==-1)id=t.job;
        if(id==-2)for(int i=0;i<Plans.COUNT;i++)data.unlock(t,now,i);
        else data.unlock(t,now,id);
        return tell(c,"当前团队已掌握"+(id==-2?"全部科技":Plans.TECH[id]));
    }
    private static int tell(CommandContext<CommandSourceStack> c,String message){
        c.getSource().sendSuccess(()->Component.literal(message),false);
        return 1;
    }
}
