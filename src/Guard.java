package id.xiero.crac;
import java.util.*;

final class Guard {
    private final Map<String,Deque<Long>> attempts=new LinkedHashMap<>();
    private final Deque<Long> total=new ArrayDeque<>();
    static boolean allow(Deque<Long> q,long now,int cap,long duration){
        while(!q.isEmpty() && now-q.peekFirst()>=duration) q.removeFirst();
        if(q.size()>=cap) return false;
        q.addLast(now);
        return true;
    }
    synchronized boolean admit(String ip, UUID id, long now){
        if(attempts.size()>8192) {
            attempts.values().removeIf(q->q.isEmpty() || now-q.peekLast()>=30000);
            if(attempts.size()>8192) return false;
        }
        return allow(attempts.computeIfAbsent(ip,k->new ArrayDeque<>()),now,12,10000)
            && allow(attempts.computeIfAbsent("u"+id,k->new ArrayDeque<>()),now,5,30000)
            && allow(total,now,80,5000);
    }
    static long until(String text,long now){
        if(!text.matches("[1-9][0-9]{0,5}[smhd]")) throw new IllegalArgumentException("Use 30s, 15m, 2h or 7d");
        long n=Long.parseLong(text.substring(0,text.length()-1));
        long seconds=n*switch(text.charAt(text.length()-1)){case 's'->1;case 'm'->60;case 'h'->3600;default->86400;};
        if(seconds>31536000) throw new IllegalArgumentException("Maximum 365d");
        return now+seconds*1000;
    }
}
