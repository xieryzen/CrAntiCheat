package id.xiero.crac;
import java.util.UUID;
import java.io.File;
import java.nio.file.*;
import id.xiero.crac.CrAntiCheat.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginDescriptionFile;
import java.io.FileInputStream;

public final class CheckTest {
    static void verify(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        System.out.println("PASS "+label);
    }
    public static void main(String[] args) throws Exception {
        var meta = new PluginDescriptionFile(new FileInputStream("resources/plugin.yml"));
        verify(meta.getAuthors().equals(java.util.List.of("Xiero")) &&
            meta.getMain().equals(CrAntiCheat.class.getName()) && meta.getCommands().containsKey("crac"),"plugin.yml");
        var y = new YamlConfiguration();
        y.load(new File("resources/config.yml"));
        int limit=CrAntiCheat.setting(y,"air-ticks",12,200);
        for (var rule : CrAntiCheat.Rule.values())
            CrAntiCheat.Mode.valueOf(y.getString(rule.name().toLowerCase(java.util.Locale.ROOT)).toUpperCase(java.util.Locale.ROOT));
        verify(limit==24 && y.getBoolean("players-only"),"config.yml");
        var modes = new java.util.EnumMap<Rule,Mode>(Rule.class);
        for (Rule r : Rule.values()) modes.put(r, Mode.valueOf(y.getString(r.name().toLowerCase(java.util.Locale.ROOT)).toUpperCase(java.util.Locale.ROOT)));
        verify(modes.values().stream().allMatch(m -> m == Mode.BLOCK),"all default modes block");
        var dir = Files.createTempDirectory("crac-test");
        Path config = dir.resolve("config.yml");
        y.set("config-version",null);
        y.set("combat-hits",6);
        y.set("killaura","alert"); y.set("autoaim","alert");
        modes.put(Rule.KILLAURA, Mode.ALERT); modes.put(Rule.AUTOAIM, Mode.ALERT);
        y.save(config.toFile());
        String old = Files.readString(config);
        Path backup=CrAntiCheat.upgrade(config,y,modes);
        y.load(config.toFile());
        verify(Files.readString(backup).equals(old) && y.getInt("combat-hits")==6,"legacy backup and custom settings");
        verify(y.getString("killaura").equals("block") && y.getString("autoaim").equals("block") && modes.values().stream().allMatch(m -> m==Mode.BLOCK),"legacy combat migration");
        y.set("autoaim","alert");
        verify(CrAntiCheat.upgrade(config,y,modes)==null && y.getString("autoaim").equals("alert"),"one-time migration");
        Files.delete(config); Files.delete(backup); Files.delete(dir);
        y.set("config-version",2);
        y.set("reach",null);
        y.set("max-reach",null);
        y.set("burst-distance",null);
        modes.put(Rule.AUTOAIM,Mode.ALERT);
        var tmp=Files.createTempDirectory("crac-v2-test");
        Path oldFile=tmp.resolve("config.yml");
        y.save(oldFile.toFile());
        Path backup2=CrAntiCheat.upgrade(oldFile,y,modes);
        y.load(oldFile.toFile());
        verify(y.getString("autoaim").equals("alert") && y.getInt("config-version")==3,"v2 keeps customized modes");
        verify(y.getString("reach").equals("block") && y.getDouble("max-reach")==4.5 && y.getDouble("burst-distance")==10,"v2 adds reach and burst defaults");
        Files.delete(oldFile); Files.delete(backup2); Files.delete(tmp);
        modes.put(Rule.AUTOAIM,Mode.BLOCK);
        var event = new org.bukkit.event.Cancellable(){
            boolean cancelled;
            public boolean isCancelled(){return cancelled;}
            public void setCancelled(boolean value){cancelled=value;}
        };
        var c=new Checks();
        verify(!c.burst(1,0,0,6,0,10) && c.burst(2,6,0,11,0,10),"split movement");
        verify(!c.burst(8,11,0,12,0,10),"expired movement");
        c.clearTravel();
        verify(!c.burst(10,0,0,6,0,10) && c.burst(10,6,0,11,0,10),"multiple events in one tick");
        c.clearTravel();
        verify(!c.burst(11,500,500,501,500,10),"post-teleport baseline");
        boolean running=false;
        for(int t=20;t<200;t++) running |= c.burst(t,t*.5,0,(t+1)*.5,0,10);
        verify(!running,"ordinary sprint");
        var box=new org.bukkit.util.BoundingBox(5,0,-1,6,2,1);
        verify(Checks.distance(box,0.5,1,0)==4.5,"reach edge");
        verify(Checks.distance(box,0,1,0)>4.5,"out of reach");
        verify(Checks.distance(box,5.2,1,0)==0,"inside hitbox");
        verify(!c.turns(1,179,0,-179,0),"yaw wrap");
        verify(!c.turns(5,0,0,22,0) && c.turns(6,22,0,46,0),"multi-tick snap");
        verify(!c.turns(10,0,0,22,0) && !c.turns(15,22,0,46,0),"gradual turn");
        boolean oscillating=false;
        for(int i=0;i<24;i++) oscillating |= c.airborne(i%2==0?.12:-.12,24);
        verify(oscillating,"oscillating hover");
        c.land();
        var cycle=new Checks();
        UUID[] ids={UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID()};
        int outcome=0;
        for(int i=0;i<6;i++) outcome=cycle.strike(i,ids[i%3],50,false,100,4);
        verify(outcome==1,"three targets with off-axis hits");
        boolean flag=false;
        for(int i=0;i<23;i++) flag |= c.airborne(0,limit);
        verify(!flag && c.airborne(0,limit),"hover threshold");
        c.land();
        for(int i=0;i<24;i++) flag |= c.airborne(.3,limit);
        verify(flag,"sustained ascent");
        c.land(); flag=false;
        for(int i=0;i<100;i++) flag |= c.airborne(i<7?.25:-.4,limit);
        verify(!flag,"jump and long fall");
        for(int i=0;i<90;i++){ if(i%10==0)c.land(); flag |= c.airborne(.1,limit); }
        verify(!flag,"repeated ground reset");
        verify(!Checks.warp(64,8) && Checks.warp(65,8),"displacement threshold");
        UUID a=UUID.randomUUID(), b=UUID.randomUUID();
        int f=0;
        for(int i=0;i<100;i++) f |= c.strike(i,a,1,false,100,4);
        verify(f==0,"fast normal clicks");
        for(int i=100;i<104;i++) f=c.strike(i,i%2==0?b:a,80,false,100,4);
        verify(f==1,"rapid angled target switches");
        verify(c.strike(210,b,150,false,100,4)==0,"expired window");
        for(int i=211;i<215;i++) f=c.strike(i,a,1,true,100,4);
        verify(f==2,"repeated precise snaps");
        CrAntiCheat.enforce(event,(f&2)!=0 && modes.get(Rule.AUTOAIM)==Mode.BLOCK);
        verify(event.isCancelled(),"cancel autoaim event");
        event.setCancelled(false);
        for(int i=220;i<225;i++) f=c.strike(i,a,140,false,100,4);
        verify(f==1,"repeated rear strikes");
        CrAntiCheat.enforce(event,(f&1)!=0 && modes.get(Rule.KILLAURA)==Mode.BLOCK);
        verify(event.isCancelled(),"cancel killaura event");
    }
}
