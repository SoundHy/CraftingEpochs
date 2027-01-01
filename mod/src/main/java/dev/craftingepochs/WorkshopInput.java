package dev.craftingepochs;

import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.world.phys.*;
import net.minecraft.client.renderer.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid=Epochs.ID,value=Dist.CLIENT)
public final class WorkshopInput {
    static final KeyMapping PACK=new KeyMapping("key.craftingepochs.pack",66,"key.categories.craftingepochs");
    static final KeyMapping MAP=new KeyMapping("key.craftingepochs.map",77,"key.categories.craftingepochs");
    private record Preview(net.minecraft.client.multiplayer.ClientLevel world,BlockPos anchor,Direction back,long until){}
    private static Preview preview;
    private static boolean held;
    @SubscribeEvent public static void keys(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        if(!mc.options.keyUse.isDown())held=false;
        if(mc.player!=null && mc.player.tickCount%2==0)ropeInput(0);
        if(preview!=null && (mc.level!=preview.world || mc.level.getGameTime()>=preview.until))preview=null;
        for(var key:new KeyMapping[]{PACK,MAP})while(key.consumeClick()){
            if(mc.screen==null&&mc.player!=null&&!mc.player.isSpectator()&&mc.player.isAlive())
                PacketDistributor.sendToServer(new FieldNetwork.Shortcut(key==MAP));
        }
    }
    @SubscribeEvent public static void use(InputEvent.InteractionKeyMappingTriggered e){
        var p=Minecraft.getInstance().player;
        if(e.isUseItem() && e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND && p!=null
                && p.isShiftKeyDown() && p.getMainHandItem().is(Epochs.WRENCH.get())){
            if(held){e.setCanceled(true);e.setSwingHand(false);}
            held=true;
        }
    }
    private static int axis(KeyMapping positive,KeyMapping negative){
        return (positive.isDown()?1:0)-(negative.isDown()?1:0);
    }
    private static boolean ropeInput(int wind){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null || mc.screen!=null || !p.isUsingItem() || !p.hasData(SwingHook.LINE)
            || !(p.getUseItem().getItem() instanceof SwingHook hook) || wind!=0 && !hook.reel)return false;
        var o=mc.options;
        PacketDistributor.sendToServer(new FieldNetwork.RopeInput(axis(o.keyUp,o.keyDown),axis(o.keyLeft,o.keyRight),wind));
        return true;
    }
    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent event){
        if(event.getScrollDeltaY()!=0 && ropeInput(event.getScrollDeltaY()>0?1:-1))event.setCanceled(true);
    }
    static void project(BenchMenu m){
        var level=Minecraft.getInstance().level;
        if(level==null || m.data.get(9)==0 || level.dimension()!=net.minecraft.world.level.Level.OVERWORLD)return;
        var back=Direction.from2DDataValue(m.data.get(9)-1);
        preview=new Preview(level,m.pos.relative(back,2),back,level.getGameTime()+1200);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || preview==null)return;
        var p=preview;
        var mc=Minecraft.getInstance();
        if(p.world!=mc.level || mc.player==null || mc.player.distanceToSqr(p.anchor.getCenter())>64*64)return;
        var camera=e.getCamera().getPosition();
        var pose=e.getPoseStack();pose.pushPose();pose.translate(-camera.x,-camera.y,-camera.z);
        var buffers=mc.renderBuffers().bufferSource();
        for(int pass=0;pass<2;pass++){
            var type=pass==0?RenderType.debugFilledBox():RenderType.lines();
            var out=buffers.getBuffer(type);
            for(int y=0;y<5;y++)for(int x=-2;x<=2;x++){
                var pos=p.anchor.relative(p.back.getClockWise(),x).above(y);
                var target=Gate.part(x,y);
                var s=p.world.getBlockState(pos);
                if(target.matches(s)||s.is(Epochs.FRAME_BLOCK.get()))continue;
                boolean wrong=!s.isAir();
                int rgb=wrong?0xff5341:switch(target){
                    case BOILER->0xff9938;case POST->0x66ebbc;case BEAM->0xffdb74;default->0x72caff;
                };
                float r=(rgb>>16)/255f,g=((rgb>>8)&255)/255f,b=(rgb&255)/255f;
                var box=new AABB(pos).inflate(wrong?.008:-.045);
                if(pass==0)LevelRenderer.addChainedFilledBoxVertices(pose,out,box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ,r,g,b,.23f);
                else LevelRenderer.renderLineBox(pose,out,box,r,g,b,.98f);
            }
            buffers.endBatch(type);
        }
        pose.popPose();
    }
}
