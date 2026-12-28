package dev.craftingepochs;

import net.minecraft.client.gui.*;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import static dev.craftingepochs.BenchScreen.*;

final class ServicePanel {
    static boolean repair(GuiGraphics g,Font f,ItemStack stack,Inventory bag,int known){
        var q=FieldTools.quote(stack,bag,known);
        g.drawString(f,"放入受损工具、武器或护具",12,31,GOLD,false);
        if(q.cost()==null){
            g.drawString(f,q.info(),49,56,PAPER,false);
        }else{
            int max=stack.getMaxDamage(),left=max-stack.getDamageValue();
            g.drawString(f,f.plainSubstrByWidth(stack.getHoverName().getString(),219),49,48,PAPER,false);
            g.drawString(f,"耐久 "+left+" / "+max+"  →  "+max+" / "+max,49,62,MINT,false);
            g.fill(49,75,271,78,0xff102325);
            g.fill(49,75,49+(int)(222L*left/max),78,0xff67bea4);
            var cost=q.cost();
            g.renderItem(new ItemStack(cost.item()),23,87);
            g.drawString(f,"修满需 "+cost.label()+" × "+cost.count()+"   背包有 "+cost.have(bag),49,91,q.ok()?MINT:0xffff9888,false);
        }
        g.drawString(f,"保留原有名称、附魔和属性",49,106,PAPER,false);
        return q.ok();
    }
}
