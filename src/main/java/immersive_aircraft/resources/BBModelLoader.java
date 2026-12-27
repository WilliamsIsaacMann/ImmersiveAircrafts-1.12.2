package immersive_aircraft.resources;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.resources.bbmodel.BBModel;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * 1.12.2 port of upstream BBModelLoader. 1.12.2 has no SimplePreparableReloadListener,
 * so models are loaded eagerly into the static MODELS map via {@link #load()}.
 * Keeps upstream PATH_PREFIX_LENGTH = 8 ("objects/") and PATH_SUFFIX_LENGTH = 8 (".bbmodel").
 */
public class BBModelLoader {
    private static final Logger LOGGER = LogManager.getLogger();

    protected static final int PATH_SUFFIX_LENGTH = 8;
    protected static final int PATH_PREFIX_LENGTH = 8;

    public static final Map<ResourceLocation, BBModel> MODELS = new HashMap<>();

    private static final String ASSETS_PREFIX = "assets/";
    private static final String OBJECTS_PREFIX = "objects/";
    private static final String MODEL_SUFFIX = ".bbmodel";
    private static final String DEFAULT_NAMESPACE = "immersive_aircraft";
    private static final String MODEL_DIRECTORY = ASSETS_PREFIX + DEFAULT_NAMESPACE + "/" + OBJECTS_PREFIX;

    /** Fallback names when the classloader cannot enumerate a directory (e.g. custom VFS). */
    private static final String[] FALLBACK_MODELS = {
            "biplane", "airship", "bamboo_hopper", "bomb_bay", "cargo_airship",
            "gyrodyne", "heavy_crossbow", "quadrocopter", "rotary_cannon", "telescope", "warship"
    };

    public static void load() {
        MODELS.clear();
        Gson gson = new Gson();
        ClassLoader loader = BBModelLoader.class.getClassLoader();
        Set<String> names = new HashSet<>();

        try {
            Enumeration<URL> directories = loader.getResources(MODEL_DIRECTORY);
            while (directories.hasMoreElements()) {
                URL directory = directories.nextElement();
                collectFileNames(directory, names);
            }
        } catch (Exception e) {
            LOGGER.error("Couldn't enumerate BBModel resources", e);
        }

        if (names.isEmpty()) {
            for (String name : FALLBACK_MODELS) {
                names.add(name + MODEL_SUFFIX);
            }
        }

        for (String fileName : names) {
            if (!fileName.endsWith(MODEL_SUFFIX)) continue;
            String baseName = fileName.substring(0, fileName.length() - PATH_SUFFIX_LENGTH);
            ResourceLocation id = new ResourceLocation(DEFAULT_NAMESPACE, baseName);
            try (InputStream stream = loader.getResourceAsStream(MODEL_DIRECTORY + fileName)) {
                if (stream == null) continue;
                JsonObject json = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                MODELS.put(id, new BBModel(json, id));
            } catch (Exception e) {
                LOGGER.error("Couldn't parse BBModel {}", id, e);
            }
        }
    }

    /** Parses a single BBModel from a stream; identical to upstream Gson construction. */
    public static BBModel load(InputStream stream, ResourceLocation id) {
        JsonObject json = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        return new BBModel(json, id);
    }

    /** Builds the resource ID from a path relative to assets/&lt;namespace&gt;/, e.g. "objects/biplane.bbmodel". */
    public static ResourceLocation idFromResourcePath(String namespace, String relativePath) {
        String path = relativePath;
        if (path.startsWith(ASSETS_PREFIX)) {
            path = path.substring(ASSETS_PREFIX.length());
            int slash = path.indexOf('/');
            if (slash >= 0) {
                namespace = path.substring(0, slash);
                path = path.substring(slash + 1);
            }
        }
        if (path.startsWith(OBJECTS_PREFIX)) {
            path = path.substring(PATH_PREFIX_LENGTH);
        }
        if (path.endsWith(MODEL_SUFFIX)) {
            path = path.substring(0, path.length() - PATH_SUFFIX_LENGTH);
        }
        return new ResourceLocation(namespace, path);
    }

    private static void collectFileNames(URL directory, Set<String> names) {
        String protocol = directory.getProtocol();
        if ("file".equals(protocol)) {
            try {
                File dir = new File(directory.toURI());
                File[] files = dir.listFiles();
                if (files != null) {
                    for (File file : files) {
                        if (file.isFile() && file.getName().endsWith(MODEL_SUFFIX)) {
                            names.add(file.getName());
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Couldn't list BBModel directory {}", directory, e);
            }
        } else if ("jar".equals(protocol)) {
            try {
                URLConnection connection = directory.openConnection();
                if (connection instanceof JarURLConnection) {
                    JarFile jar = ((JarURLConnection) connection).getJarFile();
                    Enumeration<JarEntry> entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        String entry = entries.nextElement().getName();
                        if (entry.startsWith(MODEL_DIRECTORY) && entry.endsWith(MODEL_SUFFIX)) {
                            String name = entry.substring(MODEL_DIRECTORY.length());
                            if (!name.contains("/")) {
                                names.add(name);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.error("Couldn't list BBModels in jar {}", directory, e);
            }
        }
    }

    public static List<ResourceLocation> getModelIds() {
        return new ArrayList<>(MODELS.keySet());
    }
}
