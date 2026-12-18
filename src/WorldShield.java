package id.xiero.crac;

import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.util.RayTraceResult;

final class WorldShield implements Listener {
    private final Suite suite;
    private final CrAntiCheat plugin;
    final Set<UUID> vanished=new HashSet<>();
    private final Map<UUID,Set<UUID>> hidden=new HashMap<>();
    private final Map<UUID,Scan> scans=new HashMap<>();
    private static final BlockFace[] FACES={BlockFace.NORTH,BlockFace.SOUTH,BlockFace.EAST,BlockFace.WEST,BlockFace.UP,BlockFace.DOWN};
    private static final class Scan {
        int index;
        Location base;
        Set<Location> masks=new HashSet<>();
    }
    WorldShield(Suite s){suite=s;plugin=s.plugin;}
    boolean skip(Player p){
        return p.getGameMode()==GameMode.SPECTATOR || p.getGameMode()==GameMode.CREATIVE || p.hasPermission("cranticheat.bypass");
    }
    void visibility(Player p){
        Set<UUID> old=hidden.computeIfAbsent(p.getUniqueId(),k->new HashSet<>());
        boolean guard=suite.esp && !skip(p);
        for(Player q:Bukkit.getOnlinePlayers()){
            if(p==q)continue;
            UUID id=q.getUniqueId();
            boolean hide=vanished.contains(id) && !p.hasPermission("cranticheat.tools");
            if(!hide && guard && p.getWorld()==q.getWorld() && !q.isGlowing()){
                double d=p.getLocation().distanceSquared(q.getLocation());
                hide=d>64 && d<9216 && !p.hasLineOfSight(q);
            }
            if(hide && old.add(id)) p.hidePlayer(plugin,q);
            if(!hide && old.remove(id)) p.showPlayer(plugin,q);
        }
    }
    void refresh(){for(Player p:Bukkit.getOnlinePlayers())visibility(p);}
    boolean ore(Block b){
        Material m=b.getType();
        return m==Material.ANCIENT_DEBRIS || m.name().endsWith("_ORE");
    }
    boolean sealed(Block b){
        World w=b.getWorld();
        for(BlockFace f:FACES){
            if(!w.isChunkLoaded((b.getX()+f.getModX())>>4,(b.getZ()+f.getModZ())>>4)
                || !b.getRelative(f).getType().isOccluding()) return false;
        }
        return true;
    }
    void reveal(Player p,Location l){
        if(l.getWorld()==p.getWorld() && p.getWorld().isChunkLoaded(l.getBlockX()>>4,l.getBlockZ()>>4))
            p.sendBlockChange(l,l.getBlock().getBlockData());
    }
    void clear(Player p){
        Scan s=scans.remove(p.getUniqueId());
        if(s!=null)for(Location l:s.masks)reveal(p,l);
    }
    // Bound work to one 13 by 13 slice per player per tick. Only change the viewer's copy.
    void sweep(Player p){
        if(!suite.xray || skip(p) || plugin.mountGrace(p)){clear(p);return;}
        Scan s=scans.computeIfAbsent(p.getUniqueId(),k->new Scan());
        World w=p.getWorld();
        if(s.base==null || s.base.getWorld()!=w || s.index>=13){
            s.base=p.getLocation();s.index=0;
            s.masks.removeIf(l->{
                if(l.getWorld()!=w)return true;
                if(l.distanceSquared(s.base)>144 || !w.isChunkLoaded(l.getBlockX()>>4,l.getBlockZ()>>4)
                    || !ore(l.getBlock()) || !sealed(l.getBlock())){
                    reveal(p,l);return true;
                }
                return false;
            });
        }
        int y=s.base.getBlockY()+s.index++-6;
        if(y<=w.getMinHeight() || y>=w.getMaxHeight()-1)return;
        for(int x=s.base.getBlockX()-6;x<=s.base.getBlockX()+6;x++)
            for(int z=s.base.getBlockZ()-6;z<=s.base.getBlockZ()+6;z++){
                if(!w.isChunkLoaded(x>>4,z>>4))continue;
                Block b=w.getBlockAt(x,y,z);
                if(!ore(b)||!sealed(b)||s.masks.size()>=512)continue;
                Location l=b.getLocation();
                if(s.masks.add(l)){
                    Material cover=w.getEnvironment()==World.Environment.NETHER?Material.NETHERRACK:y<0?Material.DEEPSLATE:Material.STONE;
                    p.sendBlockChange(l,cover.createBlockData());
                }
            }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void mined(BlockBreakEvent e){
        if(!suite.xray)return;
        for(BlockFace face:FACES){
            Location l=e.getBlock().getLocation().add(face.getModX(),face.getModY(),face.getModZ());
            for(Player p:e.getBlock().getWorld().getPlayers()){
                Scan s=scans.get(p.getUniqueId());
                if(s!=null && s.masks.remove(l))reveal(p,l);
            }
        }
    }
    boolean remote(Player p,Block b){
        if(!suite.freecam || skip(p))return false;
        Location eye=p.getEyeLocation();
        var v=b.getLocation().add(.5,.5,.5).subtract(eye).toVector();
        double d=v.length();
        if(d>7)return true;
        if(d<1.5 || plugin.mountGrace(p))return false;
        RayTraceResult r=p.getWorld().rayTraceBlocks(eye,v.normalize(),d,FluidCollisionMode.NEVER,true);
        return r!=null && r.getHitBlock()!=null && !Objects.equals(b,r.getHitBlock()) &&
            r.getHitBlock().getType().isOccluding() && r.getHitPosition().distance(eye.toVector())+1.25<d;
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void interact(PlayerInteractEvent e){
        if(e.getAction()==Action.RIGHT_CLICK_BLOCK && e.getClickedBlock()!=null && remote(e.getPlayer(),e.getClickedBlock()))
            e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void destroy(BlockBreakEvent e){if(remote(e.getPlayer(),e.getBlock()))e.setCancelled(true);}
    void leave(Player p){
        UUID id=p.getUniqueId();vanished.remove(id);hidden.remove(id);scans.remove(id);
        hidden.values().forEach(set->set.remove(id));
    }
    void close(){
        for(Player p:Bukkit.getOnlinePlayers()){
            clear(p);
            for(UUID id:hidden.getOrDefault(p.getUniqueId(),Set.of())){
                Player q=Bukkit.getPlayer(id);if(q!=null)p.showPlayer(plugin,q);
            }
        }
        hidden.clear();vanished.clear();
    }
}
