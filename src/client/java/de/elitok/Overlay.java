package de.elitok;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;

/** Das TikTok-Fenster: Position, Größe und Bild. */
public class Overlay {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("elitok", "frame");
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("elitok.txt");

    public static boolean visible;
    public static double x = 8, y = 8;
    public static int height = 200;
    private static DynamicTexture texture;
    private static int texW, texH;

    public static int width() {
        return height * Browser.WIDTH / Browser.HEIGHT;
    }

    public static void show() {
        visible = true;
        EliTok.BROWSER.start();
        EliTok.BROWSER.onVideo("v.play()");
    }

    public static void hide() {
        visible = false;
        EliTok.BROWSER.onVideo("v.pause()");
    }

    public static void resize(int step) {
        var window = Minecraft.getInstance().getWindow();
        height = Math.max(80, Math.min(window.getGuiScaledHeight(), height + step));
        clamp();
    }

    private static void clamp() {
        var window = Minecraft.getInstance().getWindow();
        x = Math.max(0, Math.min(window.getGuiScaledWidth() - width(), x));
        y = Math.max(0, Math.min(window.getGuiScaledHeight() - height, y));
    }

    public static void draw(GuiGraphics g) {
        update();
        clamp();
        int px = (int) x, py = (int) y;
        g.fill(px - 1, py - 1, px + width() + 1, py + height + 1, 0xFF000000);
        if (texture != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, ID, px, py, 0, 0, width(), height, texW, texH, texW, texH);
        } else {
            var font = Minecraft.getInstance().font;
            g.drawString(font, EliTok.BROWSER.status, px + 4, py + 4, 0xFFFFFFFF);
        }
    }

    private static void update() {
        Browser.Frame f = EliTok.BROWSER.takeFrame();
        if (f == null) return;
        if (texture == null || f.width() != texW || f.height() != texH) {
            texture = new DynamicTexture(() -> "elitok", f.width(), f.height(), false);
            Minecraft.getInstance().getTextureManager().register(ID, texture);
            texW = f.width();
            texH = f.height();
        }
        NativeImage pixels = texture.getPixels();
        for (int py = 0; py < texH; py++)
            for (int px = 0; px < texW; px++) pixels.setPixel(px, py, f.argb()[py * texW + px]);
        texture.upload();
    }

    public static void load() {
        try {
            String[] s = Files.readString(CONFIG).trim().split(" ");
            x = Double.parseDouble(s[0]);
            y = Double.parseDouble(s[1]);
            height = Integer.parseInt(s[2]);
        } catch (Exception ignored) {
        }
    }

    public static void save() {
        try {
            Files.writeString(CONFIG, x + " " + y + " " + height);
        } catch (Exception ignored) {
        }
    }
}
