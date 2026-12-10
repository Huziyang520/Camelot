package com.camelot.notice;

import com.camelot.config.CamelotConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public final class JoinNotice {

    private JoinNotice() {
    }

    public static void show(Player player, CamelotConfig config, String toggleKey, String messageKey) {
        show(player, config, toggleKey, Component.translatable(messageKey));
    }

    /** Same as above for a message that carries formatting, such as a clickable link. */
    public static void show(Player player, CamelotConfig config, String toggleKey, Component message) {
        if (player == null || !config.getBool(toggleKey)) {
            return;
        }
        player.sendSystemMessage(message);
    }
}
