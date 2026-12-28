package dev.craftingepochs;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import static dev.craftingepochs.BenchScreen.*;

/** North-up field chart. Sample only chunks already available to the client. */
final class TrailMap {
    private static final int X=10,Y=28,SIZE=128,CX=X+64,CY=Y+64;
    private final int[] terrain=new int[32*32];
    private BlockPos sampled;
    private int scale;
    private long nextUpdate;
    int selected,zoom;
    private final TrailAtlas.Chart chart;
    TrailMap(TrailAtlas.Chart chart){this.chart=chart;}

    private void update(ClientLevel level,BlockPos origin,int radius){
        if(radius==scale && origin.equals(sampled) && level.getGameTime()<nextUpdate)return;
        sampled=origin;
        scale=radius;
        nextUpdate=level.getGameTime()+40;
        int step=radius/16;
        for(int i=0;i<terrain.length;i++){
            int x=origin.getX()+(i%32-16)*step+step/2;
            int z=origin.getZ()+(i/32-16)*step+step/2;
            terrain[i]=0xff142829;
            if(level.dimensionType().hasCeiling())continue;
            var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
            if(chunk==null)continue;
            int y=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x&15,z&15);
            if(y<level.getMinBuildHeight())continue;
            BlockPos top=new BlockPos(x,y,z);
            MapColor color=chunk.getBlockState(top).getMapColor(level,top);
            if(color!=MapColor.NONE)terrain[i]=0xff000000|((color.col&0xfefefe)>>1)+0x0a1715;
        }
    }
    private static int shift(int delta,int radius){
        return Math.clamp(Math.round(delta*64.0/radius),-58,58);
    }
    static String dimension(Level level){
        if(level.dimension()==Level.OVERWORLD)return "主世界";
        if(level.dimension()==Expedition.VALLEY)return "蒸汽河谷";
        if(level.dimension()==Level.NETHER)return "下界";
        if(level.dimension()==Level.END)return "末地";
        return level.dimension().location().getPath();
    }
    private static void symbol(GuiGraphics g,int x,int y,TrailAtlas.Pin pin,boolean chosen){
        if(chosen)g.renderOutline(x-5,y-5,11,11,0xfffff7df);
        int color=pin.torch()?0xffff9d42:pin.mine()?MINT:0xff8acfff;
        g.fill(x-3,y-4,x+4,y+5,0xff142829);
        if(pin.torch()){
            g.fill(x-1,y-3,x+2,y+1,color);
            g.fill(x,y+1,x+1,y+4,PAPER);
        }else{
            g.fill(x-2,y-3,x-1,y+4,PAPER);
            g.fill(x-1,y-3,x+3,y,color);
        }
    }
    void draw(GuiGraphics g,Font font,ClientLevel level,BlockPos origin,float yaw){
        var pins=chart.pins();
        TrailAtlas.Pin focus=pins.isEmpty()?null:pins.get(selected);
        int radius=64<<zoom;
        if(focus!=null){
            int d=Math.max(Math.abs(focus.pos().getX()-origin.getX()),Math.abs(focus.pos().getZ()-origin.getZ()));
            while(radius<d)radius*=2;
        }
        update(level,origin,radius);
        g.drawString(font,font.plainSubstrByWidth(dimension(level)+" · 北向上",112),10,10,GOLD,false);
        g.drawString(font,font.plainSubstrByWidth("半径 "+radius+" 格",99),145,10,MINT,false);
        g.renderOutline(X-1,Y-1,SIZE+2,SIZE+2,0xffae905f);
        for(int i=0;i<terrain.length;i++){
            int x=X+i%32*4,y=Y+i/32*4;
            g.fill(x,y,x+4,y+4,terrain[i]);
        }
        for(int n=16;n<SIZE;n+=16){
            g.fill(X+n,Y,X+n+1,Y+SIZE,0x337fc5a9);
            g.fill(X,Y+n,X+SIZE,Y+n+1,0x337fc5a9);
        }
        g.drawString(font,"北",CX-4,Y+3,PAPER,true);
        for(int i=pins.size()-1;i>=-1 && focus!=null;i--){
            if(i==selected)continue;
            var pin=i==-1?focus:pins.get(i);
            int dx=pin.pos().getX()-origin.getX(),dz=pin.pos().getZ()-origin.getZ();
            if(Math.abs(dx)<=radius && Math.abs(dz)<=radius)
                symbol(g,CX+shift(dx,radius),CY+shift(dz,radius),pin,i==-1);
        }
        // The white dot is the viewer. The gold tick shows their facing direction.
        double a=Math.toRadians(yaw);
        int fx=CX-(int)Math.round(Math.sin(a)*5),fy=CY+(int)Math.round(Math.cos(a)*5);
        g.fill(CX-1,CY-1,CX+2,CY+2,0xffffffff);
        g.fill(fx-1,fy-1,fx+2,fy+2,GOLD);
        if(focus==null){
            g.drawString(font,"暂无路标",150,55,MINT,false);
            g.drawString(font,"木材加工后",150,78,PAPER,false);
            g.drawString(font,"研究野外测绘",150,92,PAPER,false);
            g.drawString(font,"放置路标旗帜或信号火把，在这里定位。",10,164,PAPER,false);
            g.drawString(font,"可用铁砧命名 · 空手右键切换共享",10,180,MINT,false);
            return;
        }
        BlockPos p=focus.pos();
        String distance=Math.round(Math.hypot(p.getX()-origin.getX(),p.getZ()-origin.getZ()))+" 格";
        String left=focus.torch()?"余 "+Mth.ceil(Math.max(0,focus.end()-level.getGameTime())/20.0)+" 秒":"常驻";
        String who=focus.mine()?(focus.shared()?"已共享":"个人"):"队友";
        String label=who+" · "+left+" · "+distance;
        g.drawString(font,font.plainSubstrByWidth(label,226),10,164,PAPER,false);
        g.drawString(font,"X "+p.getX()+"   Y "+p.getY()+"   Z "+p.getZ(),10,180,MINT,false);
    }
}
