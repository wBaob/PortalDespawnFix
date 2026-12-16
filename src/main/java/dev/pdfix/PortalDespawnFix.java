package dev.pdfix;

import com.destroystokyo.paper.event.entity.*;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import java.io.File;
import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class PortalDespawnFix extends JavaPlugin implements Listener {
    private static final String PREFIX = "portaldespawnfix.";
    private static final List<String> COMMANDS = List.of("help","status","reload","enable","disable",
        "stats","debug","inspect","cleanup");
    private final Index index = new Index();
    private final Map<UUID,UUID> pending = new HashMap<>();
    private final Set<UUID> waitingForPortalExit = new HashSet<>();
    private NamespacedKey key;
    private Settings settings;
    private boolean enabled, debug;
    private long nextWarning;
    private Stats stats = new Stats();

    @Override public void onEnable() {
        saveDefaultConfig();
        key = new NamespacedKey(this,"until_v1");
        try { reloadSettings(); }
        catch (Exception ex) {
            getLogger().severe("New grants disabled: "+ex.getMessage());
            settings = new Settings(false,600,false,false,false,false,null,null,200000,200000,false,true);
        }
        getServer().getPluginManager().registerEvents(this,this);
    }

    private void reloadSettings() throws Exception {
        Settings next = Settings.read(new File(getDataFolder(),"config.yml"));
        settings = next;
        enabled = next.enabled();
        debug = next.debug();
        pending.clear();
        waitingForPortalExit.clear();
    }

    private long now() { return Bukkit.getWorlds().getFirst().getGameTime(); }
    private long until(Mob mob) {
        return mob.getPersistentDataContainer().getOrDefault(key,PersistentDataType.LONG,0L);
    }
    private void warn(String message) {
        long t = System.nanoTime();
        if (settings.warnings() && (nextWarning==0 || t-nextWarning>=0)) {
            getLogger().warning(message);
            nextWarning = t + 30_000_000_000L;
        }
    }
    private void limit() {
        stats.limits++;
        warn("Protection capacity reached. Excess arrivals use normal despawn.");
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void portal(EntityPortalEvent event) {
        Entity entity = event.getEntity();
        if (event.getPortalType() != PortalType.NETHER) return;
        if (!(entity instanceof Mob) && !(entity instanceof Minecart && settings.skipMinecartCooldown())) return;
        stats.seen++;
        UUID id = entity.getUniqueId();
        pending.remove(id);
        Location to = event.getTo();
        if (!enabled || !settings.portals() || to==null || to.getWorld()==null ||
            entity.getWorld()==to.getWorld() || !settings.types().accepts(entity.getType()) ||
            !settings.worlds().accepts(entity.getWorld().getName()) ||
            !settings.worlds().accepts(to.getWorld().getName())) {
            stats.skipped++;
            return;
        }
        if (pending.size()>=settings.limit()) {
            limit();
            stats.skipped++;
            return;
        }
        pending.put(id,to.getWorld().getUID());
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void added(EntityAddToWorldEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Mob) && !(entity instanceof Minecart)) return;
        UUID target = pending.remove(entity.getUniqueId());
        boolean grant = event.getWorld().getUID().equals(target);
        if (target!=null && !grant) stats.skipped++;
        boolean skipCooldown = entity instanceof Minecart ? settings.skipMinecartCooldown() : settings.skipCooldown();
        if (grant && skipCooldown && waitingForPortalExit.size() < settings.limit()) {
            waitingForPortalExit.add(entity.getUniqueId());
        }
        if (!(entity instanceof Mob mob) || (!grant && !mob.getPersistentDataContainer().has(key))) return;
        try { arrive(mob,grant); }
        catch (RuntimeException error) {
            stats.errors++;
            warn("Arrival failed: "+error);
        }
    }

    private void arrive(Mob mob, boolean grant) {
        UUID id = mob.getUniqueId();
        long time = now(), old = until(mob);
        if (old!=0 && (old<=time || old-time>72000)) {
            release(mob);
            stats.expired++;
            old = 0;
        }
        if (old==0 && (!grant || !mob.getRemoveWhenFarAway() || mob.customName()!=null)) {
            if (grant) stats.skipped++;
            return;
        }
        long end = grant ? Index.deadline(old,time,settings.duration(),settings.refresh()) : old;
        if (!index.put(id,end,settings.limit())) {
            limit();
            if (old!=0) release(mob);
            if (grant) stats.skipped++;
            return;
        }
        if (end!=old) mob.getPersistentDataContainer().set(key,PersistentDataType.LONG,end);
        if (mob.getRemoveWhenFarAway()) mob.setRemoveWhenFarAway(false);
        stats.peak = Math.max(stats.peak,index.size());
        if (index.size()==settings.warn()) warn("Loaded protection count: "+index.size());
        if (grant) {
            if (old==0) stats.granted++;
            else if (settings.refresh()) stats.renewed++;
            else stats.skipped++;
            if (debug) getLogger().info(id+" until "+end);
        }
    }

    private void release(Mob mob) {
        index.remove(mob.getUniqueId());
        if (until(mob)==0) return;
        if (mob.customName()==null && !mob.getRemoveWhenFarAway()) mob.setRemoveWhenFarAway(true);
        mob.getPersistentDataContainer().remove(key);
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void pickup(EntityPickupItemEvent event) {
        // Vanilla equipment pickup can claim the same persistence bit.
        if (event.getEntity() instanceof Mob mob && until(mob)!=0) {
            index.remove(mob.getUniqueId());
            mob.getPersistentDataContainer().remove(key);
        }
    }

    @EventHandler
    public void removed(EntityRemoveFromWorldEvent event) {
        if (event.getEntity() instanceof Mob mob) {
            index.remove(mob.getUniqueId());
        }
        if (event.getEntity() instanceof Mob || event.getEntity() instanceof Minecart) {
            waitingForPortalExit.remove(event.getEntity().getUniqueId());
        }
    }

    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void death(EntityDeathEvent event) {
        if (event.getEntity() instanceof Mob mob && until(mob)!=0) release(mob);
    }

    private int drain(long time) {
        int count = 0;
        Index.Entry e;
        while ((e=index.poll(time))!=null) {
            try {
                if (Bukkit.getEntity(e.id()) instanceof Mob mob && until(mob)==e.end()) {
                    release(mob);
                    count++;
                }
            } catch (RuntimeException ex) {
                stats.errors++;
                warn("Cleanup failed for "+e.id()+": "+ex);
            }
        }
        return count;
    }

    private boolean finishPortalExit(UUID id) {
        Entity entity = Bukkit.getEntity(id);
        if (entity == null || entity.isDead() || entity.getPortalCooldown() == 0) return true;
        var box = entity.getBoundingBox();
        World world = entity.getWorld();
        for (int x = (int)Math.floor(box.getMinX()); x < box.getMaxX(); x++) {
            for (int z = (int)Math.floor(box.getMinZ()); z < box.getMaxZ(); z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) return true;
                for (int y = (int)Math.floor(box.getMinY()); y < box.getMaxY(); y++) {
                    if (world.getBlockAt(x, y, z).getType() == Material.NETHER_PORTAL) return false;
                }
            }
        }
        entity.setPortalCooldown(0);
        return true;
    }

    @EventHandler
    public void tick(ServerTickEndEvent event) {
        stats.skipped += pending.size();
        if (!pending.isEmpty()) pending.clear();
        waitingForPortalExit.removeIf(this::finishPortalExit);
        stats.last = index.size()==0 ? 0 : drain(now());
        stats.expired += stats.last;
    }

    @Override public void onDisable() {
        pending.clear();
        waitingForPortalExit.clear();
        drain(Long.MAX_VALUE);
    }

    private boolean allowed(CommandSender s,String sub) {
        return sub.equals("help") || s.hasPermission(PREFIX+switch(sub) {
            case "enable","disable" -> "admin";
            default -> sub;
        });
    }
    private String status() {
        return "enabled="+enabled+" debug="+debug+" duration="+settings.duration()+
            " loaded="+index.size()+"/"+settings.limit()+" deadlines="+index.queued()+" pending="+pending.size();
    }
    @Override public boolean onCommand(CommandSender s,Command command,String label,String[] args) {
        String sub = args.length==0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        if (!COMMANDS.contains(sub) || !allowed(s,sub)) {
            s.sendMessage("Unknown or unauthorized command.");
            return true;
        }
        try {
            switch (sub) {
                case "reload" -> { reloadSettings(); s.sendMessage("Reloaded. "+status()); }
                case "enable","disable" -> {
                    enabled = sub.equals("enable");
                    pending.clear();
                    waitingForPortalExit.clear();
                    s.sendMessage(status());
                }
                case "status" -> s.sendMessage(status());
                case "cleanup" -> s.sendMessage("Released loaded mobs: "+drain(Long.MAX_VALUE));
                case "stats" -> {
                    if (args.length==2 && args[1].equals("reset")) {
                        stats = new Stats();
                        stats.peak = index.size();
                    }
                    s.sendMessage(status()+" "+stats);
                }
                case "debug" -> {
                    if (args.length!=2 || !List.of("on","off").contains(args[1]))
                        throw new IllegalArgumentException("debug on|off");
                    debug = args[1].equals("on");
                    s.sendMessage(status());
                }
                case "inspect" -> {
                    Entity entity = args.length==2 ? Bukkit.getEntity(UUID.fromString(args[1]))
                        : s instanceof Player p ? p.getTargetEntity(12) : null;
                    if (!(entity instanceof Mob m)) throw new IllegalArgumentException("Target a mob or supply a loaded mob UUID");
                    long left = Math.max(0,until(m)-now());
                    s.sendMessage(m.getType()+" "+m.getUniqueId()+" protected="+(left>0)+
                        " ticks="+left+" removeWhenFarAway="+m.getRemoveWhenFarAway());
                }
                default -> s.sendMessage("/pdfix "+String.join(" | ",COMMANDS)+" (stats [reset], debug on|off, inspect [uuid])");
            }
        } catch (Exception ex) { s.sendMessage("Error: "+ex.getMessage()); }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender s,Command command,String label,String[] a) {
        if (a.length==1) return COMMANDS.stream().filter(k->allowed(s,k) && k.startsWith(a[0])).toList();
        if (a.length!=2 || !allowed(s,a[0])) return List.of();
        return switch(a[0]) {
            case "stats" -> List.of("reset");
            case "debug" -> List.of("on","off");
            default -> List.of();
        };
    }

    private static final class Stats {
        long seen,granted,renewed,expired,skipped,limits,errors;
        int peak,last;
        public String toString() {
            return "portalEvents="+seen+" grants="+granted+" renewals="+renewed+" expired="+expired+
                " skipped="+skipped+" limits="+limits+" errors="+errors+" peak="+peak+" expiredLastTick="+last;
        }
    }
}
