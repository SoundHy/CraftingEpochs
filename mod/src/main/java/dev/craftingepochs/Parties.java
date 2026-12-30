package dev.craftingepochs;

import java.util.*;
import net.minecraft.nbt.*;

/** Each player retains their own archive. Active membership redirects lookups, never copies records. */
final class Parties {
    private final Map<UUID,UUID> leaders=new HashMap<>();
    private final Map<UUID,String> names=new HashMap<>();
    private final Map<UUID,Integer> revisions=new HashMap<>();
    private final Runnable dirty;
    private long changes;
    long changes(){return changes;}
    private record Pair(UUID host,UUID guest){}
    private record Offer(UUID sender,long expiry){}
    private final Map<Pair,Offer> pending=new HashMap<>();
    Parties(Runnable dirty){this.dirty=dirty;}

    UUID leader(UUID player){return leaders.getOrDefault(player,player);}
    boolean owns(UUID player){return !leaders.containsKey(player);}
    boolean solo(UUID player){return owns(player) && !leaders.containsValue(player);}
    String name(UUID player){return names.getOrDefault(player,player.toString().substring(0,8));}
    int revision(UUID player){return revisions.getOrDefault(player,0);}
    Set<UUID> roster(UUID player){
        UUID host=leader(player);
        Set<UUID> result=new HashSet<>();
        result.add(host);
        leaders.forEach((member,id)->{if(host.equals(id)) result.add(member);});
        return result;
    }

    // Offers last one minute of simulation time. A request and an invitation are distinct.
    boolean offer(UUID sender,UUID host,UUID guest,long now){
        if(host.equals(guest)||!owns(host)||!solo(guest)||(!sender.equals(host)&&!sender.equals(guest)))return false;
        pending.values().removeIf(o->now>=o.expiry);
        return pending.putIfAbsent(new Pair(host,guest),new Offer(sender,now+1200))==null;
    }
    boolean incoming(UUID viewer,UUID host,UUID guest,long now){
        Offer o=pending.get(new Pair(host,guest));
        return o!=null && now<o.expiry && !o.sender.equals(viewer) && (host.equals(viewer)||guest.equals(viewer));
    }
    boolean accept(UUID viewer,UUID host,String hostName,UUID guest,String guestName,long now){
        if(!incoming(viewer,host,guest,now)||!owns(host)||!solo(guest))return false;
        names.put(host,hostName);
        names.put(guest,guestName);
        leaders.put(guest,host);
        changed(guest);
        return true;
    }
    boolean remove(UUID actor,UUID member){
        UUID host=leaders.get(member);
        if(host==null||(!actor.equals(member)&&!actor.equals(host)))return false;
        leaders.remove(member);
        changed(member);
        return true;
    }
    private void changed(UUID member){
        pending.keySet().removeIf(k->member.equals(k.host)||member.equals(k.guest));
        changes++;
        revisions.merge(member,1,Integer::sum);
        dirty.run();
    }
    ListTag save(){
        ListTag list=new ListTag();
        leaders.forEach((member,host)->{
            CompoundTag row=new CompoundTag();
            row.putUUID("member",member);
            row.putUUID("host",host);
            row.putString("hostName",name(host));
            row.putString("memberName",name(member));
            list.add(row);
        });
        return list;
    }
    void load(ListTag list){
        for(Tag raw:list){
            CompoundTag row=(CompoundTag)raw;
            UUID member=row.getUUID("member"),host=row.getUUID("host");
            if(member.equals(host)||!owns(host)||!solo(member))
                throw new IllegalArgumentException("Inconsistent research team membership");
            leaders.put(member,host);
            names.put(member,row.getString("memberName"));
            names.put(host,row.getString("hostName"));
        }
    }
}
