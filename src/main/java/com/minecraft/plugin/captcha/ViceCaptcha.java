package com.minecraft.plugin.captcha;

import com.minecraft.plugin.captcha.commands.ViceCommand;
import com.minecraft.plugin.captcha.listeners.ViceListener;
import com.minecraft.plugin.captcha.session.CaptchaSession;
import com.minecraft.plugin.captcha.session.StatsManager;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public final class ViceCaptcha extends JavaPlugin {

    // Сессии активных капч для игроков
    private final Map<UUID, CaptchaSession> sessions = new HashMap<>();

    // Игроки, которые обходят капчу (bypass)
    private final Set<UUID> bypassedPlayers = new HashSet<>();

    // Минимальный движок для форматирования текста (MiniMessage)
    private final MiniMessage miniMessage = MiniMessage.miniMessage();

    // Менеджер статистики
    private StatsManager statsManager;

    @Override
    public void onEnable() {
        // Создает config.yml, если его нет
        saveDefaultConfig();

        // Инициализация статистики
        statsManager = new StatsManager(this);

        // Загружаем список игроков, которые могут обходить капчу
        loadBypassedPlayers();

        // Регистрируем слушателя событий
        getServer().getPluginManager().registerEvents(new ViceListener(this), this);

        // Регистрируем команду /captcha
        ViceCommand command = new ViceCommand(this);
        if (getCommand("captcha") != null) {
            getCommand("captcha").setExecutor(command);
            getCommand("captcha").setTabCompleter(command);
        } else {
            getLogger().warning("Команда /captcha не зарегистрирована в plugin.yml!");
        }
    }

    // Геттер для MiniMessage (для форматирования текста)
    public MiniMessage getMiniMessage() {
        return miniMessage;
    }

    // Геттер для сессий капчи
    public Map<UUID, CaptchaSession> getSessions() {
        return sessions;
    }

    // Геттер для bypass-игроков
    public Set<UUID> getBypassedPlayers() {
        return bypassedPlayers;
    }

    // Геттер для менеджера статистики
    public StatsManager getStatsManager() {
        return statsManager;
    }

    // Перезагрузка плагина (config, сессии, bypass, статистика)
    public void reload() {
        reloadConfig();
        sessions.clear();
        statsManager.reload();
        loadBypassedPlayers();
    }

    // Загружает список bypass-игроков из конфига
    private void loadBypassedPlayers() {
        bypassedPlayers.clear();
        for (String uuidString : getConfig().getStringList("captcha_v2.bypass")) {
            try {
                bypassedPlayers.add(UUID.fromString(uuidString));
            } catch (IllegalArgumentException ignored) {
                // Игнорируем неверные UUID
            }
        }
    }

    // Сохраняет текущий список bypass-игроков в конфиг
    public void saveBypassedPlayers() {
        List<String> list = bypassedPlayers.stream()
                .map(UUID::toString)
                .toList();
        getConfig().set("captcha_v2.bypass", list);
        saveConfig();
    }
}