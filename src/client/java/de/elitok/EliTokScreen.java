package de.elitok;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;


public class EliTokScreen extends Screen {
    private boolean typing, dragged;

    public EliTokScreen() {
        super(Component.literal("EliTok"));
    }

    @Override
    protected void init() {
        Overlay.show();
    }

    // Kein Weichzeichnen, damit man das Spiel dahinter sieht
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Overlay.draw(g);
        String help = typing ? "Tippmodus: TAB beendet ihn"
                : "Ziehen: bewegen  Mausrad: Größe  Klick: TikTok  TAB: Tippen  ESC: weiterspielen";
        g.drawCenteredString(font, help, width / 2, height - 12, 0xFFFFFFFF);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        Browser b = EliTok.BROWSER;
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            typing = !typing;
            return true;
        }
        if (typing) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) b.key("Backspace", 8);
            if (key == GLFW.GLFW_KEY_ENTER) b.key("Enter", 13);
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_UP -> b.key("ArrowUp", 38);
            case GLFW.GLFW_KEY_DOWN -> b.key("ArrowDown", 40);
            case GLFW.GLFW_KEY_LEFT -> b.onVideo("v.currentTime-=5");
            case GLFW.GLFW_KEY_RIGHT -> b.onVideo("v.currentTime+=5");
            case GLFW.GLFW_KEY_SPACE -> b.onVideo("v.paused?v.play():v.pause()");
            case GLFW.GLFW_KEY_M -> b.onVideo("v.muted=!v.muted");
            // Plus/Minus auf deutscher Tastatur sowie Nummernblock
            case GLFW.GLFW_KEY_RIGHT_BRACKET, GLFW.GLFW_KEY_KP_ADD -> b.onVideo("v.muted=false;v.volume=Math.min(1,v.volume+0.1)");
            case GLFW.GLFW_KEY_SLASH, GLFW.GLFW_KEY_KP_SUBTRACT -> b.onVideo("v.volume=Math.max(0,v.volume-0.1)");
            case GLFW.GLFW_KEY_L -> b.js("document.querySelector('[data-e2e=like-icon]')?.closest('button')?.click()");
            default -> {
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (typing) EliTok.BROWSER.type(event.codepointAsString());
        return true;
    }

    private boolean inside(double mx, double my) {
        return mx >= Overlay.x && my >= Overlay.y && mx < Overlay.x + Overlay.width() && my < Overlay.y + Overlay.height;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        dragged = false;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragged || inside(event.x(), event.y())) {
            dragged = true;
            Overlay.x += dx;
            Overlay.y += dy;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!dragged && inside(event.x(), event.y())) {
            EliTok.BROWSER.click((int) ((event.x() - Overlay.x) * Browser.WIDTH / Overlay.width()),
                    (int) ((event.y() - Overlay.y) * Browser.HEIGHT / Overlay.height));
        }
        dragged = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        Overlay.resize((int) Math.signum(sy) * 15);
        return true;
    }

    @Override
    public void removed() {
        Overlay.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
