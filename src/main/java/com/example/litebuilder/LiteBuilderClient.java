package com.example.litebuilder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public class LiteBuilderClient implements ClientModInitializer {
    private static KeyBinding toggleKey;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.litebuilder.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_M, "category.litebuilder"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.wasPressed()) toggle(client);
            Builder.tick(client);
        });
    }

    private static void say(MinecraftClient mc, String msg) {
        if (mc.player != null) mc.player.sendMessage(Text.literal("[LiteBuilder] " + msg), false);
    }

    private static void toggle(MinecraftClient mc) {
        if (mc.player == null) return;

        if (Builder.isRunning()) {
            Builder.stop();
            say(mc, "Zatrzymano.");
            return;
        }

        Path dir = FabricLoader.getInstance().getGameDir().resolve("schematics");
        try (Stream<Path> files = Files.exists(dir) ? Files.list(dir) : Stream.<Path>empty()) {
            Optional<Path> newest = files
                .filter(f -> f.toString().endsWith(".litematic"))
                .max((a, b) -> Long.compare(a.toFile().lastModified(), b.toFile().lastModified()));
            if (newest.isEmpty()) {
                say(mc, "Brak plikow .litematic w folderze: " + dir);
                return;
            }
            List<LitematicLoader.Entry> entries = LitematicLoader.load(newest.get(), mc.player.getBlockPos());
            Builder.start(entries);
            say(mc, "Buduje: " + newest.get().getFileName() + " (" + entries.size()
                + " blokow). Chodz wokol budowy. M = stop.");
        } catch (Exception e) {
            say(mc, "Blad: " + e);
        }
    }
                               }
