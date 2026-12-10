package com.camelot.fabric;

import com.camelot.Camelot;
import com.camelot.ui.ConfigScreens;
import fuzs.forgeconfigapiport.fabric.api.v6.client.ConfigScreenFactoryRegistry;
import fuzs.forgeconfigapiport.fabric.fml.config.ModConfig;
import fuzs.forgeconfigapiport.fabric.neoforge.client.gui.ConfigurationScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

/**
 * Builds the loader's native configuration screen through Forge Config API Port.
 *
 * <p>Same shape as the NeoForge screen: players without gamemaster permission see the values but cannot edit them.
 */
final class FcapConfigScreens {

    private FcapConfigScreens() {
    }

    static void install(String namespace) {
        ModContainer container = FabricLoader.getInstance().getModContainer(namespace).orElse(null);
        if (container == null) {
            Camelot.LOG.error("No mod container for {}, config screen not registered", namespace);
            return;
        }
        ConfigScreens.register(namespace,
                parent -> new ConfigurationScreen(container, parent, FcapConfigScreens::section));
        try {
            ConfigScreenFactoryRegistry.INSTANCE.register(namespace,
                    (modContainer, parent) -> new ConfigurationScreen(modContainer, parent, FcapConfigScreens::section));
        } catch (Throwable t) {
            Camelot.LOG.warn("Config screen registry unavailable for {}", namespace, t);
        }
    }

    private static Screen section(ConfigurationScreen screen, ModConfig.Type type, ModConfig config, Component title) {
        return new LockedSection(screen, type, config, title);
    }

    static boolean canEdit() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null
                || minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    private static final class LockedSection extends ConfigurationScreen.ConfigurationSectionScreen {

        private final boolean locked = !canEdit();

        private LockedSection(Screen parent, ModConfig.Type type, ModConfig config, Component title) {
            super(parent, type, config, title, FcapConfigScreens::lockEntry);
        }

        @Override
        protected void setUndoButtonstate(boolean state) {
            super.setUndoButtonstate(!locked && state);
        }

        @Override
        protected void setResetButtonstate(boolean state) {
            super.setResetButtonstate(!locked && state);
        }
    }

    private static ConfigurationScreen.ConfigurationSectionScreen.Element lockEntry(
            ConfigurationScreen.ConfigurationSectionScreen.Context context, String key,
            ConfigurationScreen.ConfigurationSectionScreen.Element original) {
        if (original == null || canEdit()) {
            return original;
        }
        AbstractWidget widget = original.widget();
        if (widget != null) {
            widget.active = false;
            return original;
        }
        if (original.option() != null) {
            StringWidget frozen = new StringWidget(Button.DEFAULT_WIDTH, Button.DEFAULT_HEIGHT,
                    Component.literal(String.valueOf(original.option().get())), Minecraft.getInstance().font);
            frozen.active = false;
            return new ConfigurationScreen.ConfigurationSectionScreen.Element(
                    original.name(), original.tooltip(), frozen, original.undoable());
        }
        return original;
    }
}
