package dev.craftingepochs;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;

/** Local view state only. Never save stacks, permissions or pending confirmations. */
final class PageMemory {
    private static final Properties pages=new Properties();
    private static Path file;
    private static boolean changed;
    private static void load(){
        var mc=Minecraft.getInstance();
        if(mc.player==null)return;
        Path next=mc.gameDirectory.toPath().resolve("craftingepochs-pages-"+mc.player.getUUID()+".properties");
        if(next.equals(file))return;
        flush();file=next;pages.clear();
        if(Files.exists(file))try(var in=Files.newInputStream(file)){pages.load(in);}
        catch(java.io.IOException|IllegalArgumentException bad){pages.clear();}
    }
    static void flush(){
        if(file==null||!changed)return;
        try(var out=Files.newOutputStream(file)){pages.store(out,"Crafting Epochs");changed=false;}
        catch(java.io.IOException ignored){}
    }
    static void put(String k,int v){load();if(file!=null && !Integer.toString(v).equals(pages.setProperty(k,Integer.toString(v))))changed=true;}
    static int get(String k,int fallback,int min,int max){
        load();
        try{return Math.clamp(Integer.parseInt(pages.getProperty(k)),min,max);}
        catch(NumberFormatException bad){return fallback;}
    }
}
