package id.xiero.crac;

import java.util.ArrayDeque;
import java.util.UUID;

final class Checks {
    int air;
    private double rise;
    private final long[] times = new long[6];
    private final double[] xs = new double[6], zs = new double[6];

    Checks() { clearTravel(); }
    void clearTravel() { java.util.Arrays.fill(times,-1); }

    // Keep the first position in each tick, including multiple events in one tick.
    boolean burst(long tick, double x, double z, double endX, double endZ, double limit) {
        int slot = (int)(tick % times.length);
        if (times[slot] != tick) {
            times[slot]=tick;
            xs[slot]=x;
            zs[slot]=z;
        }
        for (int i=0; i<times.length; i++) {
            if (times[i]<0 || tick-times[i]>5) continue;
            double dx=endX-xs[i], dz=endZ-zs[i];
            if (dx*dx+dz*dz>limit*limit) return true;
        }
        return false;
    }
    static double gap(double value, double lo, double hi) {
        return Math.max(0, Math.max(lo-value,value-hi));
    }
    static double distance(org.bukkit.util.BoundingBox box, double x, double y, double z) {
        double a=gap(x,box.getMinX(),box.getMaxX());
        double b=gap(y,box.getMinY(),box.getMaxY());
        double c=gap(z,box.getMinZ(),box.getMaxZ());
        return Math.sqrt(a*a+b*b+c*c);
    }
    private int floating;
    private UUID lastTarget, priorTarget;
    private long priorHit=-1000, turnStart=-1000;
    private double startYaw, startPitch;
    boolean turns(long tick, double fromYaw, double fromPitch, double yaw, double pitch) {
        if (tick-turnStart>2) {
            turnStart=tick;
            startYaw=fromYaw;
            startPitch=fromPitch;
        }
        double a=Math.toRadians(startPitch), b=Math.toRadians(pitch);
        double dot=Math.sin(a)*Math.sin(b)+Math.cos(a)*Math.cos(b)*Math.cos(Math.toRadians(yaw-startYaw));
        if (dot>=Math.cos(Math.toRadians(42))) return false;
        turnStart=-1000;
        return true;
    }
    private final ArrayDeque<Long> locks=new ArrayDeque<>();
    private UUID tracked;
    private long trackedAt=-1000;
    private double lastYaw,lastPitch;
    void resetTurn() { turnStart=-1000; tracked=null; trackedAt=-1000; locks.clear(); aim.clear(); }
    boolean tracking(long tick, UUID target,double error,double yaw,double pitch,int window,int threshold){
        if(tick-trackedAt<2)return false;
        if(!target.equals(tracked)||tick-trackedAt>window)locks.clear();
        double dy=Math.IEEEremainder(yaw-lastYaw,360)*Math.cos(Math.toRadians(pitch));
        boolean precise=target.equals(tracked)&&tick-trackedAt<=window&&error<=0.35
            && Math.hypot(dy,pitch-lastPitch)>=3;
        tracked=target;trackedAt=tick;lastYaw=yaw;lastPitch=pitch;
        return precise && record(locks,tick,window,threshold);
    }
    private long lastHit = -1000;
    private final ArrayDeque<Long> aura = new ArrayDeque<>(), aim = new ArrayDeque<>();

    static boolean warp(double distanceSquared, double limit) {
        return distanceSquared > limit * limit;
    }
    void land() { air = floating = 0; rise = 0; }

    boolean airborne(double dy, int limit) {
        air++;
        rise += dy;
        floating = dy >= -0.055 ? floating + 1 : Math.max(0, floating - 3);
        return air >= limit && (floating >= limit * 0.75 || rise >= -0.025 * air);
    }

    private boolean record(ArrayDeque<Long> hits, long tick, int window, int threshold) {
        while (!hits.isEmpty() && tick - hits.peekFirst() > window) hits.removeFirst();
        hits.addLast(tick);
        while (hits.size() > threshold) hits.removeFirst();
        return hits.size() >= threshold;
    }
    // Bit 0 = implausible strike direction, bit 1 = repeated precise snaps.
    int strike(long tick, UUID target, double angle, boolean snap, int window, int threshold) {
        boolean switchTarget = tick - lastHit <= 2 && !target.equals(lastTarget);
        boolean sweep = switchTarget && tick-priorHit<=4 && !target.equals(priorTarget)
            && !lastTarget.equals(priorTarget);
        priorTarget=lastTarget;
        priorHit=lastHit;
        lastHit = tick;
        lastTarget = target;
        int flags = 0;
        if ((angle > 105 || (switchTarget && angle > 65) || (sweep && angle > 45)) &&
            record(aura, tick, window, threshold)) flags |= 1;
        boolean lock = (snap && angle < 1.6) || ((switchTarget || sweep) && angle < .8);
        if (lock && record(aim, tick, window, Math.max(2, threshold - 1))) flags |= 2;
        return flags;
    }
}
