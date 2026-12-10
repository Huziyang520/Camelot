package com.camelot.fabric;

import com.camelot.Camelot;
import com.camelot.config.CamelotConfig;
import com.camelot.config.CamelotConfigs;
import com.camelot.config.ConfigEnums;
import com.camelot.config.ConfigOption;
import com.camelot.config.ConfigScope;
import com.camelot.config.ConfigSchema;
import com.camelot.io.Toml;
import fuzs.forgeconfigapiport.fabric.api.v6.ConfigRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fabric registration through Forge Config API Port, so the loader's native configuration screen can render it.
 *
 * <p>Mirrors the NeoForge path: one spec per config file, bound to the same schema-driven accessors.
 */
public final class FabricConfigs {

    private FabricConfigs() {
    }

    public static void register(CamelotConfig... configs) {
        if (configs.length == 0) {
            return;
        }
        Path dir = FabricLoader.getInstance().getConfigDir();
        String namespace = configs[0].namespace();
        boolean client = isClient();
        List<String> fileNames = new ArrayList<>();
        for (CamelotConfig config : configs) {
            if (config.scope() == ConfigScope.CLIENT && !client) {
                continue;
            }
            String fileName = config.schema().fileName();
            Map<String, Object> legacy = readLegacy(config, fileName, dir);
            ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
            Map<String, ModConfigSpec.ConfigValue<?>> entries = new LinkedHashMap<>();
            Map<String, Class<? extends Enum>> enums = new LinkedHashMap<>();
            defineAll(builder, config.schema(), entries, enums);
            ModConfigSpec spec = builder.build();
            FcapConfigStore store = new FcapConfigStore(spec, entries, config.schema(), enums);
            config.bind(store);
            CamelotConfigs.register(config);
            ConfigRegistry.INSTANCE.register(namespace, type(config.scope()), spec, fileName);
            config.load();
            if (legacy != null && store.ready()) {
                for (Map.Entry<String, Object> entry : legacy.entrySet()) {
                    config.set(entry.getKey(), entry.getValue());
                }
                config.save();
                store.persist();
            }
            fileNames.add(fileName);
        }
        deleteLegacy(namespace, fileNames, dir);
        if (client) {
            FcapConfigScreens.install(namespace);
        }
    }

    /**
     * Forge Config API Port mirrors NeoForge's config types: common files use the local type, which loads at
     * startup and stays editable from the main menu; only server-scope files use the synced type.
     */
    private static ModConfig.Type type(ConfigScope scope) {
        return switch (scope) {
            case CLIENT -> ModConfig.Type.CLIENT;
            case SERVER -> ModConfig.Type.SYNCED;
            default -> ModConfig.Type.LOCAL;
        };
    }

    private static boolean isClient() {
        try {
            Class.forName("net.minecraft.client.Minecraft");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private static void defineAll(ModConfigSpec.Builder builder, ConfigSchema schema,
                                  Map<String, ModConfigSpec.ConfigValue<?>> entries,
                                  Map<String, Class<? extends Enum>> enums) {
        for (ConfigOption option : schema.options()) {
            if (option.comment() != null) {
                builder.comment(option.comment());
            }
            builder.translation(schema.labelKey(option));
            Class<? extends Enum> enumType = ConfigEnums.of(schema.namespace(), option.key(), option.enumType());
            if (enumType != null) {
                enums.put(option.key(), enumType);
            }
            entries.put(option.key(), define(builder, option, enumType));
        }
    }

    @SuppressWarnings("unchecked")
    private static ModConfigSpec.ConfigValue<?> define(ModConfigSpec.Builder builder, ConfigOption option,
                                                       Class<? extends Enum> enumType) {
        switch (option.type()) {
            case BOOLEAN:
                // Primitive overloads return BooleanValue / IntValue / DoubleValue; the generic one returns a
                // plain ConfigValue, which the native screen cannot render.
                return builder.define(option.key(), ((Boolean) option.defaultValue()).booleanValue());
            case SWITCH:
                return builder.define(option.key(), (Integer) option.defaultValue() != 0);
            case INT:
                return builder.defineInRange(option.key(), (Integer) option.defaultValue(),
                        (int) option.min(), (int) option.max());
            case DOUBLE:
                return builder.defineInRange(option.key(), (Double) option.defaultValue(),
                        option.min(), option.max());
            case SELECT:
                return builder.defineEnum(option.key(),
                        Enum.valueOf(enumType, (String) option.defaultValue()));
            case STRING_LIST:
                return builder.defineList(option.key(), (List<String>) option.defaultValue(),
                        () -> "", element -> element instanceof String);
            default:
                throw new IllegalArgumentException("Unsupported option type: " + option.type());
        }
    }

    /**
     * Reads the file written by the previous TOML store, so upgrading keeps the user's values.
     *
     * <p>Forge Config API Port writes its own layout into the same file name, so the old content has to be
     * captured before the spec loads and rewrites it.
     */
    private static Map<String, Object> readLegacy(CamelotConfig config, String fileName, Path dir) {
        Path file = dir.resolve(fileName);
        if (!Files.exists(file)) {
            return null;
        }
        try {
            Map<String, Object> parsed = Toml.parse(Files.readString(file));
            Map<String, Object> values = new LinkedHashMap<>();
            for (ConfigOption option : config.schema().options()) {
                Object raw = parsed.get(option.key());
                if (raw == null && option.legacyKey() != null) {
                    raw = parsed.get(option.legacyKey());
                }
                if (raw != null) {
                    values.put(option.key(), raw);
                }
            }
            return values;
        } catch (Exception e) {
            Camelot.LOG.error("Failed to read {}", file, e);
            return null;
        }
    }

    private static void deleteLegacy(String namespace, List<String> written, Path dir) {
        boolean imported = written.stream().anyMatch(name -> Files.exists(dir.resolve(name)));
        if (!imported) {
            return;
        }
        try {
            Files.deleteIfExists(dir.resolve(namespace + ".toml"));
        } catch (Exception ignored) {

        }
    }
}
