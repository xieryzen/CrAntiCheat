package id.xiero.crac;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Session ownership is separate from vanilla spectator mode. All calls run on the server thread. */
final class StaffSpectator {
    private final NamespacedKey recovery;
    private final Map<UUID, Cycle> sessions = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();
    private final Consumer<String> warn;
    private final Predicate<Player> permission;

    StaffSpectator(NamespacedKey recovery, Consumer<String> warn, Predicate<Player> permission) {
        this.recovery = recovery;
        this.warn = warn;
        this.permission = permission;
    }

    static final class Cycle {
        private final Set<UUID> visited = new HashSet<>();
        private UUID last;

        UUID pick(Collection<UUID> candidates, Random random) {
            if (candidates.isEmpty()) return null;
            var pool = new ArrayList<UUID>(candidates);
            var eligible = new ArrayList<UUID>();
            for (UUID id : pool) if (!visited.contains(id)) eligible.add(id);
            if (eligible.isEmpty()) { visited.clear(); eligible.addAll(pool); }
            if (eligible.size() > 1) eligible.remove(last);
            else if (eligible.get(0).equals(last)) {
                // Never immediately repeat a target when an alternative is online.
                eligible.clear();
                for (UUID id : pool) if (!id.equals(last)) eligible.add(id);
                if (eligible.isEmpty()) eligible.add(last);
            }
            return eligible.get(random.nextInt(eligible.size()));
        }

        void record(UUID target) { visited.add(target); last = target; }
    }

    private record ReturnPoint(GameMode mode, UUID world, double x, double y, double z,
                               float yaw, float pitch, boolean allowFlight, boolean flying) {
        static ReturnPoint capture(Player p) {
            Location l = p.getLocation();
            return new ReturnPoint(p.getGameMode(), l.getWorld().getUID(), l.getX(), l.getY(), l.getZ(),
                l.getYaw(), l.getPitch(), p.getAllowFlight(), p.isFlying());
        }

        String encode() {
            return mode+","+world+","+x+","+y+","+z+","+yaw+","+pitch+","+allowFlight+","+flying;
        }

        static ReturnPoint decode(String raw) {
            String[] s = raw.split(",",-1);
            if (s.length != 9) throw new IllegalArgumentException("invalid spectator return point");
            var point = new ReturnPoint(GameMode.valueOf(s[0]), UUID.fromString(s[1]),
                Double.parseDouble(s[2]), Double.parseDouble(s[3]), Double.parseDouble(s[4]),
                Float.parseFloat(s[5]), Float.parseFloat(s[6]), Boolean.parseBoolean(s[7]), Boolean.parseBoolean(s[8]));
            if (!Double.isFinite(point.x) || !Double.isFinite(point.y) || !Double.isFinite(point.z)
                    || !Float.isFinite(point.yaw) || !Float.isFinite(point.pitch))
                throw new IllegalArgumentException("invalid spectator coordinates");
            return point;
        }

        Location location() {
            World w = Bukkit.getWorld(world);
            return w != null ? new Location(w,x,y,z,yaw,pitch) : Bukkit.getWorlds().get(0).getSpawnLocation();
        }
    }

    boolean allowed(Player p) { return permission.test(p); }

    boolean hasReturnPoint(Player p) {
        return p.getPersistentDataContainer().has(recovery,PersistentDataType.STRING);
    }

    boolean active(Player p) {
        return allowed(p) && ownsSession(p);
    }

    boolean ownsSession(Player p) {
        return sessions.containsKey(p.getUniqueId()) && p.getGameMode() == GameMode.SPECTATOR;
    }

    boolean targetable(Player actor, Player p) {
        return p != null && p.isOnline() && !p.isDead() && !actor.getUniqueId().equals(p.getUniqueId())
            && p.getGameMode() != GameMode.SPECTATOR && actor.canSee(p);
    }

    void start(Player p) {
        if (!allowed(p)) throw new IllegalArgumentException("Missing permission: cranticheat.tools");
        if (active(p)) return;
        if (p.isDead()) throw new IllegalArgumentException("Respawn before starting Staff Spectator.");
        if (sessions.containsKey(p.getUniqueId()) || p.getPersistentDataContainer().has(recovery,PersistentDataType.STRING))
            throw new IllegalArgumentException("End the previous session from the Staff Spectator menu.");
        ReturnPoint point = ReturnPoint.capture(p);
        p.getPersistentDataContainer().set(recovery, PersistentDataType.STRING, point.encode());
        try {
            p.setGameMode(GameMode.SPECTATOR);
            if (p.getGameMode() != GameMode.SPECTATOR)
                throw new IllegalArgumentException("Server refused Spectator mode.");
        } catch (RuntimeException e) {
            if (p.getGameMode() != GameMode.SPECTATOR) p.getPersistentDataContainer().remove(recovery);
            throw e;
        }
        sessions.put(p.getUniqueId(), new Cycle());
    }

    void next(Player actor, Consumer<Player> done, Consumer<String> failed) {
        Cycle cycle = session(actor);
        Map<UUID,Player> eligible = new LinkedHashMap<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (targetable(actor,p)) eligible.put(p.getUniqueId(),p);
        UUID id = cycle.pick(eligible.keySet(), java.util.concurrent.ThreadLocalRandom.current());
        if (id == null) throw new IllegalArgumentException("No available players to spectate.");
        follow(actor,eligible.get(id),done,failed);
    }

    void follow(Player actor, Player target, Consumer<Player> done, Consumer<String> failed) {
        Cycle cycle = session(actor);
        if (!targetable(actor,target)) throw new IllegalArgumentException("Player is offline or unavailable for spectating.");
        UUID actorId=actor.getUniqueId();
        if(!pending.add(actorId))throw new IllegalArgumentException("A spectator teleport is already in progress.");
        Location destination=target.getLocation().clone();
        String world=destination.getWorld().getName();
        try {
            if (actor.getSpectatorTarget() != null) actor.setSpectatorTarget(null);
            // Paper loads the destination chunk asynchronously, including cross-dimension transitions.
            // Its completion runs on the server thread. The same path serves GUI and command.
            actor.teleportAsync(destination,TeleportCause.PLUGIN).whenComplete((arrived,error)->{
                pending.remove(actorId);
                if(!actor.isOnline()||sessions.get(actorId)!=cycle)return;
                if(!active(actor)){check(actor);return;}
                if(error!=null||!Boolean.TRUE.equals(arrived)||actor.getWorld()!=destination.getWorld()){
                    failed.accept("Could not teleport to "+world+". Check whether another plugin blocks spectator teleports.");
                }else if(!targetable(actor,target)||target.getWorld()!=destination.getWorld()){
                    failed.accept("The target disconnected, moved dimensions, or became unavailable. Use Next again.");
                }else{
                    cycle.record(target.getUniqueId());done.accept(target);
                }
            });
        }catch(RuntimeException e){pending.remove(actorId);throw e;}
    }

    private Cycle session(Player p) {
        if (!active(p)) throw new IllegalArgumentException("Start Staff Spectator before switching targets.");
        return sessions.get(p.getUniqueId());
    }

    boolean end(Player p) {
        if(pending.contains(p.getUniqueId()))throw new IllegalArgumentException("Wait for the spectator teleport to finish before exiting.");
        return end(p,false);
    }

    private boolean end(Player p, boolean keepExternalMode) {
        var store = p.getPersistentDataContainer();
        String raw = store.get(recovery, PersistentDataType.STRING);
        if (raw == null) { sessions.remove(p.getUniqueId()); return false; }
        ReturnPoint point = ReturnPoint.decode(raw);
        if (p.getGameMode()==GameMode.SPECTATOR && p.getSpectatorTarget()!=null) p.setSpectatorTarget(null);
        if (!p.teleport(point.location(), TeleportCause.PLUGIN))
            throw new IllegalArgumentException("Unable to restore your location. Try the Staff Spectator button again.");
        if (!keepExternalMode && p.getGameMode()!=point.mode()) {
            p.setGameMode(point.mode());
            if (p.getGameMode()!=point.mode())
                throw new IllegalArgumentException("Server denied game mode recovery. Try the Staff Spectator button again.");
        }
        if (!keepExternalMode && p.getGameMode()!=GameMode.SPECTATOR) {
            if (!point.flying() && p.isFlying()) p.setFlying(false);
            p.setAllowFlight(point.allowFlight());
            if (point.flying() && p.getAllowFlight()) p.setFlying(true);
        }
        sessions.remove(p.getUniqueId());
        store.remove(recovery);
        return true;
    }

    void recover(Player p) { recover(p,false); }

    private void recover(Player p, boolean keepExternalMode) {
        sessions.remove(p.getUniqueId());
        try { end(p,keepExternalMode); }
        catch (RuntimeException e) { warn.accept("Spectator recovery for "+p.getUniqueId()+": "+e.getMessage()); }
    }

    void check(Player p) {
        if (!sessions.containsKey(p.getUniqueId())||pending.contains(p.getUniqueId())) return;
        if (p.getGameMode()!=GameMode.SPECTATOR) recover(p,true);
        else if (!allowed(p)) recover(p);
    }
}
