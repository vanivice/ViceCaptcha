package com.minecraft.plugin.captcha.session;

import com.minecraft.plugin.captcha.ViceCaptcha;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class StatsManager {

    private final ViceCaptcha plugin;
    private final File statsFile;
    private YamlConfiguration statsConfig;
    private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public StatsManager(ViceCaptcha plugin) {
        this.plugin = plugin;
        this.statsFile = new File(plugin.getDataFolder(), "logged_statistic_DONT_REMOVE.yml");
        this.statsConfig = new YamlConfiguration();
        try {
            if (!statsFile.exists()) statsFile.createNewFile();
            statsConfig.load(statsFile);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().warning("Failed to load stats file: " + e.getMessage());
        }
    }

    public void logStat(UUID playerId, boolean success, boolean potentialBot) {
        try {
            String timestamp = LocalDateTime.now().format(formatter);
            String path = playerId.toString() + "." + System.currentTimeMillis();
            statsConfig.set(path + ".timestamp", timestamp);
            statsConfig.set(path + ".success", success);
            statsConfig.set(path + ".potentialBot", potentialBot);
            saveStats();
        } catch (Exception e) {
            plugin.getLogger().warning("Failed to log stat: " + e.getMessage());
        }
    }

    public Map<UUID, int[]> getAllStats() {
        Map<UUID, int[]> stats = new HashMap<>();
        for (String playerId : statsConfig.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(playerId);
                int[] data = calculateStats(statsConfig.getConfigurationSection(playerId));
                if (data[0] > 0 || data[1] > 0 || data[2] > 0) stats.put(uuid, data);
            } catch (IllegalArgumentException ignored) {}
        }
        return stats;
    }

    public Map<UUID, int[]> getStatsForPeriod(int days) {
        Map<UUID, int[]> stats = new HashMap<>();
        LocalDateTime now = LocalDateTime.now();
        for (String playerId : statsConfig.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(playerId);
                ConfigurationSection section = statsConfig.getConfigurationSection(playerId);
                int[] data = calculateStats(section, now.minusDays(days), now);
                if (data[0] > 0 || data[1] > 0 || data[2] > 0) stats.put(uuid, data);
            } catch (IllegalArgumentException ignored) {}
        }
        return stats;
    }

    public int[] getServerStatsForPeriod(int days) {
        int[] serverStats = new int[]{0, 0, 0}; // [successes, failures, potentialBots]
        LocalDateTime now = LocalDateTime.now();
        for (String playerId : statsConfig.getKeys(false)) {
            try {
                ConfigurationSection section = statsConfig.getConfigurationSection(playerId);
                int[] playerStats = calculateStats(section, days == -1 ? null : now.minusDays(days), now);
                serverStats[0] += playerStats[0];
                serverStats[1] += playerStats[1];
                serverStats[2] += playerStats[2];
            } catch (IllegalArgumentException ignored) {}
        }
        return serverStats;
    }

    private int[] calculateStats(ConfigurationSection section) {
        return calculateStats(section, null, null);
    }

    private int[] calculateStats(ConfigurationSection section, LocalDateTime start, LocalDateTime end) {
        int successes = 0, failures = 0, potentialBots = 0;
        if (section == null) return new int[]{0, 0, 0};
        for (String entry : section.getKeys(false)) {
            String timestampStr = section.getString(entry + ".timestamp");
            if (timestampStr == null) continue;
            LocalDateTime timestamp = LocalDateTime.parse(timestampStr, formatter);
            if ((start == null || timestamp.isAfter(start)) && (end == null || timestamp.isBefore(end))) {
                boolean success = section.getBoolean(entry + ".success");
                boolean bot = section.getBoolean(entry + ".potentialBot");
                successes += success ? 1 : 0;
                failures += !success && !bot ? 1 : 0;
                potentialBots += bot ? 1 : 0;
            }
        }
        return new int[]{successes, failures, potentialBots};
    }

    public void clearStats() {
        statsConfig = new YamlConfiguration();
        try {
            statsConfig.save(statsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to clear stats file: " + e.getMessage());
        }
    }

    public void reload() {
        try {
            statsConfig.load(statsFile);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().warning("Failed to reload stats file: " + e.getMessage());
        }
    }

    private void saveStats() {
        try {
            statsConfig.save(statsFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save stats file: " + e.getMessage());
        }
    }
}