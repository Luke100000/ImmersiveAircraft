package immersive_aircraft.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import immersive_aircraft.Main;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

final class JsonLoading {
    private JsonLoading() {
    }

    /**
     * Reads every {@code data/<namespace>/<directory>/*.json} file into a map keyed by its id.
     * Files that fail to parse are logged and skipped.
     */
    static Map<ResourceLocation, JsonElement> scan(ResourceManager manager, String directory) {
        FileToIdConverter lister = FileToIdConverter.json(directory);
        Map<ResourceLocation, JsonElement> out = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> entry : lister.listMatchingResources(manager).entrySet()) {
            ResourceLocation id = lister.fileToId(entry.getKey());
            try (Reader reader = entry.getValue().openAsReader()) {
                out.put(id, JsonParser.parseReader(reader));
            } catch (Exception exception) {
                Main.LOGGER.error("Couldn't parse data file {} from {}: {}", id, entry.getKey(), exception.getMessage());
            }
        }
        return out;
    }
}
