package id.xiero.crac;

import org.bukkit.configuration.file.YamlConfiguration;
import java.util.Locale;
import static id.xiero.crac.CrAntiCheat.*;

final class Freeze {
    static final class Policy {
        final boolean enabled,kick;
        final int threshold,interval,repeat,window;
        private final int[] seconds=new int[Rule.values().length];
        static void defaults(YamlConfiguration y) {
            put(y,"enabled",true);
            put(y,"kick",true);
            put(y,"attempts",6);
            put(y,"interval-ticks",6);
            put(y,"repeat-seconds",10);
            put(y,"repeat-window-seconds",60);
            for(Rule r:Rule.values())put(y,r.name().toLowerCase(Locale.ROOT),r==Rule.KILLAURA||r==Rule.AUTOAIM?5:3);
        }
        private static void put(YamlConfiguration y,String k,Object v){
            if(!y.contains("freeze."+k))y.set("freeze."+k,v);
        }
        Policy(YamlConfiguration y){
            defaults(y);
            if(!y.isBoolean("freeze.enabled")||!y.isBoolean("freeze.kick"))
                throw new IllegalArgumentException("freeze.enabled / freeze.kick");
            enabled=y.getBoolean("freeze.enabled");kick=y.getBoolean("freeze.kick");
            threshold=setting(y,"freeze.attempts",3,50);
            interval=setting(y,"freeze.interval-ticks",3,40);
            repeat=setting(y,"freeze.repeat-seconds",1,60);
            window=setting(y,"freeze.repeat-window-seconds",1,600);
            for(Rule r:Rule.values())seconds[r.ordinal()]=setting(y,"freeze."+r.name().toLowerCase(Locale.ROOT),1,60);
        }
    }
    long end, last=-100000, next;
    int attempts;
    boolean pending;
    Rule cause;
    boolean active(long tick){return tick<end;}
    int start(long tick, Rule r, Mode mode,Policy policy){
        if(!policy.enabled || mode!=Mode.BLOCK || active(tick))return 0;
        int duration=policy.seconds[r.ordinal()];
        if(tick-last<=20L*policy.window)duration=Math.max(duration,policy.repeat);
        last=tick;cause=r;end=tick+20L*duration;
        attempts=0;pending=false;next=tick+10;
        return duration;
    }
    void quiet(long tick,int length){
        next=Math.max(next,tick+length);attempts=0;pending=false;
    }
    void release(){end=0;attempts=0;pending=false;}
    boolean attempt(long tick,double dx,double dy,double dz,boolean safeToCount,Policy policy){
        if(!active(tick)||!policy.kick||pending||tick<next||!safeToCount)return false;
        if(dx*dx+dz*dz<.0064 && dy<.15)return false;
        next=tick+policy.interval;
        pending=++attempts>=policy.threshold;
        return pending;
    }
}
