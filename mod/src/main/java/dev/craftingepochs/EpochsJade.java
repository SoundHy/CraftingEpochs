package dev.craftingepochs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

import static dev.craftingepochs.Epochs.*;

/** Optional client integration. Only read already synchronized block states. */
@WailaPlugin
public final class EpochsJade implements IWailaPlugin {
    @Override public void registerClient(IWailaClientRegistration client) {
        var provider = new WorkshopHint();
        client.registerBlockComponent(provider, Machine.class);
        client.registerBlockComponent(provider, CraftStation.class);
        client.registerBlockComponent(provider, SteamRig.class);
        client.registerBlockComponent(provider, Cargo.Station.class);
        client.addBeforeRenderCallback((box, area, graphics, accessor) ->
            inWorkshopScreen() || avoidPins(area.rect, graphics.guiWidth(), graphics.guiHeight(),
                GuideScreen.tracking(), CatalogPanel.tracking()));
    }

    private static boolean inWorkshopScreen() {
        var screen = Minecraft.getInstance().screen;
        return screen instanceof GuideScreen || screen instanceof BenchScreen || screen instanceof CraftScreen
            || screen instanceof TerminalScreen || screen instanceof PlantScreen || screen instanceof FlagScreen;
    }

    // Jade uses scaled GUI coordinates. Respect the player's own position unless it overlaps a pin.
    static boolean avoidPins(Rect2i rect, int width, int height, boolean chapter, boolean materials) {
        if ((!chapter && !materials) || rect.getWidth() <= 0) return false;
        int left = chapter && rect.getY() < 41 ? 142 : 0;
        int right = width - (materials && rect.getY() < CatalogPanel.pinBottom() + 4 ? 157 : 0);
        int w = rect.getWidth();
        if (rect.getX() >= left && rect.getX() + w <= right) return false;
        if (right - left >= w) {
            rect.setX(Math.clamp(rect.getX(), left, right - w));
        } else {
            // Narrow screen with two pins. Use the free space below the short chapter card.
            int y = Math.max(rect.getY(), chapter ? 41 : 0);
            if (right < w || y + rect.getHeight() >= height / 2 - 6) return true;
            rect.setX(Math.clamp(rect.getX(), 0, right - w));
            rect.setY(y);
        }
        return false;
    }

    private static final class WorkshopHint implements IBlockComponentProvider {
        private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ID, "workshop");
        @Override public ResourceLocation getUid() { return UID; }

        @Override public void appendTooltip(ITooltip tip, BlockAccessor a, IPluginConfig config) {
            if (a.isFakeBlock()) return;
            var state = a.getBlockState();
            var block = state.getBlock();
            String status, detail;
            if (block instanceof Machine) {
                boolean running = state.getValue(Machine.MOVING);
                if (state.is(MILL.get())) {
                    status = running ? "加工中" : "待机 · 侧面放料";
                    detail = a.getSide() == state.getValue(Machine.FACE)
                        ? "空手按住右键手摇" : "空手右键查看配方与动力";
                } else if (state.is(DESK.get())) {
                    status = "科技研发与配方查询";
                    detail = "手持模块右键安装";
                } else {
                    boolean water = state.is(WHEEL.get());
                    status = running ? "转动中" : water ? "下方需要流动水" : "迎风面需留空 3 × 2 格";
                    detail = "同高度紧贴一台加工机";
                }
            } else if (block instanceof CraftStation station) {
                status = switch (station.site) {
                    case KETTLE -> CraftStation.heated(a.getLevel(), a.getPosition())
                        ? "营火已点燃" : "锅底需要点燃的营火";
                    case OVEN -> "烘烤 · 需要燃料";
                    case FORGE -> "金属零件与装备";
                    case ASSEMBLY -> "机械装配与钩索升级";
                    default -> station.site.title;
                };
                detail = station.site.kitchen()?"选配方后手动放料，再取成品":"Shift + 点击批量制作";
            } else if (block instanceof SteamRig) {
                int step = state.getValue(SteamRig.STEP);
                var world = a.getLevel();
                var pos = a.getPosition();
                if (step == SteamRig.DONE) status = "试压完成 · 右键取件";
                else if (step == 0 && state.getValue(SteamRig.TESTED)) status = "已试压";
                else if (!SteamRig.hot(world, pos)) status = "下方熔炉需要烧炼";
                else if (!SteamRig.water(world, pos)) status = "侧面需要紧贴水源";
                else status = step == 0 ? "手持铜管右键试压" : "试压剩余 " + (SteamRig.DONE - step) + " 秒";
                detail = "空手潜行右键查看状态";
            } else if (block instanceof Cargo.Station station) {
                status = station.depot ? "主世界团队仓库" : "单向投送至主世界";
                detail = station.depot ? "队员可在此存取" : "仅投送允许的原料";
            } else return;
            tip.add(Component.literal(status));
            if (a.showDetails()) tip.add(Component.literal(detail));
        }
    }
}
