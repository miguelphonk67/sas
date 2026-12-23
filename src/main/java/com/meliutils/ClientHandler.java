package com.meliutils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWWindowCloseCallback;
import org.lwjgl.glfw.GLFWWindowCloseCallbackI;

/** Lado cliente de /ragelock: bloquea Escape (menu de pausa) y el cierre de ventana mientras esta activo. */
@Mod.EventBusSubscriber(modid = MeliUtils.MODID, value = Dist.CLIENT)
public class ClientHandler {
    private static volatile boolean locked = false;
    private static GLFWWindowCloseCallback closeCallback;

    public static void setLocked(boolean value) {
        locked = value;
        Minecraft mc = Minecraft.getInstance();
        if (value && mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening e) {
        if (locked && e.getNewScreen() instanceof PauseScreen) {
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (!locked) {
            return;
        }
        long h = Minecraft.getInstance().getWindow().getWindow();
        if (GLFW.glfwWindowShouldClose(h)) {
            GLFW.glfwSetWindowShouldClose(h, false);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        locked = false;
    }

    @Mod.EventBusSubscriber(modid = MeliUtils.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ModBus {
        @SubscribeEvent
        public static void clientSetup(FMLClientSetupEvent e) {
            e.enqueueWork(() -> {
                long h = Minecraft.getInstance().getWindow().getWindow();
                GLFWWindowCloseCallback[] prev = new GLFWWindowCloseCallback[1];
                closeCallback = GLFWWindowCloseCallback.create(w -> {
                    if (locked) {
                        GLFW.glfwSetWindowShouldClose(w, false);
                    } else if (prev[0] != null) {
                        prev[0].invoke(w);
                    }
                });
                prev[0] = GLFW.glfwSetWindowCloseCallback(h, (GLFWWindowCloseCallbackI) closeCallback);
            });
        }
    }
}
