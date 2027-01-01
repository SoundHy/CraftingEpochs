package dev.craftingepochs;

import java.util.*;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.*;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.*;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ItemLike;

import static dev.craftingepochs.Epochs.*;
import static dev.craftingepochs.Plans.*;

/** Client only. The index is public knowledge, actual production still uses the team's server checks. */
@JeiPlugin
public final class EpochsJei implements IModPlugin {
    @Override public ResourceLocation getPluginUid(){
        return ResourceLocation.fromNamespaceAndPath(ID,"workshop");
    }

    record Entry(Product plan,boolean optimized){
        int flags(){return optimized ? 1<<OPTIMIZE : 0;}
        String requirement(){
            if(optimized)return "工具优化 · 节材方案";
            if(plan.tech()<0)return "标准用料";
            if(plan.result()==HONEY_LOAF)return "远行炊事 + 蜂蜜烤饼食谱";
            if(plan.result()==STEW)return "远行炊事 + 陶瓷工艺";
            return "科技 · "+TECH[plan.tech()];
        }
        String hint(){
            if(plan.result()==RATED)return "下方熔炉燃烧，侧面水源 · 10 秒";
            if(plan.result()==PRECISION)return "水车或风车直驱，手摇无效";
            if(plan.site()==WorkSite.MILLING)return "手摇或直驱 · 回澜轮耗时减半";
            if(plan.site()==WorkSite.KETTLE)return "手动放料 · 锅底需点燃营火";
            if(plan.result()==HONEY_LOAF)return "手动放料 · 返还玻璃瓶 ×1";
            if(plan.site()==WorkSite.OVEN)return "手动放料 · 右槽放煤或木炭";
            if(plan.smithing())return optimized?"仅留一把原工具，保留模板":"仅留一把原工具，消耗模板";
            if(optimized && plan.result()==Items.FLINT_AND_STEEL)return "保留燧石";
            return plan.use();
        }
    }

    private static final RecipeType<Entry> PRESSURE=RecipeType.create(ID,"pressure",Entry.class);
    private static RecipeType<Entry> type(WorkSite site){
        return RecipeType.create(ID,site.name().toLowerCase(Locale.ROOT),Entry.class);
    }
    private static ItemLike station(WorkSite site){
        return switch(site){
            case RESEARCH -> DESK;
            case ASSEMBLY -> ASSEMBLY_BLOCK;
            case FORGE -> FORGE_BLOCK;
            case KETTLE -> KETTLE_BLOCK;
            case OVEN -> OVEN_BLOCK;
            case MILLING -> MILL;
        };
    }
    @Override public void registerCategories(IRecipeCategoryRegistration reg){
        var helper=reg.getJeiHelpers().getGuiHelper();
        for(var site:WorkSite.values())
            reg.addRecipeCategories(new Page(type(site),site.title,station(site),helper));
        reg.addRecipeCategories(new Page(PRESSURE,"试验锅炉",RIG,helper));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration reg){
        for(var site:WorkSite.values())reg.addRecipeCatalysts(type(site),station(site));
        reg.addRecipeCatalysts(PRESSURE,RIG);
    }
    @Override public void registerRecipes(IRecipeRegistration reg){
        for(var site:WorkSite.values()){
            var entries=new ArrayList<Entry>();
            for(var p:MAKE)if(p.site()==site){
                entries.add(new Entry(p,false));
                if(p.discount()!=null)entries.add(new Entry(p,true));
            }
            reg.addRecipes(type(site),entries);
        }
        reg.addIngredientInfo(RELIC,Component.literal("旧泵站首通奖励。放入背包，在加工机面板安装，耗时减半。可卸下，不能复制。"));
        reg.addIngredientInfo(DRAWING,Component.literal("村庄宝箱可找到工艺图纸。录入后学会机械加工，掌握水力或风力即可装配精密坯件。"));
        // Pressure testing is a world interaction, not a catalogue craft.
        var pipeTest=new Product(Category.MATERIAL,STEAM,"耐压铜管",RATED,1,pipe(1));
        reg.addRecipes(PRESSURE,List.of(new Entry(pipeTest,false)));
    }

    private static final class Page implements IRecipeCategory<Entry>{
        private final RecipeType<Entry> type;
        private final Component title;
        private final IDrawable icon,arrow;
        Page(RecipeType<Entry> type,String title,ItemLike station,IGuiHelper helper){
            this.type=type;
            this.title=Component.literal(title);
            icon=helper.createDrawableItemLike(station);
            arrow=helper.getRecipeArrow();
        }
        @Override public RecipeType<Entry> getRecipeType(){return type;}
        @Override public Component getTitle(){return title;}
        @Override public IDrawable getIcon(){return icon;}
        @Override public int getWidth(){return 166;}
        @Override public int getHeight(){return 56;}
        @Override public void setRecipe(IRecipeLayoutBuilder b,Entry e,IFocusGroup focuses){
            var p=e.plan();
            int x=6;
            for(var cost:p.costs(e.flags())){
                var slot=b.addSlot(p.retained(cost,e.flags())?RecipeIngredientRole.CATALYST:RecipeIngredientRole.INPUT,x,18)
                    .setStandardSlotBackground();
                if(cost.tag()==null)slot.addItemStack(new ItemStack(cost.item(),cost.count()));
                else BuiltInRegistries.ITEM.getTagOrEmpty(cost.tag()).forEach(holder ->
                    slot.addItemStack(new ItemStack(holder.value(),cost.count())));
                x+=21;
            }
            b.addOutputSlot(139,18).setStandardSlotBackground().addItemStack(new ItemStack(p.result(),p.count()));
        }
        @Override public void draw(Entry e,IRecipeSlotsView slots,GuiGraphics g,double mx,double my){
            var font=Minecraft.getInstance().font;
            g.drawString(font,e.requirement(),4,2,0xff284855,false);
            arrow.draw(g,100,18);
            g.drawString(font,e.hint(),4,41,0xff49382b,false);
        }
    }

    @Override public void registerGuiHandlers(IGuiHandlerRegistration reg){
        bind(reg,BenchScreen.class,BenchScreen::lookup);
        bind(reg,CraftScreen.class,CraftScreen::lookup);
        bind(reg,TerminalScreen.class,TerminalScreen::lookup);
    }
    private interface Lookup<T>{ItemStack at(T screen,int x,int y);}
    private static <T extends AbstractContainerScreen<?>> void bind(IGuiHandlerRegistration reg,
            Class<T> cls,Lookup<T> lookup){
        reg.addGuiContainerHandler(cls,new IGuiContainerHandler<T>(){
            @Override public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory factory,T screen,double mx,double my){
                int x=(int)mx,y=(int)my;
                var item=lookup.at(screen,x-screen.getGuiLeft(),y-screen.getGuiTop());
                return item.isEmpty()?Optional.empty():factory.createBuilder(item).buildWithArea(x,y,1,1);
            }
        });
    }
}
