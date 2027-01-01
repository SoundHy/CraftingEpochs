package dev.craftingepochs;

import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

final class FieldNetwork {
    record Shortcut(boolean map) implements CustomPacketPayload {
        static final Type<Shortcut> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Epochs.ID,"shortcut"));
        public Type<Shortcut> type(){return TYPE;}
        void handle(ServerPlayer p){
            if(p.containerMenu!=p.inventoryMenu || !p.isAlive() || p.isSpectator() || !p.inventoryMenu.getCarried().isEmpty())return;
            if(!TerminalMenu.hasTerminal(p) && (map || !TravelPack.stranded(p))){
                p.displayClientMessage(Component.literal("背包里需要有便携终端"),true);return;
            }
            if(map)TerminalMenu.openMap(p,null,0);
            else TravelPack.open(p);
        }
    }
    record Edit(BlockPos pos,String name,int color,int shape,boolean shared,int menu) implements CustomPacketPayload {
        static final Type<Edit> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Epochs.ID,"flag_edit"));
        public Type<Edit> type(){return TYPE;}
        static void open(ServerPlayer p,TrailAtlas.Pin pin){
            PacketDistributor.sendToPlayer(p,new Edit(pin.pos(),pin.name(),pin.color(),pin.shape(),pin.shared(),-1));
        }
        void handle(ServerPlayer p){
            var level=p.serverLevel();
            if(!p.isAlive()||p.isSpectator())return;
            if(menu==-1){
                if(p.containerMenu!=p.inventoryMenu || !p.canInteractWithBlock(pos,1) || !level.hasChunkAt(pos)
                    || !level.getBlockState(pos).is(Epochs.FLAG.get()) || !level.mayInteract(p,pos))return;
            }else if(!(p.containerMenu instanceof TerminalMenu m) || m.containerId!=menu || !m.stillValid(p) ||
                m.chart==null || m.chart.pins().stream().noneMatch(pin->pin.pos().equals(pos)&&pin.mine()&&!pin.torch()&&!pin.portal()))return;
            String result=TrailAtlas.of(level).configure(pos,p.getUUID(),name,color,shape,shared,Research.of(level).parties);
            p.displayClientMessage(Component.literal(result),true);
        }
    }
    record RopeInput(int forward,int strafe,int wind) implements CustomPacketPayload {
        static final Type<RopeInput> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Epochs.ID,"rope_input"));
        public Type<RopeInput> type(){return TYPE;}
    }
    static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("4");
        r.playToServer(RopeInput.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,RopeInput::forward,
            ByteBufCodecs.VAR_INT,RopeInput::strafe,ByteBufCodecs.VAR_INT,RopeInput::wind,RopeInput::new),
            (msg,c)->SwingHook.input(c.player(),msg.forward(),msg.strafe(),msg.wind()));
        r.playToServer(Shortcut.TYPE,StreamCodec.composite(ByteBufCodecs.BOOL,Shortcut::map,Shortcut::new),
            (s,c)->s.handle((ServerPlayer)c.player()));
        r.playBidirectional(Edit.TYPE,codec(),(s,c)->{
            if(c.flow()==net.minecraft.network.protocol.PacketFlow.SERVERBOUND)s.handle((ServerPlayer)c.player());
            else FlagScreen.open(s);
        });
    }
    private static StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,Edit> codec(){
        return StreamCodec.composite(BlockPos.STREAM_CODEC,Edit::pos,ByteBufCodecs.stringUtf8(48),Edit::name,
            ByteBufCodecs.VAR_INT,Edit::color,ByteBufCodecs.VAR_INT,Edit::shape,ByteBufCodecs.BOOL,Edit::shared,
            ByteBufCodecs.VAR_INT,Edit::menu,Edit::new);
    }
}
