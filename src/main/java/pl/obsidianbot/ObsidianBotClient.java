package pl.obsidianbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class ObsidianBotClient implements ClientModInitializer {
    private static KeyBinding menuKey, toggleKey;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.obsidianbot.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.obsidianbot"));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.obsidianbot.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.obsidianbot"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menuKey.wasPressed()) {
                if (mc.player != null && mc.currentScreen == null) mc.setScreen(new BotScreen());
            }
            while (toggleKey.wasPressed()) {
                if (mc.player != null) ObsidianBot.INSTANCE.toggle(mc);
            }
            ObsidianBot.INSTANCE.tick(mc);
        });
    }
}
