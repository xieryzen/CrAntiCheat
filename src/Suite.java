package id.xiero.crac;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.*;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import io.papermc.paper.event.player.AsyncChatEvent;
import id.xiero.crac.CrAntiCheat.*;

final class Suite implements Listener {
    final CrAntiCheat plugin;
    final WorldShield shield;
    final StaffSpectator spectate;
    final Guard gate=new Guard();
    volatile boolean antibot;
    boolean esp,xray,freecam;
    private final File file;
    private final YamlConfiguration db=new YamlConfiguration();
    private final Map<String,Long> deadlines=new ConcurrentHashMap<>();
    private final Deque<String> logs=new ArrayDeque<>();
    private final Map<UUID,Inventory> screens=new HashMap<>();
    private final String[] extras={"antibot","freecam","esp","xray"};
    private static final String RED="§8[§cCr§fAC§8] §7";
    private boolean running;
    Suite(CrAntiCheat p){
        plugin=p;file=new File(p.getDataFolder(),"moderation.yml");
        shield=new WorldShield(this);
        spectate=new StaffSpectator(new NamespacedKey(p,"return"),p.getLogger()::warning,q->q.hasPermission("cranticheat.tools"));
    }
    static void write(YamlConfiguration y,File f) throws IOException {
        Path tmp=Files.createTempFile(f.toPath().getParent(),"crac",".tmp");
        try{y.save(tmp.toFile());Files.move(tmp,f.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        finally{Files.deleteIfExists(tmp);}
    }
    void read(YamlConfiguration y){
        for(String k:extras)if(y.contains(k)&&!y.isBoolean(k))throw new IllegalArgumentException(k);
        antibot=y.getBoolean("antibot",true);freecam=y.getBoolean("freecam",true);
        esp=y.getBoolean("esp",true);xray=y.getBoolean("xray",true);
    }
    void start(){
        try{
            if(file.exists())db.load(file);
            for(String key:db.getKeys(false))if(key.startsWith("ban-")||key.startsWith("mute-"))deadlines.put(key,db.getLong(key));
        }catch(Exception e){throw new IllegalStateException("Cannot read moderation.yml",e);}
        Bukkit.getPluginManager().registerEvents(this,plugin);
        Bukkit.getPluginManager().registerEvents(shield,plugin);
        running=true;
        for(Player p:Bukkit.getOnlinePlayers())spectate.recover(p);
        Bukkit.getScheduler().runTaskTimer(plugin,()->{
            for(Player p:Bukkit.getOnlinePlayers())shield.sweep(p);
        },1,1);
        Bukkit.getScheduler().runTaskTimer(plugin,()->{
            for(Player p:Bukkit.getOnlinePlayers()){
                spectate.check(p);
                if(!p.hasPermission("cranticheat.tools"))shield.vanished.remove(p.getUniqueId());
            }
            shield.refresh();
        },5,6);
    }
    void close(){
        if(!running)return;
        for(Player p:Bukkit.getOnlinePlayers()){
            if(screens.containsKey(p.getUniqueId()))p.closeInventory();
            if(spectate.hasReturnPoint(p))spectate.recover(p);
        }
        shield.close();
    }
    void log(String message){
        plugin.getLogger().info(message);
        if(logs.size()>=100)logs.removeLast();
        logs.addFirst(message);
    }
    boolean active(String key){return deadlines.getOrDefault(key,0L)>System.currentTimeMillis();}
    @EventHandler(priority=EventPriority.HIGH)
    public void login(AsyncPlayerPreLoginEvent e){
        if(e.getLoginResult()!=AsyncPlayerPreLoginEvent.Result.ALLOWED)return;
        if(active("ban-"+e.getUniqueId()))e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED,"CrAC • Banned");
        else if(antibot && !gate.admit(e.getAddress().getHostAddress(),e.getUniqueId(),System.currentTimeMillis()))
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,"CrAC • Too many login attempts. Retry in 30 seconds.");
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void chat(AsyncChatEvent e){if(active("mute-"+e.getPlayer().getUniqueId()))e.setCancelled(true);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void cmd(PlayerCommandPreprocessEvent e){
        if(!active("mute-"+e.getPlayer().getUniqueId()))return;
        String name=e.getMessage().substring(1).toLowerCase(Locale.ROOT).split(" ",2)[0];
        if(Set.of("msg","tell","whisper","w","m","r","reply","me","say","teammsg","tm").contains(name.substring(name.lastIndexOf(':')+1))){
            e.setCancelled(true);e.getPlayer().sendMessage(RED+"Muted");
        }
    }
    @EventHandler public void join(PlayerJoinEvent e){
        Player p=e.getPlayer();spectate.recover(p);shield.visibility(p);
    }
    @EventHandler public void quit(PlayerQuitEvent e){
        Player p=e.getPlayer();screens.remove(p.getUniqueId());shield.leave(p);
        if(spectate.hasReturnPoint(p))spectate.recover(p);
    }
    boolean[] switches(){return new boolean[]{antibot,freecam,esp,xray};}
    void status(CommandSender sender){
        boolean[] flags=switches();
        for(int i=0;i<extras.length;i++)sender.sendMessage("§8  ▸ §f"+extras[i]+" "+(flags[i]?"§aON":"§7OFF"));
    }
    ItemStack icon(Material m,String name,String line){
        ItemStack item=new ItemStack(m);ItemMeta meta=item.getItemMeta();
        meta.setDisplayName(name);meta.setLore(List.of("§7"+line));item.setItemMeta(meta);return item;
    }
    void menu(Player p){
        Inventory inv=Bukkit.createInventory(null,45,"§4§lCr§8AntiCheat §8• Control");
        for(int i=0;i<45;i++)inv.setItem(i,icon(Material.BLACK_STAINED_GLASS_PANE," ",""));
        for(Rule r:Rule.values()){
            Mode m=plugin.mode(r);
            inv.setItem(11+r.ordinal(),icon(m==Mode.BLOCK?Material.LIME_DYE:m==Mode.ALERT?Material.YELLOW_DYE:Material.GRAY_DYE,
                "§f"+r+" §8• §b"+m,"Admin • Block → Alert → Off"));
        }
        boolean[] flags=switches();
        for(int i=0;i<extras.length;i++)inv.setItem(20+i,icon(flags[i]?Material.REDSTONE_TORCH:Material.LEVER,
            "§f"+extras[i]+" "+(flags[i]?"§aON":"§7OFF"),"Admin • Toggle"));
        inv.setItem(24,icon(Material.BOOK,"§eLogs","Recent events"));
        inv.setItem(29,icon(Material.ENDER_EYE,"§bSpectator","Start / Return"));
        inv.setItem(30,icon(Material.COMPASS,"§bNext","Spectate another player"));
        inv.setItem(31,icon(Material.POTION,"§dVanish","Hide / Show"));
        inv.setItem(32,icon(Material.PAPER,"§eCommands","Tools and moderation"));
        inv.setItem(33,icon(Material.BARRIER,"§cClose","Exit"));
        p.openInventory(inv);screens.put(p.getUniqueId(),inv);
    }
    @EventHandler public void closeMenu(InventoryCloseEvent e){screens.remove(e.getPlayer().getUniqueId(),e.getInventory());previews.remove(e.getInventory());}
    @EventHandler public void drag(InventoryDragEvent e){
        if(screens.get(e.getWhoClicked().getUniqueId())==e.getInventory())e.setCancelled(true);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||screens.get(p.getUniqueId())!=e.getInventory())return;
        e.setCancelled(true);
        if(previews.contains(e.getInventory()))return;
        int slot=e.getRawSlot();
        Bukkit.getScheduler().runTask(plugin,()->{
            if(!p.isOnline()||screens.get(p.getUniqueId())!=e.getInventory()||!p.hasPermission("cranticheat.staff"))return;
            String action=switch(slot){case 24->"logs";case 29->"spec";case 30->"next";case 31->"vanish";case 32->"help";default->null;};
            if(action!=null||slot==33){p.closeInventory();if(action!=null)command(p,new String[]{action});return;}
            if(!p.hasPermission("cranticheat.admin"))return;
            try{
                String change;
                if(slot>=11&&slot<=15){
                    Rule r=Rule.values()[slot-11];Mode m=Mode.values()[(plugin.mode(r).ordinal()+2)%3];
                    if(!plugin.change(r,m))throw new IOException("Config write failed");
                    change=r+" "+m;
                }else if(slot>=20&&slot<=23){
                    int i=slot-20;File f=new File(plugin.getDataFolder(),"config.yml");
                    var y=new YamlConfiguration();y.load(f);y.set(extras[i],!switches()[i]);
                    write(y,f);read(y);change=extras[i]+" "+switches()[i];
                }else return;
                log(p.getName()+" changed "+change);menu(p);
            }catch(Exception ex){p.sendMessage(RED+ex.getMessage());}
        });
    }
    static void require(boolean ok,String reason){if(!ok)throw new IllegalArgumentException(reason);}
    boolean command(CommandSender out,String[] a){
        String op=a[0].toLowerCase(Locale.ROOT);
        try{
            if(op.equals("help")){
                out.sendMessage(RED+"menu | status | update [status|check|download] | logs | unfreeze <player> | inspect <player> | reload | reset <player> | grace/skill <player> <seconds>");
                out.sendMessage(RED+"spec | next | vanish | invsee/endersee <player>");
                out.sendMessage(RED+"kick/ban/unban/mute/unmute <player> | tempban <player> <30m|1h|7d>");
            }else if(op.equals("logs")){
                out.sendMessage(RED+"Recent entries "+logs.size());logs.stream().limit(10).forEach(line->out.sendMessage(RED+line));
            }else if(Set.of("kick","ban","tempban","mute","unban","unmute").contains(op)){
                require(out.hasPermission("cranticheat.moderate"),"Missing cranticheat.moderate");
                moderate(out,op,a);
            }else if(Set.of("menu","spec","next","vanish","invsee","endersee").contains(op)){
                require(out instanceof Player,"Players only");Player p=(Player)out;
                if(op.equals("menu")){menu(p);return true;}
                require(p.hasPermission("cranticheat.tools"),"Missing cranticheat.tools");
                switch(op){
                    case "spec" -> {if(spectate.hasReturnPoint(p))spectate.end(p);else spectate.start(p);}
                    case "next" -> spectate.next(p,t->p.sendMessage(RED+t.getName()),p::sendMessage);
                    case "vanish" -> {
                        boolean on=shield.vanished.add(p.getUniqueId());
                        if(!on)shield.vanished.remove(p.getUniqueId());shield.refresh();p.sendMessage(RED+"Vanish "+on);
                    }
                    default -> {
                        require(a.length==2,"Specify an online player");
                        Player t=Bukkit.getPlayerExact(a[1]);require(t!=null,"Offline");
                        require(!t.hasPermission("cranticheat.immune")||p==t,"Protected player");
                        boolean end=op.equals("endersee");
                        var items=end?t.getEnderChest().getContents():t.getInventory().getContents();
                        Inventory view=Bukkit.createInventory(null,end?27:45,"§4CrAC §8• "+t.getName());
                        for(int i=0;i<items.length && i<view.getSize();i++)if(items[i]!=null)view.setItem(i,items[i].clone());
                        p.openInventory(view);screens.put(p.getUniqueId(),view);
                        previews.add(view);
                    }
                }
            }else return false;
        }catch(Exception ex){out.sendMessage(RED+ex.getMessage());}
        return true;
    }
    private final Set<Inventory> previews=Collections.newSetFromMap(new IdentityHashMap<>());
    void moderate(CommandSender out,String op,String[] a) throws Exception{
        require(a.length==(op.equals("tempban")?3:2),"See /crac help");
        Player p=Bukkit.getPlayerExact(a[1]);
        boolean undo=op.startsWith("un");
        if(!undo)require(p!=null && p!=out && !p.hasPermission("cranticheat.immune"),"Offline, self or protected");
        UUID id=p!=null?p.getUniqueId():null;
        String kind=op.contains("mute")?"mute-":"ban-";
        if(id==null){
            try{id=UUID.fromString(a[1]);}catch(IllegalArgumentException ignored){
                for(String key:db.getKeys(false))if(key.startsWith("name-"+kind)&&a[1].equalsIgnoreCase(db.getString(key))){
                    require(id==null,"Ambiguous name, use UUID");id=UUID.fromString(key.substring(5+kind.length()));
                }
            }
        }
        require(id!=null,"Unknown player");
        String key=kind+id;
        if(!op.equals("kick")){
            long deadline=undo?0:op.equals("tempban")?Guard.until(a[2],System.currentTimeMillis()):Long.MAX_VALUE;
            if(undo)require(deadlines.containsKey(key),"No record");
            if(op.equals("tempban"))require(!active(key),"Ban already active");
            var next=new YamlConfiguration();next.loadFromString(db.saveToString());
            next.set(key,undo?null:deadline);next.set("name-"+key,undo?null:p.getName());
            write(next,file);
            db.loadFromString(next.saveToString());
            if(undo)deadlines.remove(key);else deadlines.put(key,deadline);
        }
        log(out.getName()+" "+String.join(" ",a));
        if(!undo && !op.equals("mute"))p.kickPlayer("CrAC • "+op);
        out.sendMessage(RED+"OK • "+op+" "+a[1]);
    }
}
