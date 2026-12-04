package dev.rylex.nep.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.rylex.nep.Nep;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = Nep.MOD_ID, value = Dist.CLIENT)
public final class GuiTheme {
    public record ButtonColours(
            int shadow, int face, int faceHover, int highlight, int glyph, int glyphHover, int disabledOverlay) {}

    private static final String FOLDER = "gui_theme";
    private static final String BUTTONS = "buttons";

    private static final ButtonColours DEFAULT_BUTTONS =
            new ButtonColours(0xFF2E271C, 0xFF8A8172, 0xFFB09A72, 0xFFE6DDC6, 0xFF3A2E1C, 0xFF8C2A2A, 0x80CBBE9E);

    private static volatile Map<String, JsonObject> screens = Map.of();
    private static volatile ButtonColours buttons = DEFAULT_BUTTONS;

    private GuiTheme() {}

    public static int label(String screen, int fallback) {
        return read(screen, "label", fallback);
    }

    public static int readout(String screen, int fallback) {
        return read(screen, "readout", fallback);
    }

    public static int colour(String screen, String key, int fallback) {
        JsonObject root = screens.get(screen);
        if (root == null || !root.has("colours") || !root.get("colours").isJsonObject()) {
            return fallback;
        }
        return parse(root.getAsJsonObject("colours").get(key), fallback);
    }

    public static ButtonColours buttons() {
        return buttons;
    }

    private static int read(String screen, String key, int fallback) {
        JsonObject root = screens.get(screen);
        return root == null ? fallback : parse(root.get(key), fallback);
    }

    private static int parse(JsonElement element, int fallback) {
        if (element == null || !element.isJsonPrimitive()) {
            return fallback;
        }
        String text = element.getAsString().trim();
        if (text.startsWith("#")) {
            text = text.substring(1);
        }
        try {
            if (text.length() == 6) {
                return Integer.parseInt(text, 16);
            }
            if (text.length() == 8) {
                return (int) Long.parseLong(text, 16);
            }
        } catch (NumberFormatException ignored) {
            return fallback;
        }
        return fallback;
    }

    private static int argb(JsonObject root, String key, int fallback) {
        JsonElement element = root.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            return fallback;
        }
        String text = element.getAsString().trim().replace("#", "");
        if (!text.matches("[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8}")) {
            return fallback;
        }
        int value = parse(element, fallback);
        return text.length() == 8 ? value : 0xFF000000 | value;
    }

    private static void reload(ResourceManager manager) {
        Map<String, JsonObject> loaded = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> entry : manager.listResources(
                        FOLDER, id -> id.getPath().endsWith(".json"))
                .entrySet()) {
            ResourceLocation id = entry.getKey();
            if (!id.getNamespace().equals(Nep.MOD_ID)) {
                continue;
            }
            String path = id.getPath();
            String name = path.substring(FOLDER.length() + 1, path.length() - ".json".length());
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonElement parsed = JsonParser.parseReader(reader);
                if (parsed.isJsonObject()) {
                    loaded.put(name, parsed.getAsJsonObject());
                }
            } catch (IOException | RuntimeException error) {
                Nep.LOGGER.warn("Could not read gui theme {}", id, error);
            }
        }
        JsonObject button = loaded.remove(BUTTONS);
        screens = Map.copyOf(loaded);
        buttons = button == null ? DEFAULT_BUTTONS : readButtons(button);
    }

    private static ButtonColours readButtons(JsonObject root) {
        ButtonColours base = DEFAULT_BUTTONS;
        return new ButtonColours(
                argb(root, "shadow", base.shadow()),
                argb(root, "face", base.face()),
                argb(root, "face_hover", base.faceHover()),
                argb(root, "highlight", base.highlight()),
                argb(root, "glyph", base.glyph()),
                argb(root, "glyph_hover", base.glyphHover()),
                argb(root, "disabled_overlay", base.disabledOverlay()));
    }

    @SubscribeEvent
    static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) GuiTheme::reload);
    }
}
