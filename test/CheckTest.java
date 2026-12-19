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
    static byte[] fixture(String name,String v)throws Exception{
        var out=new java.io.ByteArrayOutputStream();
        try(var jar=new java.util.jar.JarOutputStream(out)){
            jar.putNextEntry(new java.util.jar.JarEntry("plugin.yml"));
            jar.write(("name: "+name+"\nmain: "+Updates.MAIN+"\nversion: '"+v+"'\nauthor: Xiero\n").getBytes());
            jar.putNextEntry(new java.util.jar.JarEntry("id/xiero/crac/CrAntiCheat.class"));
            try(var cls=CrAntiCheat.class.getResourceAsStream("CrAntiCheat.class")){cls.transferTo(jar);}
        }
        return out.toByteArray();
    }
    static void updater()throws Exception{
        var y=new YamlConfiguration();
        verify(Updates.Options.parse(y,"1.2.0-beta.3").beta()&&!Updates.Options.parse(y,"1.2.0").beta(),"channel auto");
        verify(java.util.Arrays.compare(Updates.version("1.2.0-beta.10"),Updates.version("1.2.0-beta.9"))>0,"numeric beta order");
        verify(Updates.select("[{\"tag_name\":\"v2.0.0-beta.1\",\"draft\":false,\"prerelease\":true}]","1.2.0",false)==null,"stable skips beta");
        verify(!Updates.allowed(java.net.URI.create("https://github.com.example.com"))&&!Updates.allowed(java.net.URI.create("http://github.com")),"redirect restrictions");
        Path dir=Files.createTempDirectory("crac-test").toRealPath();
        try{
            Path data=Files.createDirectory(dir.resolve("CrAntiCheat")),folder=dir.resolve("update"),original=dir.resolve("custom.jar");
            Files.write(original,fixture("CrAntiCheat","1.1.0"));
            Files.writeString(data.resolve("config.yml"),"fly: block");
            Files.writeString(data.resolve("moderation.yml"),"test: true");
            for(String name:new String[]{"Other","CrAntiCheat"}){
                byte[] bytes=fixture(name,"1.2.0");
                String hash=Updates.sha(bytes), file="CrAntiCheat-1.2.0.jar";
                byte[] sums=(hash+"  "+file+"\n").getBytes();
                var r=new Updates.Release("1.2.0",new Updates.Asset(file,"",hash,bytes.length),new Updates.Asset("SHA256SUMS.txt","",Updates.sha(sums),sums.length));
                if(name.equals("Other")){
                    try{Updates.stage(dir,data,folder,"1.1.0",r,bytes,sums);throw new AssertionError();}
                    catch(java.io.IOException e){verify(!Files.exists(folder.resolve("custom.jar")),"reject wrong plugin");}
                    continue;
                }
                bytes[0]^=1;
                try{Updates.stage(dir,data,folder,"1.1.0",r,bytes,sums);throw new AssertionError();}
                catch(java.io.IOException e){verify(!Files.exists(data.resolve("backups")),"reject damaged jar before backup");}
                bytes[0]^=1;
                Path dest=Updates.stage(dir,data,folder,"1.1.0",r,bytes,sums);
                verify(Updates.identity(original).equals("1.1.0")&&Updates.identity(dest).equals("1.2.0")&&dest.equals(folder.resolve("custom.jar")),"restart staging preserves original");
                try(var list=Files.list(data.resolve("backups"))){
                    Path backup=list.findFirst().orElseThrow();
                    for(Path src:java.util.List.of(original,data.resolve("config.yml"),data.resolve("moderation.yml")))
                        verify(Files.mismatch(src,backup.resolve(src.getFileName()))==-1,"backup "+src.getFileName());
                }
                try{Updates.stage(dir,data,folder,"1.1.0",r,bytes,sums);throw new AssertionError();}
                catch(java.io.IOException e){verify(Updates.sha(Files.readAllBytes(dest)).equals(hash),"pending conflict preserved");}
            }
        }finally{
            try(var walk=Files.walk(dir)){for(Path p:walk.sorted(java.util.Comparator.reverseOrder()).toList())Files.delete(p);}
        }
        var c=new Checks();UUID id=UUID.randomUUID();
        for(int i=0;i<10;i++)if(c.tracking(i*5,id,0,0,0,100,4))throw new AssertionError();
        verify(!c.tracking(50,id,0,5,0,100,4),"stationary precision ignored");
        c.tracking(55,id,0,10,0,100,4);c.tracking(60,id,0,15,0,100,4);
        verify(c.tracking(65,id,0,20,0,100,4),"repeated precise tracking");
        verify(!c.tracking(70,UUID.randomUUID(),0,25,0,100,4),"target change resets tracking");
    }
    public static void main(String[] args) throws Exception {
        updater();
        var meta = new PluginDescriptionFile(new FileInputStream("resources/plugin.yml"));
        verify(meta.getAuthors().equals(java.util.List.of("Xiero")) &&
            meta.getMain().equals(CrAntiCheat.class.getName()) && meta.getCommands().containsKey("crac"),"plugin.yml");
        verify(meta.getDepend().isEmpty() && meta.getSoftDepend().equals(java.util.List.of("MCPets")),"optional MCPets dependency");
        verify(meta.getPermissions().stream().anyMatch(v->v.getName().equals("cranticheat.moderate")),"moderation permission");
        var gate=new Guard();
        UUID user=UUID.randomUUID();
        for(int i=0;i<5;i++) if(!gate.admit("A",user,0))throw new AssertionError();
        verify(!gate.admit("A",user,1),"reconnect rate");
        verify(gate.admit("A",user,30000),"reconnect expiration");
        gate=new Guard();
        for(int i=0;i<12;i++)if(!gate.admit("shared",UUID.randomUUID(),0))throw new AssertionError();
        verify(!gate.admit("shared",UUID.randomUUID(),1),"address flood");
        verify(gate.admit("other",UUID.randomUUID(),1),"independent address");
        gate=new Guard();
        for(int i=0;i<80;i++)if(!gate.admit("ip"+i,UUID.randomUUID(),0))throw new AssertionError();
        verify(!gate.admit("extra",UUID.randomUUID(),1),"global threshold");
        verify(gate.admit("extra",UUID.randomUUID(),5001),"global window expiration");
        verify(Guard.until("30m",30)==1800030 && Guard.until("1d",0)==86400000,"temporary ban duration");
        for(String value:java.util.List.of("0m","366d","-3s","12x")){
            boolean invalid=false;try{Guard.until(value,0);}catch(IllegalArgumentException ex){invalid=true;}
            verify(invalid,"invalid duration "+value);
        }
        var cycleTest=new StaffSpectator.Cycle();
        var rng=new java.util.Random(5);
        var pool=java.util.List.of(UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID());
        var unique=new java.util.HashSet<UUID>();
        for(int i=0;i<3;i++){var pick=cycleTest.pick(pool,rng);unique.add(pick);cycleTest.record(pick);}
        verify(unique.size()==3,"spectator next visits distinct players");
        verify(cycleTest.pick(java.util.List.of(),rng)==null,"empty spectator pool");
        var y = new YamlConfiguration();
        y.load(new File("resources/config.yml"));
        int limit=CrAntiCheat.setting(y,"air-ticks",12,200);
        for (var rule : CrAntiCheat.Rule.values())
            CrAntiCheat.Mode.valueOf(y.getString(rule.name().toLowerCase(java.util.Locale.ROOT)).toUpperCase(java.util.Locale.ROOT));
        verify(limit==24 && y.getBoolean("players-only") && !y.getBoolean("autoaim-players-only"),"config.yml");
        var modes = new java.util.EnumMap<Rule,Mode>(Rule.class);
        for (Rule r : Rule.values()) modes.put(r, Mode.valueOf(y.getString(r.name().toLowerCase(java.util.Locale.ROOT)).toUpperCase(java.util.Locale.ROOT)));
        verify(modes.values().stream().allMatch(m -> m == Mode.BLOCK),"all default modes block");
        var policy=new Freeze.Policy(y);
        var hold=new Freeze();
        verify(hold.start(0,Rule.FLY,Mode.ALERT,policy)==0 && hold.start(0,Rule.FLY,Mode.OFF,policy)==0,"alert and off never freeze");
        verify(hold.start(0,Rule.FLY,Mode.BLOCK,policy)==3 && hold.active(59) && !hold.active(60),"fly duration");
        verify(hold.start(1,Rule.REACH,Mode.BLOCK,policy)==0 && hold.end==60,"overlap cannot extend hold");
        verify(!hold.attempt(9,1,0,0,true,policy)&&hold.attempts==0,"settle delay");
        for(int i=10;i<20;i++){
            hold.attempt(i,0,0,0,true,policy);hold.attempt(i,0,-.5,0,true,policy);hold.attempt(i,.01,0,0,true,policy);
        }
        verify(hold.attempts==0,"rotation fall and jitter ignored");
        for(int i=0;i<100;i++)hold.attempt(20,.15,0,0,true,policy);
        verify(hold.attempts==1,"same tick flood counts once");
        for(int t=26;t<=44;t+=6)hold.attempt(t,.15,0,0,true,policy);
        verify(!hold.pending && hold.attempts==5,"no early kick");
        verify(hold.attempt(50,0,.4,0,true,policy)&&hold.pending,"kick after six spaced attempts");
        hold.quiet(51,14);
        verify(!hold.pending && hold.attempts==0,"velocity clears pending kick");
        verify(hold.start(70,Rule.REACH,Mode.BLOCK,policy)==10,"repeat penalty");
        verify(!hold.attempt(100,2,0,0,false,policy)&&hold.attempts==0,"lag or grace");
        hold.release();
        verify(!hold.active(101) && !hold.attempt(102,1,0,0,true,policy),"manual release");
        verify(hold.start(1400,Rule.AUTOAIM,Mode.BLOCK,policy)==5,"expired repeat window");
        verify(new Freeze().start(0,Rule.KILLAURA,Mode.BLOCK,policy)==5,"aura hold");
        verify(new Freeze().start(0,Rule.TELEPORT,Mode.BLOCK,policy)==3,"teleport hold");
        var custom=new YamlConfiguration();custom.set("freeze.kick",false);var soft=new Freeze.Policy(custom);
        for(int t=1410;t<1499;t++)hold.attempt(t,1,1,0,true,soft);
        verify(!hold.pending && hold.attempts==0,"freeze without kick");
        custom.set("freeze.enabled",false);
        verify(new Freeze().start(0,Rule.FLY,Mode.BLOCK,new Freeze.Policy(custom))==0,"freeze disabled");
        custom.set("freeze.attempts",1);
        boolean bad=false;
        try{new Freeze.Policy(custom);}catch(IllegalArgumentException ex){bad=true;}
        verify(bad,"reject single-packet kick");
        var dir = Files.createTempDirectory("crac-test");
        Path config = dir.resolve("config.yml");
        y.set("config-version",3);
        y.set("freeze",null);
        y.save(config.toFile());
        var previous=CrAntiCheat.upgrade(config,y,modes);
        y.load(config.toFile());
        verify(y.getInt("freeze.attempts")==6 && y.getInt("config-version")==5 && !Files.readString(previous).contains("freeze:"),"v3 migration with backup");
        Files.delete(previous);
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
        verify(y.getString("autoaim").equals("alert") && y.getInt("config-version")==5,"v2 keeps customized modes");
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
        var quickAim=new Checks();
        int quick=0;
        for(int i=0;i<3;i++) quick=quickAim.strike(i,a,.2,true,100,4);
        verify(quick==2,"three precise snaps");
        CrAntiCheat.enforce(event,(f&2)!=0 && modes.get(Rule.AUTOAIM)==Mode.BLOCK);
        verify(event.isCancelled(),"cancel autoaim event");
        event.setCancelled(false);
        for(int i=220;i<225;i++) f=c.strike(i,a,140,false,100,4);
        verify(f==1,"repeated rear strikes");
        CrAntiCheat.enforce(event,(f&1)!=0 && modes.get(Rule.KILLAURA)==Mode.BLOCK);
        verify(event.isCancelled(),"cancel killaura event");
    }
}
