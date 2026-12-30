package dev.craftingepochs;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import static dev.craftingepochs.BenchScreen.*;

final class FlagScreen extends Screen {
    private final FieldNetwork.Edit initial;
    private int left,top,color,shape;
    private boolean shared;
    private EditBox name;
    static void open(FieldNetwork.Edit value){
        var mc=Minecraft.getInstance();
        if(mc.screen==null && mc.player!=null)mc.setScreen(new FlagScreen(value));
    }
    FlagScreen(FieldNetwork.Edit value){
        super(Component.literal("设置路标旗帜"));
        initial=value;color=value.color();shape=value.shape();shared=value.shared();
    }
    @Override protected void init(){
        left=(width-232)/2;top=(height-180)/2;
        String current=name==null?initial.name():name.getValue();
        name=addRenderableWidget(new EditBox(font,left+14,top+30,204,17,Component.literal("旗帜名称")));
        name.setMaxLength(20);name.setValue(current);name.setHint(Component.literal("旗帜名称（最多 20 字）"));
        setInitialFocus(name);
    }
    private void option(GuiGraphics g,int x,int y,int w,String value,boolean selected){
        g.fill(left+x,top+y,left+x+w,top+y+18,selected?GOLD:0xff142829);
        center(g,font,value,left+x+w/2,top+y+5,selected?INK:PAPER);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float dt){
        g.fill(left,top,left+232,top+180,0xff986139);
        g.fill(left+2,top+2,left+230,top+178,INK);
        g.drawString(font,"设置路标旗帜",left+14,top+11,GOLD,false);
        TrailMap.glyph(g,left+207,top+15,shape,TrailAtlas.COLORS[color]);
        option(g,14,55,99,"仅自己",!shared);option(g,118,55,100,"当前团队",shared);
        for(int i=0;i<8;i++){
            int x=left+14+i*26;
            g.fill(x,top+83,x+21,top+99,TrailAtlas.COLORS[i]);
            if(i==color)g.renderOutline(x-2,top+81,25,20,0xffffffff);
        }
        for(int i=0;i<4;i++)option(g,14+i*52,109,48,TrailAtlas.SHAPES[i],shape==i);
        option(g,14,145,99,"取消",false);option(g,118,145,100,"保存",true);
        name.render(g,mx,my,dt);
    }
    @Override public boolean mouseClicked(double mx,double my,int b){
        int x=(int)mx-left,y=(int)my-top;
        if(b!=0||x<14||x>=218)return super.mouseClicked(mx,my,b);
        if(y>=55&&y<73)shared=x>=118;
        else if(y>=81&&y<101)color=(x-14)/26;
        else if(y>=109&&y<127)shape=(x-14)/52;
        else if(y>=145&&y<163){
            if(x>=118)PacketDistributor.sendToServer(new FieldNetwork.Edit(initial.pos(),name.getValue(),color,shape,shared,initial.menu()));
            onClose();
        }else return super.mouseClicked(mx,my,b);
        return true;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft.screen==this)minecraft.popGuiLayer();}
}
