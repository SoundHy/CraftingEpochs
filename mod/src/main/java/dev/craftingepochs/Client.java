package dev.craftingepochs;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import static dev.craftingepochs.Epochs.*;

@EventBusSubscriber(modid=Epochs.ID, value=Dist.CLIENT)
public final class Client implements BlockEntityRenderer<Workshop> {
    static final ModelResourceLocation ROTOR = model("rotor"), CRANK = model("crank"), SAILS = model("sails");
    static ModelResourceLocation model(String id) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ID,"block/"+id));
    }
    @SubscribeEvent public static void guide(RegisterGuiLayersEvent event){
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(ID,"guide"),(g,delta)->GuideScreen.hud(g));
    }
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(WorkshopInput.PACK);e.register(WorkshopInput.MAP);}
    @SubscribeEvent public static void menus(RegisterMenuScreensEvent e){ e.register(CRAFT_MENU.get(),CraftScreen::new);e.register(PACK_MENU.get(),net.minecraft.client.gui.screens.inventory.ContainerScreen::new);e.register(MENU.get(), BenchScreen::new);e.register(PORTABLE.get(),TerminalScreen::new);e.register(PLANT.get(),PlantScreen::new); }
    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e){e.register(ROTOR);e.register(CRANK);e.register(SAILS);}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){
        e.registerBlockEntityRenderer(TYPE.get(), context -> new Client());
    }

    @Override public void render(Workshop w,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var state=w.getBlockState();
        if(state.is(DESK.get()))return;
        var mc=Minecraft.getInstance();
        var moving=mc.getModelManager().getModel(state.is(WHEEL.get())?ROTOR:state.is(WIND.get())?SAILS:CRANK);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        float yaw=switch(state.getValue(Machine.FACE)){
            case EAST -> -90;
            case WEST -> 90;
            case SOUTH -> 180;
            default -> 0;
        };
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(w.angle+(state.getValue(Machine.MOVING)?partial*w.speed():0)));
        pose.translate(-.5,-.5,-.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.solidBlockSheet()),
            state,moving,1,1,1,light,overlay);
        pose.popPose();
    }
}
