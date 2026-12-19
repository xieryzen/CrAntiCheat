package id.xiero.crac;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.java.JavaPlugin;
import org.spigotmc.event.entity.EntityDismountEvent;
import org.spigotmc.event.entity.EntityMountEvent;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

public final class CrAntiCheat extends JavaPlugin implements Listener {
    enum Mode { OFF, ALERT, BLOCK }
    enum Rule { FLY, TELEPORT, KILLAURA, AUTOAIM, REACH }
    static final class State {
        final Checks checks = new Checks();
        final Freeze freeze=new Freeze();
        final long[] next = new long[Rule.values().length];
        final int[] counts = new int[Rule.values().length];
        Location previous, floor;
        long mountUntil, until, skillUntil, snap = -100, lastSample = -100;
        void reset(long end) {
            until = Math.max(until, end);
            checks.land();
            checks.clearTravel();
            previous = floor = null;
        }
    }
    private final Map<UUID,State> data = new HashMap<>();
    private final EnumMap<Rule,Mode> modes = new EnumMap<>(Rule.class);
    private Suite suite;
    private Updates updates;
    private Updates.Options options;
    boolean mountGrace(Player p){
        return p.isInsideVehicle() || p.getVehicle()!=null || tick<state(p).mountUntil;
    }
    private long tick,lastSampleTime;
    private Freeze.Policy policy;
    Mode mode(Rule rule) {return modes.get(rule);}
    boolean change(Rule rule, Mode mode) {
        try {
            File f=new File(getDataFolder(),"config.yml");
            YamlConfiguration y=new YamlConfiguration();
            y.load(f);
            y.set(rule.name().toLowerCase(Locale.ROOT),mode.name().toLowerCase(Locale.ROOT));
            Suite.write(y,f);
            modes.put(rule,mode);
            return true;
        } catch(Exception ex){getLogger().warning(ex.toString());return false;}
    }
    private double step, maxReach, burstLimit;
    private int air, hits, window, ping;
    private boolean playersOnly, autoAimPlayersOnly;
    private static final String PREFIX = "§8[§c§lCr§fAntiCheat§8] §7";

    private State state(Player p) {
        return data.computeIfAbsent(p.getUniqueId(), k -> new State());
    }
    static int setting(YamlConfiguration y, String key, int min, int max) {
        int n = y.getInt(key);
        if (!y.isInt(key) || n < min || n > max) throw new IllegalArgumentException(key);
        return n;
    }
    static Path upgrade(Path file, YamlConfiguration y, EnumMap<Rule,Mode> next) throws java.io.IOException {
        if (y.getInt("config-version") >= 5) return null;
        boolean legacy = !y.contains("config-version");
        Path backup = Files.createTempFile(file.getParent(), "config-backup-", ".bak");
        Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
        for (Rule rule : Rule.values()) {
            if (legacy && next.get(rule) == Mode.ALERT) {
                next.put(rule, Mode.BLOCK);
                y.set(rule.name().toLowerCase(Locale.ROOT), "block");
            }
        }
        if (!y.contains("reach")) y.set("reach","block");
        if (!y.contains("max-reach")) y.set("max-reach",4.5);
        if (!y.contains("burst-distance")) y.set("burst-distance",10.0);
        Freeze.Policy.defaults(y);
        Updates.Options.parse(y,"1.0.0");
        y.set("config-version", 5);
        Path temp = Files.createTempFile(file.getParent(), "config-", ".tmp");
        try {
            y.save(temp.toFile());
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
        return backup;
    }
    static void enforce(Cancellable event, boolean block) {
        if (block) event.setCancelled(true);
    }
    private boolean configure() {
        try {
            YamlConfiguration y = new YamlConfiguration();
            y.load(new File(getDataFolder(),"config.yml"));
            var next = new EnumMap<Rule,Mode>(Rule.class);
            for (Rule r : Rule.values())
                {
                    String key = r.name().toLowerCase(Locale.ROOT);
                    next.put(r, Boolean.FALSE.equals(y.get(key)) ? Mode.OFF :
                        Mode.valueOf(y.getString(key,r==Rule.REACH?"block":"").toUpperCase(Locale.ROOT)));
                }
            if (!y.contains("autoaim-players-only")) y.set("autoaim-players-only", false);
            double max = y.getDouble("max-step");
            if (!(max >= 2 && max <= 100) || !y.isBoolean("players-only") || !y.isBoolean("autoaim-players-only"))
                throw new IllegalArgumentException("max-step / players-only / autoaim-players-only");
            int a = setting(y,"air-ticks",12,200), h = setting(y,"combat-hits",2,30);
            int w = setting(y,"window-ticks",10,600), p = setting(y,"max-ping",50,2000);
            double reach = y.getDouble("max-reach",4.5), burst = y.getDouble("burst-distance",10.0);
            if (!(reach>=3 && reach<=64 && burst>=4 && burst<=128))
                throw new IllegalArgumentException("max-reach / burst-distance");
            var validated = new Freeze.Policy(y);
            var updateOptions=Updates.Options.parse(y,getDescription().getVersion());
            Path backup = upgrade(getDataFolder().toPath().resolve("config.yml"), y, next);
            if (backup != null) getLogger().info("Config migrated to v5. Backup " + backup.getFileName());
            if(suite!=null) suite.read(y);
            policy=validated;
            options=updateOptions;
            if(updates!=null)updates.schedule(options);
            modes.putAll(next);
            maxReach = reach; burstLimit = burst; step = max; air = a; hits = h; window = w; ping = p;
            playersOnly = y.getBoolean("players-only");
            autoAimPlayersOnly = y.getBoolean("autoaim-players-only");
            data.clear();
            return true;
        } catch (Exception ex) {
            getLogger().severe("Invalid config.yml — " + ex.getMessage());
            return false;
        }
    }
    @SuppressWarnings("unchecked")
    private void registerMcPetsHook() {
        var mcPets = getServer().getPluginManager().getPlugin("MCPets");
        if (mcPets == null) return;
        try {
            Class<?> raw = Class.forName("fr.nocsy.mcpets.events.EntityMountPetEvent", false,
                mcPets.getClass().getClassLoader());
            if (!Event.class.isAssignableFrom(raw)) throw new IllegalStateException("not a Bukkit event");
            Class<? extends Event> eventType = (Class<? extends Event>) raw;
            Listener bridge = new Listener() {};
            EventExecutor executor = (listener,event) -> {
                try {
                    Object entity = eventType.getMethod("getEntity").invoke(event);
                    if (entity instanceof Player p) {
                        State s = state(p);
                        s.mountUntil = Math.max(s.mountUntil, tick + 100);
                        s.freeze.release();
                        s.reset(tick + 100);
                    }
                } catch (ReflectiveOperationException ex) {
                    getLogger().warning("MCPets mount hook failed: " + ex.getMessage());
                }
            };
            getServer().getPluginManager().registerEvent(eventType, bridge, EventPriority.MONITOR,
                executor, this, true);
            getLogger().info("MCPets mount hook enabled; movement grace is event-based.");
        } catch (ReflectiveOperationException | LinkageError | IllegalStateException ex) {
            getLogger().warning("MCPets detected but mount hook unavailable: " + ex.getMessage());
        }
    }
    private void grantMountGrace(Player p, long duration) {
        State s = state(p);
        s.mountUntil = Math.max(s.mountUntil, tick + duration);
        s.freeze.release();
        s.reset(tick + duration);
    }
    public void onEnable() {
        saveDefaultConfig();
        suite=new Suite(this);
        if (!configure()) { getServer().getPluginManager().disablePlugin(this); return; }
        suite.start();
        updates=new Updates(this); updates.schedule(options);
        getServer().getPluginManager().registerEvents(this,this);
        registerMcPetsHook();
        getServer().getScheduler().runTaskTimer(this,this::sample,1L,1L);
        CommandSender out = getServer().getConsoleSender();
        out.sendMessage("§4━━━━━━━━§c━━━━━━━━§6━━━━━━━━§e━━━━━━━━§f━━━━━━━━");
        out.sendMessage("§c§l  ◈  Cr§f§lAntiCheat  §8/  §6PREMIUM §7v"+getDescription().getVersion());
        out.sendMessage("§7  by §bXiero §8• §dRPG §8• §aONLINE");
        out.sendMessage("§7  "+getServer().getBukkitVersion()+" §8| §fJava "+Runtime.version().feature());
        status(out);
        out.sendMessage("§4━━━━━━━━§c━━━━━━━━§6━━━━━━━━§e━━━━━━━━§f━━━━━━━━");
    }
    public void onDisable() { if(updates!=null)updates.close(); if(suite!=null) suite.close(); data.clear(); }
    private void status(CommandSender out) {
        for (Rule r : Rule.values()) {
            Mode m = modes.get(r);
            out.sendMessage("§8  ▸ §f"+r+"  "+(m==Mode.BLOCK?"§a":m==Mode.ALERT?"§e":"§7")+m);
        }
        suite.status(out);
        out.sendMessage(PREFIX+"Update "+updates.status());
        out.sendMessage(PREFIX+"Freeze="+policy.enabled+" kick="+policy.kick+" attempts="+policy.threshold);
    }
    private boolean exempt(Player p) {
        return p.isDead() || p.getGameMode()==GameMode.CREATIVE || p.getGameMode()==GameMode.SPECTATOR
            || p.hasPermission("cranticheat.bypass") || p.getPing()>ping;
    }
    private boolean flight(Player p) {
        if (p.getAllowFlight() || p.isFlying() || p.isGliding() || p.isRiptiding()
            || p.isSwimming() || p.isInWater() || p.hasPermission("cranticheat.flight")) return true;
        for (var effect : p.getActivePotionEffects()) {
            String type = effect.getType().getKey().getKey();
            if (type.equals("levitation") || type.equals("slow_falling") || type.equals("jump_boost")) return true;
        }
        return false;
    }
    private boolean supported(Player p) {
        BoundingBox box = p.getBoundingBox();
        World w = p.getWorld();
        int y = (int)Math.floor(box.getMinY());
        for (int x=(int)Math.floor(box.getMinX()); x<=Math.floor(box.getMaxX()); x++)
            for (int z=(int)Math.floor(box.getMinZ()); z<=Math.floor(box.getMaxZ()); z++) {
                if (!w.isChunkLoaded(x>>4,z>>4)) return true;
                for (int j=Math.max(w.getMinHeight(),y-1); j<=y && j<w.getMaxHeight(); j++) {
                    Block b = w.getBlockAt(x,j,z);
                    if (b.isLiquid() || b.getType()==Material.COBWEB || b.getType()==Material.POWDER_SNOW || Tag.CLIMBABLE.isTagged(b.getType())) return true;
                    if (b.getType().isAir()) continue;
                    BoundingBox shape = b.getBoundingBox();
                    if (shape.getMaxY() >= box.getMinY()-.09 && shape.getMinY() <= box.getMinY()+.05 &&
                        shape.getMaxX()>box.getMinX() && shape.getMinX()<box.getMaxX() &&
                        shape.getMaxZ()>box.getMinZ() && shape.getMinZ()<box.getMaxZ()) return true;
                }
            }
        return false;
    }
    private boolean safeFloor(Location at) {
        World w=at.getWorld();
        if (at.getY()<w.getMinHeight()+1 || at.getY()+1.8>=w.getMaxHeight()
            || !w.getWorldBorder().isInside(at)) return false;
        for (double dx : new double[]{-.30,.30}) for (double dz : new double[]{-.30,.30}) {
            Location corner=at.clone().add(dx,0,dz);
            if (!w.isChunkLoaded(corner.getBlockX()>>4,corner.getBlockZ()>>4)) return false;
            for (double height : new double[]{0,.9,1.79}) {
                Block b=corner.clone().add(0,height,0).getBlock();
                if (!b.isPassable() || b.isLiquid() || b.getType()==Material.FIRE ||
                    b.getType()==Material.SOUL_FIRE || b.getType()==Material.POWDER_SNOW) return false;
            }
        }
        Block under=at.clone().subtract(0,.08,0).getBlock();
        Material m=under.getType();
        return m.isSolid() && m!=Material.MAGMA_BLOCK && m!=Material.CACTUS &&
            m!=Material.CAMPFIRE && m!=Material.SOUL_CAMPFIRE &&
            Math.abs(under.getBoundingBox().getMaxY()-at.getY())<.09;
    }
    private void sample() {
        tick++;
        long now=System.nanoTime();
        boolean lag=now-lastSampleTime>150_000_000L;
        lastSampleTime=now;
        for (Player p : getServer().getOnlinePlayers()) {
            State s = state(p);
            if (p.isInsideVehicle() || p.getVehicle()!=null) { s.mountUntil=Math.max(s.mountUntil,tick+30);s.freeze.release();s.reset(tick+30);continue; }
            if (mountGrace(p)) { s.freeze.release(); s.reset(tick+1); continue; }
            if(s.freeze.active(tick)){
                if(exempt(p))s.freeze.release();
                else {
                    if(lag)s.freeze.quiet(tick,12);
                    if(s.freeze.pending){
                        s.freeze.pending=false;
                        if(!lag && tick>=s.until && !flight(p)){
                            String msg=PREFIX+"§c"+p.getName()+" §7kick • "+s.freeze.cause+" • attempts="+s.freeze.attempts;
                            suite.log(ChatColor.stripColor(msg));
                            for(Player viewer:Bukkit.getOnlinePlayers())if(viewer.hasPermission("cranticheat.staff"))viewer.sendMessage(msg);
                            p.kickPlayer("CrAntiCheat • Cheat detected ("+s.freeze.cause+") • Repeated movement while frozen");
                        }
                    }
                    continue;
                }
            }
            if (modes.get(Rule.FLY)==Mode.OFF || tick<s.until) continue;
            if (exempt(p) || flight(p)) { s.reset(tick); continue; }
            Location here = p.getLocation();
            Location prev = s.previous;
            s.previous = here;
            if (prev==null || prev.getWorld()!=here.getWorld()) {
                s.checks.land();
                s.floor=supported(p)?here:null;
                continue;
            }
            if (s.checks.air==0 && here.equals(prev) && tick-s.lastSample<4) continue;
            s.lastSample = tick;
            if (supported(p)) {
                s.floor = here; s.checks.land(); continue;
            }
            if (!s.checks.airborne(here.getY()-prev.getY(),air)) continue;
            boolean block = flag(p,s,Rule.FLY,"air="+s.checks.air);
            Location back = s.floor;
            s.checks.land();
            if (!block) continue;
            if (back != null && back.getWorld()==here.getWorld() && here.distanceSquared(back)<1024
                && safeFloor(back)) {
                back.setYaw(here.getYaw()); back.setPitch(here.getPitch());
                if (p.teleport(back)) { p.setFallDistance(0); continue; }
            }
            p.setVelocity(new Vector(0,-.35,0));
        }
    }
    private boolean flag(Player p, State s, Rule r, String info) {
        Mode mode = modes.get(r);
        if (mode==Mode.OFF) return false;
        int seconds=0;
        if(!mountGrace(p) && !exempt(p)){
            seconds=s.freeze.start(tick,r,mode,policy);
            if(seconds>0){
                s.checks.land();s.checks.clearTravel();s.previous=null;s.snap=-100;
                p.sendMessage(PREFIX+"§cFrozen "+seconds+"s • "+r+(policy.kick?" §eStop moving to avoid a kick.":""));
            }
        }
        int i=r.ordinal();
        s.counts[i]++;
        if (seconds>0 || s.next[i]<=tick) {
            s.next[i]=tick+40;
            String msg=PREFIX+"§f"+p.getName()+" §8• §c"+r+" §7"+info+" §8[§e"+mode+"§8]"+(seconds>0?" §cFreeze "+seconds+"s":"");
            suite.log(ChatColor.stripColor(msg));
            for (Player staff : getServer().getOnlinePlayers())
                if (staff.hasPermission("cranticheat.staff")) staff.sendMessage(msg);
        }
        return mode==Mode.BLOCK;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void move(PlayerMoveEvent e) {
        if (e instanceof PlayerTeleportEvent || e.getTo()==null) return;
        Player p=e.getPlayer();
        State s=state(p);
        Location a=e.getFrom(), b=e.getTo();
        if (a.getWorld()!=b.getWorld()) return;
        if(locked(p)){
            double dx=b.getX()-a.getX(),dy=b.getY()-a.getY(),dz=b.getZ()-a.getZ();
            if(dx!=0 || dy>0 || dz!=0){
                boolean stable=tick>=s.until && !flight(p) && System.nanoTime()-lastSampleTime<150_000_000L;
                s.freeze.attempt(tick,dx,dy,dz,stable,policy);
                if(dy<0){
                    Location down=a.clone();down.setY(b.getY());down.setYaw(b.getYaw());down.setPitch(b.getPitch());
                    e.setTo(down);
                }else e.setCancelled(true);
            }
            return;
        }
        if ((a.getYaw()!=b.getYaw() || a.getPitch()!=b.getPitch()) &&
            s.checks.turns(tick,a.getYaw(),a.getPitch(),b.getYaw(),b.getPitch())) s.snap=tick;
        if (modes.get(Rule.TELEPORT)==Mode.OFF || tick<s.until || a.distanceSquared(b)==0) return;
        if (mountGrace(p) || exempt(p) || p.isGliding() || p.isRiptiding()) {
            s.checks.clearTravel();
            return;
        }
        boolean jump=Checks.warp(a.distanceSquared(b),step);
        boolean fast=s.checks.burst(tick,a.getX(),a.getZ(),b.getX(),b.getZ(),burstLimit);
        if (fast && (p.getAllowFlight() || p.isFlying() || p.getWalkSpeed()>.24f ||
            p.hasPermission("cranticheat.flight") || p.getActivePotionEffects().stream()
            .anyMatch(effect -> effect.getType().getKey().getKey().equals("speed")))) fast=false;
        if (jump || fast) enforce(e,flag(p,s,Rule.TELEPORT,jump?"step="+Math.round(a.distance(b))+"m":"burst"));
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void melee(EntityDamageByEntityEvent e) {
        if(e.getDamager() instanceof Player actor && locked(actor)){e.setCancelled(true);return;}
        if (e.getCause()!=EntityDamageEvent.DamageCause.ENTITY_ATTACK ||
            !(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity target)
            || exempt(p) || target.getWorld()!=p.getWorld()) return;
        boolean playerTarget = target instanceof Player;
        boolean combatTarget = playerTarget || !playersOnly;
        boolean aimTarget = playerTarget || !autoAimPlayersOnly;
        if (!combatTarget && !(aimTarget && mode(Rule.AUTOAIM)!=Mode.OFF)) return;
        State s=state(p);
        if (tick<s.skillUntil) { s.snap=-100; return; }
        Location eye=p.getEyeLocation();
        double reach=Checks.distance(target.getBoundingBox(),eye.getX(),eye.getY(),eye.getZ());
        if (combatTarget && reach>maxReach && !p.hasPermission("cranticheat.reach.exempt"))
            enforce(e,flag(p,s,Rule.REACH,"distance="+Math.round(reach*100)/100.0+"m"));
        Vector to=target.getBoundingBox().getCenter().subtract(eye.toVector());
        if (to.lengthSquared()<2.25) return;
        double angle=Math.toDegrees(eye.getDirection().angle(to));
        boolean snap=tick-s.snap<=2;
        Vector head=target.getEyeLocation().toVector().subtract(eye.toVector());
        if (head.lengthSquared()>1) angle=Math.min(angle,Math.toDegrees(eye.getDirection().angle(head)));
        s.snap=-100;
        int result=s.checks.strike(tick,target.getUniqueId(),angle,snap,window,hits);
        if(s.checks.tracking(tick,target.getUniqueId(),angle,eye.getYaw(),eye.getPitch(),window,hits)) result|=2;
        if (combatTarget && (result&1)!=0) enforce(e, flag(p,s,Rule.KILLAURA,"angle="+Math.round(angle)));
        if ((result&2)!=0) enforce(e, flag(p,s,Rule.AUTOAIM,snap?"snap":"tracking"));
    }
    private boolean locked(Player p){
        State s=data.get(p.getUniqueId());
        return s!=null && s.freeze.active(tick) && !mountGrace(p) && !exempt(p);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void interactFrozen(PlayerInteractEvent e){
        if(e.getAction()!=org.bukkit.event.block.Action.PHYSICAL && locked(e.getPlayer()))e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGHEST)
    public void mineFrozen(org.bukkit.event.block.BlockBreakEvent e){if(locked(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void placeFrozen(org.bukkit.event.block.BlockPlaceEvent e){if(locked(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void entityFrozen(PlayerInteractEntityEvent e){if(locked(e.getPlayer()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void bowFrozen(EntityShootBowEvent e){if(e.getEntity() instanceof Player p && locked(p))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST)
    public void launchFrozen(ProjectileLaunchEvent e){if(e.getEntity().getShooter() instanceof Player p && locked(p))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void tp(PlayerTeleportEvent e) { State s=state(e.getPlayer());
        s.reset(tick+10);s.freeze.quiet(tick,10);
        s.snap=-100;
        s.checks.resetTurn(); }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void velocity(PlayerVelocityEvent e) {
        if(e.getVelocity().lengthSquared()>.09){
            State s=state(e.getPlayer());s.reset(tick+14);s.freeze.quiet(tick,14);
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void mcpetsMount(EntityMountEvent e) {
        if (e.getEntity() instanceof Player p && e.getMount().hasMetadata("AlmPet"))
            grantMountGrace(p, 1200);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void mcpetsDismount(EntityDismountEvent e) {
        if (e.getEntity() instanceof Player p && e.getDismounted().hasMetadata("AlmPet"))
            grantMountGrace(p, 30);
    }
    @EventHandler public void respawn(PlayerRespawnEvent e) { state(e.getPlayer()).freeze.release();state(e.getPlayer()).reset(tick+30); }
    @EventHandler public void join(PlayerJoinEvent e) { state(e.getPlayer()).freeze.release();state(e.getPlayer()).reset(tick+30); }
    @EventHandler public void quit(PlayerQuitEvent e) { data.remove(e.getPlayer().getUniqueId()); }

    public boolean onCommand(CommandSender out, Command cmd, String label, String[] args) {
        if (!out.hasPermission("cranticheat.staff")) return true;
        if(args.length>0 && args[0].equalsIgnoreCase("update")){
            String action=args.length==1?"status":args[1].toLowerCase(Locale.ROOT);
            if(args.length>2 || !Set.of("status","check","download").contains(action))
                out.sendMessage(PREFIX+"/crac update [status|check|download]");
            else if(action.equals("status"))out.sendMessage(PREFIX+updates.status());
            else if(!out.hasPermission("cranticheat.admin"))out.sendMessage(PREFIX+"Admin only");
            else out.sendMessage(PREFIX+updates.request(action.equals("download")));
            return true;
        }
        if (args.length>0 && suite.command(out,args)) return true;
        if (args.length==0 || args[0].equalsIgnoreCase("status")) { status(out); return true; }
        if (args.length==2 && args[0].equalsIgnoreCase("inspect")) {
            Player p=getServer().getPlayerExact(args[1]);
            if (p==null) { out.sendMessage(PREFIX+"Player offline"); return true; }
            State s=state(p);
            out.sendMessage(PREFIX+p.getName()+" mount="+p.isInsideVehicle()+" grace="+Math.max(0,s.until-tick)+"t skill="+Math.max(0,s.skillUntil-tick)+"t ping="+p.getPing());
            out.sendMessage(PREFIX+"Freeze="+Math.max(0,s.freeze.end-tick)+"t attempts="+s.freeze.attempts+"/"+policy.threshold);
            for (Rule r : Rule.values()) out.sendMessage(PREFIX+r+" "+s.counts[r.ordinal()]);
            return true;
        }
        if (!out.hasPermission("cranticheat.admin")) { out.sendMessage(PREFIX+"Admin only"); return true; }
        if(args.length==2 && args[0].equalsIgnoreCase("unfreeze")){
            Player p=getServer().getPlayerExact(args[1]);
            if(p==null){out.sendMessage(PREFIX+"Player offline");return true;}
            State s=state(p);s.freeze.release();s.freeze.last=-100000;s.reset(tick+10);
            suite.log(out.getName()+" released "+p.getName());out.sendMessage(PREFIX+"Released "+p.getName());return true;
        }
        if (args.length==1 && args[0].equalsIgnoreCase("reload")) {
            out.sendMessage(PREFIX+(configure()?"§aReloaded":"§cInvalid config, previous settings retained"));
            return true;
        }
        if (args.length==2 && args[0].equalsIgnoreCase("reset")) {
            Player p=getServer().getPlayerExact(args[1]);
            if (p==null) { out.sendMessage(PREFIX+"Player offline"); return true; }
            data.remove(p.getUniqueId());
            getLogger().info(out.getName()+" reset session for "+p.getName());
            out.sendMessage(PREFIX+"Session reset");
            return true;
        }
        if (args.length==3 && (args[0].equalsIgnoreCase("grace") || args[0].equalsIgnoreCase("skill"))) {
            Player p=getServer().getPlayerExact(args[1]);
            if (p==null || !args[2].matches("[1-9]|[1-5][0-9]|60")) return false;
            State current=state(p);
            long end=tick+20L*Integer.parseInt(args[2]);
            String scope="movement";
            if (args[0].equalsIgnoreCase("skill")) {
                current.checks.resetTurn();
                current.skillUntil=Math.max(current.skillUntil,end);
                current.snap=-100;
                scope="combat";
            } else {current.mountUntil=Math.max(current.mountUntil,end);current.reset(end);}
            getLogger().info(out.getName()+" granted "+scope+" grace to "+p.getName()+" for "+args[2]+"s");
            out.sendMessage(PREFIX+scope+" grace granted");
            return true;
        }
        return false;
    }
}
