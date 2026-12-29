package dev.craftingepochs;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import static dev.craftingepochs.Plans.*;

final class GuideBook extends Item {
    // Persist only observations not already represented by the team archive.
    static final int DESK_OPEN=1,TERMINAL_USED=2,MILL_USED=4,GEAR_MADE=8,RELIC_STORED=16,
        ROTOR_INSTALLED=32,DEPOT_PLACED=64,SENT=128,PUMP_CLEARED=256,
        SHAFT_MADE=512,FITTING_MADE=1024,MILL_MADE=2048,DRIVE_MADE=4096;
    private static final String RECEIVED=Epochs.ID+".field_guide";
    private static final Map<ServerPlayer,Long> last=new WeakHashMap<>();

    enum Goal {
        DESK("打开研发台",t->has(t,DESK_OPEN)),
        BASIC("研究基础工艺",0),
        TERMINAL("制作或使用便携终端",t->has(t,TERMINAL_USED)),
        WOOD("研究木材加工",1),IRON("研究基础冶金",2),TRANSMISSION("研究机械传动",3),
        SHAFT("制作木轴",t->has(t,SHAFT_MADE)),FITTING("制作铁件",t->has(t,FITTING_MADE)),
        BUILD_MILL("制造手摇加工机",t->has(t,MILL_MADE)),
        MILL("打开加工机侧面",t->has(t,MILL_USED)),
        GEAR("加工出齿轮",t->has(t,GEAR_MADE)),
        DRIVE("研究水力或风力",t->t.learned(4)||t.learned(5)),
        BUILD_DRIVE("制作水车或风车",t->has(t,DRIVE_MADE)),
        PRECISION("掌握机械加工",MACHINING),
        BLANK("解锁精密坯件",t->Plans.usable(t.known,MACHINING)),
        MADE("本队加工出精密件",t->t.machined),
        CLAY("研究陶瓷工艺",POTTERY),PIPE("研究金属铸造",CASTING),ALLOY("研究高级冶金",METALS),
        FRAME("研究精密结构",STRUCTURE),BOILER("研究蒸汽原理",STEAM),PRESSURE("从锅炉取出耐压铜管",t->t.tested),
        DOOR("研究百工之门",GATE),CORE("研究蒸汽核心",MODULE),IGNITION("点燃百工之门",t->t.gate!=null),
        PACK("研究皮革缝制",LEATHER),MEAL("研究远行炊事",PROVISIONS),MAP("研究野外测绘",SURVEY),
        PUMP("完成旧泵站机关挑战",t->has(t,PUMP_CLEARED)),
        RELIC("存入一件回澜轮",t->has(t,RELIC_STORED)||t.relicCount()>0),
        ROTOR("在加工机装上回澜轮",t->has(t,ROTOR_INSTALLED)),
        STORAGE("研究远征仓储",CARGO),DEPOT("在主世界建仓库",t->has(t,DEPOT_PLACED)),
        DELIVERY("成功投送一组材料",t->has(t,SENT));

        final String label;
        private final Predicate<Research.Team> check;
        Goal(String label,int tech){this(label,t->t.learned(tech));}
        Goal(String label,Predicate<Research.Team> check){this.label=label;this.check=check;}
        boolean done(long mask){return (mask&(1L<<ordinal()))!=0;}
    }
    static boolean has(Research.Team t,int mark){return (t.guideMarks&mark)!=0;}
    static long flags(Research.Team t){
        long bits=0;
        for(var goal:Goal.values())if(goal.check.test(t))bits|=1L<<goal.ordinal();
        return bits;
    }
    static int production(Plans.Product plan){
        var result=plan.result();
        if(result==Epochs.SHAFT)return SHAFT_MADE;
        if(result==Epochs.FITTING)return FITTING_MADE;
        if(result==Epochs.MILL)return MILL_MADE;
        if(result==Epochs.WHEEL||result==Epochs.WIND)return DRIVE_MADE;
        return result==Epochs.TERMINAL?TERMINAL_USED:0;
    }
    static void mark(Player player,int action){
        if(player.level() instanceof ServerLevel level && !player.isSpectator()){
            var data=Research.of(level);
            data.mark(data.get(player.getUUID(),level.getServer().overworld().getGameTime()),action);
        }
    }
    GuideBook(Properties p){super(p);}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        // Open once on the initiating click. A late progress reply must not reopen a closed book.
        if(level.isClientSide)GuideScreen.openFromGame();
        else if(player instanceof ServerPlayer p)sync(p,State.UPDATE);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
    static void grant(Player p){
        var data=p.getPersistentData();
        var saved=data.getCompound(Player.PERSISTED_NBT_TAG);
        if(saved.getBoolean(RECEIVED))return;
        if(p.getInventory().countItem(Epochs.GUIDE.get())==0){
            var book=new ItemStack(Epochs.GUIDE.get());
            if(!p.getInventory().add(book))p.drop(book,false);
        }
        saved.putBoolean(RECEIVED,true);
        data.put(Player.PERSISTED_NBT_TAG,saved);
    }
    static void login(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)){
            grant(p);
            sync(p,State.LOGIN);
        }
    }
    static void tick(PlayerTickEvent.Post event){
        if(event.getEntity() instanceof ServerPlayer p && p.tickCount%20==0 && !(p instanceof FakePlayer))
            sync(p,State.UPDATE);
    }
    static int open(ServerPlayer p){sync(p,State.OPEN);return 1;}
    private static void sync(ServerPlayer p,int mode){
        var world=p.serverLevel().getServer().overworld();
        var team=Research.of(world).get(p.getUUID(),world.getGameTime());
        long mask=flags(team);
        var old=last.put(p,mask);
        if(mode!=State.UPDATE || old==null || old!=mask)
            PacketDistributor.sendToPlayer(p,new State(mask,mode));
    }
    record State(long mask,int mode) implements CustomPacketPayload {
        static final int LOGIN=0,UPDATE=1,OPEN=2;
        static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Epochs.ID,"guide"));
        @Override public Type<State> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent event){
        event.registrar("2").playToClient(State.TYPE,StreamCodec.composite(
            ByteBufCodecs.VAR_LONG,State::mask,ByteBufCodecs.VAR_INT,State::mode,State::new),
            (state,ctx)->GuideScreen.receive(state));
    }
}
