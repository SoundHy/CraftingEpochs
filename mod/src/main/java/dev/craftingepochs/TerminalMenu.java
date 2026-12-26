package dev.craftingepochs;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

/** Only the server resolves targets. Row indices always refer to the roster shown at open. */
final class TerminalMenu extends AbstractContainerMenu {
    static final int NOTES=0, AXE=1, REPAIR=2, PREV=3, NEXT=4, REFRESH=5, LEAVE=6, PACK=7, ROWS=10, PAGE=4;
    enum Action {
        NONE(""), INVITE("邀请"), APPLY("申请"), JOIN("入队"), APPROVE("同意"), REMOVE("移除");
        final String label;
        Action(String label){this.label=label;}
    }
    record Row(UUID id,String name,Action primary,Action secondary){}
    record View(String host,boolean owner,int page,int pages,List<Row> rows){
        void write(RegistryFriendlyByteBuf buf){
            buf.writeUtf(host);buf.writeBoolean(owner);buf.writeVarInt(page);buf.writeVarInt(pages);
            buf.writeVarInt(rows.size());
            for(Row row:rows){
                buf.writeUtf(row.name);buf.writeEnum(row.primary);buf.writeEnum(row.secondary);
            }
        }
        static View read(RegistryFriendlyByteBuf buf){
            String host=buf.readUtf();
            boolean owner=buf.readBoolean();
            int page=buf.readVarInt(),pages=buf.readVarInt(),count=buf.readVarInt();
            if(count<0 || count>PAGE)throw new IllegalArgumentException("Invalid roster");
            List<Row> rows=new ArrayList<>();
            for(int i=0;i<count;i++)rows.add(new Row(null,buf.readUtf(),buf.readEnum(Action.class),buf.readEnum(Action.class)));
            return new View(host,owner,page,pages,rows);
        }
    }

    private final Player viewer;
    private final InteractionHand hand;
    private final int revision;
    final View view;
    final ContainerData data=new SimpleContainerData(4);
    private static String name(Player p){return p.getGameProfile().getName();}
    private static long now(Player p){return p.getServer().overworld().getGameTime();}
    private static Research archive(Player p){return Research.of((ServerLevel)p.level());}

    static View roster(Player p,int page){
        Parties group=archive(p).parties;
        var players=p.getServer().getPlayerList();
        UUID self=p.getUUID(),host=group.leader(self);
        long tick=now(p);
        var members=group.roster(self);
        List<Row> rows=new ArrayList<>();
        boolean owner=host.equals(self);
        for(UUID id:members){
            if(self.equals(id))continue;
            Player other=players.getPlayer(id);
            String label=(host.equals(id)?"队长 ":"队员 ")+(other!=null?name(other):group.name(id)+" 离线");
            rows.add(new Row(id,label,owner?Action.REMOVE:Action.NONE,Action.NONE));
        }
        rows.sort(Comparator.comparing(Row::name));
        if(owner){
            boolean solo=group.solo(self);
            List<Row> contacts=new ArrayList<>();
            for(Player other:players.getPlayers()){
                UUID id=other.getUUID();
                if(self.equals(id)||other.isSpectator()||!group.owns(id))continue;
                boolean invite=group.solo(id);
                if(!invite && !solo)continue;
                Action left=!invite?Action.NONE:group.incoming(self,self,id,tick)?Action.APPROVE:Action.INVITE;
                Action right=!solo?Action.NONE:group.incoming(self,id,self,tick)?Action.JOIN:Action.APPLY;
                contacts.add(new Row(id,name(other),left,right));
            }
            contacts.sort(Comparator.comparing(Row::name));
            rows.addAll(contacts);
        }
        int pages=Math.max(1,(rows.size()+PAGE-1)/PAGE);
        page=Math.clamp(page,0,pages-1);
        return new View(owner?name(p):group.name(host),owner,page,pages,
            List.copyOf(rows.subList(page*PAGE,Math.min(rows.size(),(page+1)*PAGE))));
    }

    static void open(Player p, InteractionHand hand,int page){
        View view=roster(p,page);
        p.openMenu(new SimpleMenuProvider((id,bag,pl)->new TerminalMenu(id,bag,hand,view),
            Component.literal("便携研发终端")),buf->{buf.writeEnum(hand);view.write(buf);});
    }
    TerminalMenu(int id,Inventory bag,RegistryFriendlyByteBuf buf){
        this(id,bag,buf.readEnum(InteractionHand.class),View.read(buf));
    }
    TerminalMenu(int id,Inventory bag,InteractionHand hand,View view){
        super(Epochs.PORTABLE.get(),id);
        this.view=view;
        this.hand=hand;
        viewer=bag.player;
        revision=viewer.level().isClientSide?0:archive(viewer).parties.revision(viewer.getUUID());
        addDataSlots(data);
        sync();
    }
    private void sync(){
        if(viewer.level().isClientSide || !stillValid(viewer))return;
        long tick=now(viewer);
        Research.Team t=archive(viewer).get(viewer.getUUID(),tick);
        data.set(0,t.known);
        data.set(1,t.job+1);
        data.set(2,(int)Math.max(0,t.due-tick));
        data.set(3,t.gate==null?0:1);
    }
    @Override public void broadcastChanges(){sync();super.broadcastChanges();}
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public boolean stillValid(Player p){
        return viewer==p && !p.isSpectator() && p.getItemInHand(hand).is(Epochs.TERMINAL.get())
            && (p.level().isClientSide || revision==archive(p).parties.revision(p.getUUID()));
    }
    private String contact(Player p,Row row,Action action){
        Parties group=archive(p).parties;
        UUID self=p.getUUID(),id=row.id;
        Player other=p.getServer().getPlayerList().getPlayer(id);
        if(action==Action.REMOVE){
            if(!group.remove(self,id))return "队伍已变更，请刷新";
            if(other!=null)other.displayClientMessage(Component.literal("已离开团队，恢复个人档案"),false);
            return "已移除成员";
        }
        if(other==null||other.isSpectator())return "对方已离线或旁观";
        boolean hosting=action==Action.INVITE || action==Action.APPROVE;
        Player host=hosting?p:other,guest=hosting?other:p;
        if(action==Action.INVITE || action==Action.APPLY){
            if(!group.offer(self,host.getUUID(),guest.getUUID(),now(p)))return "请求待处理或队伍已变更，请刷新";
            other.displayClientMessage(Component.literal(name(p)+(hosting?" 邀请你入队":" 申请加入你的团队")+" · 60 秒内打开终端确认"),false);
            return "请求已发送，等待确认";
        }
        if(!group.accept(self,host.getUUID(),name(host),guest.getUUID(),name(guest),now(p)))return "请求已失效";
        other.displayClientMessage(Component.literal("已组队 · 共享 "+name(host)+" 的研究进度"),false);
        return "已组队 · 共享 "+name(host)+" 的研究进度";
    }
    private String tool(Player p,int button){
        var bag=p.getInventory();
        if(!archive(p).get(p.getUUID(),now(p)).learned(0))return "请先研究基础工艺";
        if(button==AXE){
            var axe=Plans.MAKE[0];
            if(!Plans.pay(bag,axe.costs()))return "石斧需要 1 原木和 3 圆石";
            bag.placeItemBackInInventory(new ItemStack(axe.result()));
            return "已制作石斧";
        }
        ItemStack axe=p.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
        if(!axe.is(Items.STONE_AXE)||!axe.isDamaged())return "请在另一手拿受损的石斧";
        if(!Plans.pay(bag,new Plans.Cost[]{Plans.c(Items.COBBLESTONE,1,"圆石")}))return "修理需要 1 圆石";
        axe.setDamageValue(Math.max(0,axe.getDamageValue()-44));
        bag.setChanged();
        return "已修理石斧";
    }

    @Override public boolean clickMenuButton(Player p,int button){
        if(p.level().isClientSide||!stillValid(p)||button<0)return false;
        if(button==PACK){
            TravelPack.open(p);
            return true;
        }
        if(button==PREV||button==NEXT||button==REFRESH){
            open(p,hand,view.page+(button==PREV?-1:button==NEXT?1:0));
            return true;
        }
        var data=archive(p);
        String msg;
        if(button==LEAVE){
            if(!data.parties.remove(p.getUUID(),p.getUUID()))return false;
            msg="已离队，恢复个人档案";
        }else if(button==NOTES) msg=data.recordDrawing(p.getUUID(),now(p),p.getInventory());
        else if(button==AXE||button==REPAIR)msg=tool(p,button);
        else{
            int index=button-ROWS;
            if(index<0||index>=2*view.rows.size())return false;
            Row row=view.rows.get(index/2);
            Action action=index%2==0?row.primary:row.secondary;
            if(action==Action.NONE)return false;
            msg=contact(p,row,action);
        }
        p.closeContainer();
        p.displayClientMessage(Component.literal(msg),false);
        return true;
    }
}
