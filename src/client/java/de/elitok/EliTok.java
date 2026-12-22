package de.elitok;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class EliTok implements ClientModInitializer {
    public static final Browser BROWSER = new Browser();

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("elitok", "main"));
        Overlay.load();
        KeyMapping toggle = key("toggle", GLFW.GLFW_KEY_K, category);
        KeyMapping edit = key("edit", GLFW.GLFW_KEY_J, category);
        KeyMapping up = key("up", GLFW.GLFW_KEY_UP, category);
        KeyMapping down = key("down", GLFW.GLFW_KEY_DOWN, category);
        KeyMapping back = key("back", GLFW.GLFW_KEY_LEFT, category);
        KeyMapping forward = key("forward", GLFW.GLFW_KEY_RIGHT, category);
        KeyMapping pause = key("pause", GLFW.GLFW_KEY_R, category);
        KeyMapping mute = key("mute", GLFW.GLFW_KEY_V, category);
        KeyMapping bigger = key("bigger", GLFW.GLFW_KEY_KP_ADD, category);
        KeyMapping smaller = key("smaller", GLFW.GLFW_KEY_KP_SUBTRACT, category);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (toggle.consumeClick()) {
                if (Overlay.visible) Overlay.hide();
                else Overlay.show();
            }
            while (edit.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new EliTokScreen());
            }
            if (!Overlay.visible) return;
            while (up.consumeClick()) BROWSER.key("ArrowUp", 38);
            while (down.consumeClick()) BROWSER.key("ArrowDown", 40);
            while (back.consumeClick()) BROWSER.onVideo("v.currentTime-=5");
            while (forward.consumeClick()) BROWSER.onVideo("v.currentTime+=5");
            while (pause.consumeClick()) BROWSER.onVideo("v.paused?v.play():v.pause()");
            while (mute.consumeClick()) BROWSER.onVideo("v.muted=!v.muted");
            while (bigger.consumeClick()) { Overlay.resize(20); Overlay.save(); }
            while (smaller.consumeClick()) { Overlay.resize(-20); Overlay.save(); }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("elitok", "overlay"), (g, tick) -> {
            if (Overlay.visible && !(Minecraft.getInstance().screen instanceof EliTokScreen)) Overlay.draw(g);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> BROWSER.close());
    }

    private static KeyMapping key(String name, int code, KeyMapping.Category category) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.elitok." + name, InputConstants.Type.KEYSYM, code, category));
    }
}
