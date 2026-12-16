package dev.pdfix;

import java.io.File;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;

record Settings(boolean enabled, int duration, boolean refresh, boolean portals, boolean skipCooldown,
                boolean skipMinecartCooldown,
                Filter<EntityType> types, Filter<String> worlds, int limit, int warn,
                boolean debug, boolean warnings) {
    record Filter<T>(String mode, Set<T> white, Set<T> black) {
        boolean accepts(T t) {
            return switch (mode) {
                case "all" -> true;
                case "whitelist" -> white.contains(t);
                default -> !black.contains(t);
            };
        }
    }
    static Settings read(File file) throws Exception {
        var y = new YamlConfiguration();
        y.load(file);
        var p = new Parser(y);
        int limit = p.number("performance.max-protected-entities", 200000);
        return new Settings(p.flag("enabled"), p.number("protection.duration-ticks",72000),
            p.flag("protection.refresh-on-reentry"), p.flag("portals.nether-portal"),
            y.contains("portals.skip-mob-cooldown") && p.flag("portals.skip-mob-cooldown"),
            y.contains("portals.skip-minecart-cooldown") && p.flag("portals.skip-minecart-cooldown"),
            new Filter<>(p.mode("entities"), p.types("whitelist"), p.types("blacklist")),
            new Filter<>(p.mode("worlds"), p.list("worlds.whitelist"), p.list("worlds.blacklist")),
            limit, p.number("performance.warning-threshold",limit),
            p.flag("logging.debug"), p.flag("logging.log-warnings"));
    }
    private record Parser(YamlConfiguration y) {
        boolean flag(String k) {
            if (!y.isBoolean(k)) throw new IllegalArgumentException(k+" must be boolean");
            return y.getBoolean(k);
        }
        int number(String k,int max) {
            int n = y.getInt(k);
            if (!y.isInt(k) || n<1 || n>max) throw new IllegalArgumentException(k+" expected 1.."+max);
            return n;
        }
        String mode(String k) {
            String m = y.getString(k+".mode","");
            if (m.equals("whitelist") || m.equals("blacklist") || (k.equals("worlds") && m.equals("all"))) return m;
            throw new IllegalArgumentException("Invalid "+k+".mode: "+m);
        }
        Set<String> list(String k) {
            if (!y.isList(k)) throw new IllegalArgumentException(k+" expected list");
            Set<String> names = new HashSet<>();
            for (Object o : y.getList(k)) {
                if (!(o instanceof String s) || s.isBlank()) throw new IllegalArgumentException(k+" expected names");
                names.add(s);
            }
            return Set.copyOf(names);
        }
        Set<EntityType> types(String key) {
            var result = EnumSet.noneOf(EntityType.class);
            for (String name : list("entities."+key)) {
                EntityType type = EntityType.valueOf(name.toUpperCase(Locale.ROOT));
                Class<? extends Entity> entityClass = type.getEntityClass();
                if (entityClass == null || (!Mob.class.isAssignableFrom(entityClass)
                        && !Minecart.class.isAssignableFrom(entityClass))) {
                    throw new IllegalArgumentException("Expected a mob or minecart type: " + name);
                }
                result.add(type);
            }
            return Set.copyOf(result);
        }
    }
}
