package id.xiero.crac;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.jar.*;
import java.util.regex.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.scheduler.BukkitTask;

/** Only public release assets from the pinned project. No credentials or arbitrary update URLs. */
final class Updates {
    static final String REPO="xieryzen/CrAntiCheat";
    static final String API="https://api.github.com/repos/"+REPO;
    static final String MAIN="id.xiero.crac.CrAntiCheat";
    static final int LIMIT=16*1024*1024;
    static final Pattern VERSION=Pattern.compile("(0|[1-9][0-9]{0,7})\\.(0|[1-9][0-9]{0,7})\\.(0|[1-9][0-9]{0,7})(?:-(alpha|beta|rc)\\.([1-9][0-9]{0,7}))?");
    record Options(boolean enabled,boolean download,boolean beta,int hours){
        static Options parse(YamlConfiguration y,String current){
            String k="auto-update.";
            if(y.contains("auto-update")&&!y.isConfigurationSection("auto-update"))throw new IllegalArgumentException("auto-update");
            for(var field:Map.<String,Object>of("enabled",true,"download",true,"channel","auto","interval-hours",6).entrySet())
                if(!y.contains(k+field.getKey()))y.set(k+field.getKey(),field.getValue());
            String channel=y.getString(k+"channel","");
            if(!y.isBoolean(k+"enabled")||!y.isBoolean(k+"download")||!Set.of("stable","beta","auto").contains(channel))
                throw new IllegalArgumentException(k+"enabled/download/channel");
            return new Options(y.getBoolean(k+"enabled"),y.getBoolean(k+"download"),
                channel.equals("beta")||channel.equals("auto")&&current.contains("-"),
                CrAntiCheat.setting(y,k+"interval-hours",1,168));
        }
    }
    record Asset(String name,String url,String hash,int size){}
    record Release(String version,Asset jar,Asset sums){}
    static int[] version(String v){
        Matcher m=VERSION.matcher(v);
        if(!m.matches())throw new IllegalArgumentException("Invalid version");
        return new int[]{Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)),
            m.group(4)==null?3:List.of("alpha","beta","rc").indexOf(m.group(4)),m.group(5)==null?0:Integer.parseInt(m.group(5))};
    }
    static boolean bot(JsonObject o){
        return o.get("id").getAsLong()==41898282L && "github-actions[bot]".equals(o.get("login").getAsString());
    }
    static Asset asset(JsonObject r,String name,int limit){
        for(JsonElement e:r.getAsJsonArray("assets")){
            var a=e.getAsJsonObject();
            if(!name.equals(a.get("name").getAsString()))continue;
            String url="https://github.com/"+REPO+"/releases/download/"+r.get("tag_name").getAsString()+"/"+name;
            if(!bot(a.getAsJsonObject("uploader"))||!url.equals(a.get("browser_download_url").getAsString())||
                !"uploaded".equals(a.get("state").getAsString())||!a.has("digest")||a.get("digest").isJsonNull())return null;
            String digest=a.get("digest").getAsString();
            long size=a.get("size").getAsLong();
            if(!digest.matches("sha256:[a-f0-9]{64}")||size<=0||size>limit)return null;
            return new Asset(name,url,digest.substring(7),(int)size);
        }
        return null;
    }
    static Release select(String json,String current,boolean beta) throws IOException {
        int[] high=version(current);
        JsonObject best=null;String next=null;
        for(JsonElement el:JsonParser.parseString(json).getAsJsonArray()){
            var r=el.getAsJsonObject();
            String tag=r.get("tag_name").getAsString();
            if(r.get("draft").getAsBoolean()||!tag.startsWith("v")||!VERSION.matcher(tag.substring(1)).matches())continue;
            String v=tag.substring(1);
            if(!beta&&(r.get("prerelease").getAsBoolean()||v.contains("-")))continue;
            int[] candidate=version(v);
            if(Arrays.compare(candidate,high)>0){
                high=candidate;best=r;next=v;
            }
        }
        if(best==null)return null;
        if(!bot(best.getAsJsonObject("author")))throw new IOException("Release publisher rejected");
        Asset jar=asset(best,"CrAntiCheat-"+next+".jar",LIMIT), sums=asset(best,"SHA256SUMS.txt",65536);
        if(jar==null||sums==null)throw new IOException("Missing or untrusted release assets");
        return new Release(next,jar,sums);
    }
    static boolean allowed(URI u){
        return "https".equals(u.getScheme()) && u.getHost()!=null && u.getUserInfo()==null &&
            (u.getPort()==-1||u.getPort()==443) &&
            Set.of("api.github.com","github.com","release-assets.githubusercontent.com","objects.githubusercontent.com").contains(u.getHost());
    }
    static byte[] get(String url,int max) throws IOException {
        URI u=URI.create(url);
        for(int n=0;n<4;n++){
            if(!allowed(u))throw new IOException("Unexpected download host");
            HttpURLConnection h=(HttpURLConnection)u.toURL().openConnection();
            h.setInstanceFollowRedirects(false);
            h.setConnectTimeout(8000);h.setReadTimeout(15000);
            h.setRequestProperty("User-Agent","CrAntiCheat-Update");
            try{
                int code=h.getResponseCode();
                if(Set.of(301,302,303,307,308).contains(code)){u=u.resolve(h.getHeaderField("Location"));continue;}
                if(code!=200)throw new IOException("GitHub HTTP "+code);
                if(h.getContentLengthLong()>max)throw new IOException("Oversized response");
                try(InputStream in=h.getInputStream()){
                    byte[] b=in.readNBytes(max+1);
                    if(b.length>max)throw new IOException("Download limit exceeded");
                    return b;
                }
            }finally{h.disconnect();}
        }
        throw new IOException("Too many redirects");
    }
    static String sha(byte[] b)throws Exception{
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
    }
    static void verify(Release r,byte[] bytes,byte[] manifest)throws Exception{
        if(bytes.length!=r.jar.size || manifest.length!=r.sums.size ||
            !sha(bytes).equals(r.jar.hash) || !sha(manifest).equals(r.sums.hash) ||
            new String(manifest,StandardCharsets.UTF_8).lines().noneMatch(x->x.equals(r.jar.hash+"  "+r.jar.name)))
            throw new IOException("SHA-256 or size mismatch");
    }
    static String identity(Path p)throws Exception{
        try(JarFile jar=new JarFile(p.toFile())){
            JarEntry y=jar.getJarEntry("plugin.yml");
            if(y==null||y.getSize()<1||y.getSize()>65536||jar.getJarEntry("id/xiero/crac/CrAntiCheat.class")==null||
                jar.getJarEntry("paper-plugin.yml")!=null)return null;
            try(InputStream stream=jar.getInputStream(y)){
                PluginDescriptionFile desc=new PluginDescriptionFile(stream);
                return "CrAntiCheat".equals(desc.getName())&&MAIN.equals(desc.getMain())&&desc.getAuthors().contains("Xiero")?desc.getVersion():null;
            }
        }
    }
    static Path original(Path plugins,String current)throws Exception{
        List<Path> found=new ArrayList<>();
        try(var files=Files.list(plugins)){
            for(Path f:files.filter(x->x.getFileName().toString().endsWith(".jar")&&Files.isRegularFile(x,LinkOption.NOFOLLOW_LINKS)).toList()){
                try{if(current.equals(identity(f)))found.add(f);}catch(Exception ignored){}
            }
        }
        if(found.size()!=1)throw new IOException("Expected one original CrAntiCheat JAR");
        return found.get(0);
    }
    static Path stage(Path plugins,Path data,Path folder,String current,Release r,byte[] bytes,byte[] manifest)throws Exception{
        if(Arrays.compare(version(r.version),version(current))<=0)throw new IOException("Not an upgrade");
        verify(r,bytes,manifest);
        Path active=original(plugins,current);
        Path root=plugins.toRealPath();
        if(!folder.toAbsolutePath().normalize().getParent().equals(root)||Files.isSymbolicLink(folder)||
            folder.toAbsolutePath().normalize().equals(data.toAbsolutePath().normalize()))throw new IOException("Unsafe Paper update folder");
        Files.createDirectories(folder);
        Path dest=folder.resolve(active.getFileName());
        try(var files=Files.list(folder)){
            for(Path f:files.filter(x->x.toString().endsWith(".jar")).toList()){
                if(Files.isSymbolicLink(f))throw new IOException("Symlink in update directory");
                if(f.equals(dest)||identity(f)!=null)throw new IOException("Update already staged, check before restart");
            }
        }
        Path tmp=Files.createTempFile(folder,".crac-",".part");
        try{
            Files.write(tmp,bytes);
            if(!r.version.equals(identity(tmp))||!sha(Files.readAllBytes(tmp)).equals(r.jar.hash))throw new IOException("Invalid JAR or plugin identity");
            Path backups=data.resolve("backups");
            Files.createDirectories(backups);
            Path backup=Files.createTempDirectory(backups,current+"-");
            Path copy=Files.copy(active,backup.resolve(active.getFileName()));
            if(Files.mismatch(active,copy)!=-1)throw new IOException("Backup verification failed");
            for(String n:List.of("config.yml","moderation.yml")){
                Path source=data.resolve(n);
                if(Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS))Files.copy(source,backup.resolve(n));
            }
            Files.writeString(backup.resolve("SHA256SUMS.txt"),sha(Files.readAllBytes(copy))+"  "+copy.getFileName()+"\n");
            if(Files.exists(dest,LinkOption.NOFOLLOW_LINKS))throw new IOException("Pending update conflict");
            Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE);
            return dest;
        }finally{Files.deleteIfExists(tmp);}
    }
    private final CrAntiCheat plugin;
    private final Path data,plugins,folder;
    private final String current;
    private final AtomicBoolean busy=new AtomicBoolean();
    private volatile Options options;
    private volatile String status="Starting";
    private volatile boolean stopped;
    private volatile Path pending;
    private BukkitTask timer;
    Updates(CrAntiCheat p){
        plugin=p;data=p.getDataFolder().toPath().toAbsolutePath().normalize();
        plugins=data.getParent();folder=p.getServer().getUpdateFolderFile().toPath().toAbsolutePath().normalize();
        current=p.getDescription().getVersion();
    }
    void schedule(Options o){
        if(timer!=null)timer.cancel();
        options=o;
        if(pending==null)status=o.enabled?"Scheduled":"Disabled";
        if(o.enabled)timer=plugin.getServer().getScheduler().runTaskTimer(plugin,()->request(o.download),100L,o.hours*72000L);
    }
    void close(){stopped=true;if(timer!=null)timer.cancel();}
    String status(){return current+" • "+(options.beta?"beta":"stable")+" • "+status;}
    String request(boolean download){
        Options o=options;
        if(stopped||!o.enabled)return "Updater disabled";
        if(pending!=null&&Files.isRegularFile(pending))return status;
        if(!busy.compareAndSet(false,true))return "Update check already running";
        status="Checking GitHub";
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin,()->{
            try{
                var meta=JsonParser.parseString(new String(get(API,512000),StandardCharsets.UTF_8)).getAsJsonObject();
                if(meta.get("id").getAsLong()!=1499113681L || !REPO.equals(meta.get("full_name").getAsString()))
                    throw new IOException("Repository identity mismatch");
                Release r=select(new String(get(API+"/releases?per_page=30",4000000),StandardCharsets.UTF_8),current,o.beta);
                if(stopped||options!=o)return;
                if(r==null)status="Up to date";
                else if(!download)status="Available "+r.version;
                else{
                    byte[] sums=get(r.sums.url,65536), jar=get(r.jar.url,LIMIT);
                    if(stopped||options!=o)return;
                    Path dest=stage(plugins,data,folder,current,r,jar,sums);
                    pending=dest;
                    status="Verified "+r.version+" staged in "+dest.getParent().getFileName()+". Restart required.";
                }
                plugin.getLogger().info(status);
            }catch(Exception e){
                if(options==o&&!stopped){
                    status="Update stopped: "+(e.getClass()==IOException.class?e.getMessage():e.getClass().getSimpleName());
                    plugin.getLogger().warning(status);
                }
            }finally{busy.set(false);}
        });
        return "Checking asynchronously. See /crac update status";
    }
}
