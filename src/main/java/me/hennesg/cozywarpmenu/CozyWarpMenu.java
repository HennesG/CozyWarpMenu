package me.hennesg.cozywarpmenu;

import com.mojang.blaze3d.platform.InputConstants;
import me.hennesg.cozywarpmenu.config.CozyConfig;
import me.hennesg.cozywarpmenu.layout.Layouts;
import me.hennesg.cozywarpmenu.render.gui.Ui;
import me.hennesg.cozywarpmenu.screen.SettingsScreen;
import me.hennesg.cozywarpmenu.screen.WarpMenuScreen;
import me.hennesg.cozywarpmenu.skyblock.SkyblockInfo;
import me.hennesg.cozywarpmenu.ui.theme.ThemeManager;
import me.hennesg.cozywarpmenu.warp.MenuReplacer;
import me.hennesg.cozywarpmenu.warp.Warps;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.Identifier;

public final class CozyWarpMenu implements ClientModInitializer {

    public static final String MOD_ID = "cozywarpmenu";

    private static KeyMapping openKey;
    /** Screens opened from a chat command must wait until the chat screen has closed. */
    private static Screen pendingScreen;
    private static int ticks;

    @Override
    public void onInitializeClient() {
        Ui.init();
        CozyConfig.load();
        ThemeManager.init(CozyConfig.get().theme);
        if (!ThemeManager.currentId().equals(CozyConfig.get().theme)) {
            CozyConfig.get().theme = ThemeManager.currentId();
            CozyConfig.save();
        }

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "keys"));
        openKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.cozywarpmenu.open", InputConstants.UNKNOWN.getValue(), category));

        MenuReplacer.register();
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) Warps.onChat(message);
        });
        ClientTickEvents.END_CLIENT_TICK.register(CozyWarpMenu::tick);
        registerCommands();
    }

    private static void tick(Minecraft mc) {
        if (++ticks % 20 == 0) SkyblockInfo.update(mc);
        if (pendingScreen != null && mc.gui.screen() == null) {
            Screen s = pendingScreen;
            pendingScreen = null;
            mc.setScreenAndShow(s);
        }
        while (openKey.consumeClick()) {
            if (mc.gui.screen() == null) Warps.openFromHotkey();
        }
    }

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommands.literal(MOD_ID)
                        .executes(ctx -> {
                            pendingScreen = new SettingsScreen(null);
                            return 1;
                        })
                        .then(ClientCommands.literal("preview").executes(ctx -> {
                            Layouts.clear();
                            pendingScreen = new WarpMenuScreen(Layouts.OVERWORLD, null);
                            return 1;
                        }))
                        .then(ClientCommands.literal("rift").executes(ctx -> {
                            Layouts.clear();
                            pendingScreen = new WarpMenuScreen(Layouts.RIFT, null);
                            return 1;
                        }))));
    }
}
