package com.minecraft.plugin.captcha.listeners;

import com.minecraft.plugin.captcha.ViceCaptcha;
import com.minecraft.plugin.captcha.session.CaptchaSession;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class ViceListener implements Listener {

    private final ViceCaptcha plugin;
    private final Random random = new Random();
    private Method valueOfMethod;

    public ViceListener(ViceCaptcha plugin) {
        this.plugin = plugin;
        initializeSoundValueOf();
    }

    private void initializeSoundValueOf() {
        try {
            valueOfMethod = Sound.class.getMethod("valueOf", String.class);
        } catch (NoSuchMethodException e) {
            plugin.getLogger().warning("init failed for Sound.valueOf: " + e.getMessage());
            valueOfMethod = null;
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (plugin.getBypassedPlayers().contains(player.getUniqueId())) return;

        ConfigurationSection config = plugin.getConfig().getConfigurationSection("captcha_v2");
        if (config == null) return;
        ConfigurationSection colors = config.getConfigurationSection("colors");
        if (colors == null) return;

        playSound(player, config, "on-join");

        String targetColor = getRandomColor(colors);
        int requiredAttempts = getRandomAttempts(config.getString("gui.tries", "2-3"));
        int maxAttempts = config.getInt("attempts", 3);
        Inventory gui = createNewGui(config, colors, targetColor);

        fillInventory(gui, config, targetColor);
        plugin.getSessions().put(player.getUniqueId(), new CaptchaSession(targetColor, requiredAttempts, maxAttempts, gui));

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                playSound(player, config, "first-open");
                player.openInventory(gui);
            }
        }, 20L);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        Player player = (Player) event.getWhoClicked();
        CaptchaSession session = plugin.getSessions().get(player.getUniqueId());
        if (session == null || event.getInventory() != session.getGui()) return;

        event.setCancelled(true);
        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType() == Material.AIR) return;

        ConfigurationSection config = plugin.getConfig().getConfigurationSection("captcha_v2");
        if (config == null) return;
        ConfigurationSection colors = config.getConfigurationSection("colors");
        if (colors == null) return;

        String itemColor = getColorFromItem(item);
        boolean correct = itemColor.equals(session.getTargetColor());
        playSound(player, config, correct ? "correct-choice" : "incorrect-choice");
        session.incrementAttempts(correct);

        plugin.getStatsManager().logStat(player.getUniqueId(), correct, !correct && session.hasFailed());

        if (correct && session.isComplete()) {
            player.closeInventory();
            plugin.getSessions().remove(player.getUniqueId());
            return;
        } else if (!correct && session.hasFailed()) {
            String kickMessage = config.getString("gui.kick-message", "\n\n<#00BFFF>☁\n<#FF5555>Вы не прошли проверку предметов.");
            Component kick = plugin.getMiniMessage().deserialize(kickMessage);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) player.kick(kick);
            });
            plugin.getSessions().remove(player.getUniqueId());
            return;
        }

        player.closeInventory();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                reopenInventory(player, session, config, colors);
            }
        }, 2L);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        Player player = (Player) event.getPlayer();
        CaptchaSession session = plugin.getSessions().get(player.getUniqueId());
        if (session == null || event.getInventory() != session.getGui()) return;

        ConfigurationSection config = plugin.getConfig().getConfigurationSection("captcha_v2");
        if (config == null) return;
        ConfigurationSection colors = config.getConfigurationSection("colors");
        if (colors == null) return;

        if (!session.isComplete() && !session.hasFailed() && player.isOnline()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    reopenInventory(player, session, config, colors);
                }
            }, 2L);
        }
    }

    // ====== Вспомогательные методы ======

    private void playSound(Player player, ConfigurationSection config, String soundKey) {
        ConfigurationSection soundSection = config.getConfigurationSection("sounds." + soundKey);
        if (soundSection == null) return;

        String soundName = soundSection.getString("sound", "");
        float volume = (float) soundSection.getDouble("volume", 1.0);
        float pitch = (float) soundSection.getDouble("pitch", 1.0);

        if (soundName.isEmpty()) return;

        Sound sound = getSoundByReflection(soundName);
        if (sound == null) return;

        try {
            player.playSound(player.getLocation(), sound, volume, pitch);
        } catch (Exception ignored) {}
    }

    private Sound getSoundByReflection(String soundName) {
        if (valueOfMethod == null) return null;
        try {
            return (Sound) valueOfMethod.invoke(null, soundName);
        } catch (Exception e) {
            plugin.getLogger().warning("reflection error for Sound.valueOf('" + soundName + "'): " + e.getMessage());
            return null;
        }
    }

    private String getRandomColor(ConfigurationSection colors) {
        List<String> keys = new ArrayList<>(colors.getKeys(false));
        return keys.get(random.nextInt(keys.size()));
    }

    private int getRandomAttempts(String range) {
        String[] parts = range.split("-");
        return random.nextInt(Integer.parseInt(parts[1]) - Integer.parseInt(parts[0]) + 1) + Integer.parseInt(parts[0]);
    }

    private Inventory createNewGui(ConfigurationSection config, ConfigurationSection colors, String targetColor) {
        return Bukkit.createInventory(null, config.getInt("gui.size", 54),
                plugin.getMiniMessage().deserialize(config.getString("gui.display-name", "")
                        .replace("{color}", colors.getString(targetColor + ".display", ""))));
    }

    private void fillInventory(Inventory gui, ConfigurationSection config, String targetColor) {
        if (config == null) return;
        ConfigurationSection colors = config.getConfigurationSection("colors");
        if (colors == null) return;

        int maxColors = config.getInt("gui.max-colors", 15);
        int emptySlots = config.getInt("gui.empty-slots", 10);
        double randomEffect = config.getDouble("gui.random-effectivity", 0.5);

        List<ItemStack> items = new ArrayList<>();
        ConfigurationSection targetColorSection = colors.getConfigurationSection(targetColor);
        if (targetColorSection != null) {
            int targetMax = targetColorSection.getInt("max", 2);
            for (int i = 0; i < targetMax && items.size() < maxColors - emptySlots; i++) {
                items.add(createItem(targetColorSection));
            }
        }

        List<String> colorKeys = new ArrayList<>(colors.getKeys(false));
        Collections.shuffle(colorKeys);
        for (String color : colorKeys) {
            if (color.equals(targetColor)) continue;
            ConfigurationSection colorSection = colors.getConfigurationSection(color);
            if (colorSection != null) {
                int max = colorSection.getInt("max", 2);
                for (int i = 0; i < max && items.size() < maxColors - emptySlots; i++) {
                    if (random.nextDouble() < randomEffect) {
                        items.add(createItem(colorSection));
                    }
                }
            }
        }

        while (items.size() < maxColors - emptySlots) {
            if (targetColorSection != null) {
                items.add(createItem(targetColorSection));
            }
        }

        Collections.shuffle(items);
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < gui.getSize(); i++) slots.add(i);
        Collections.shuffle(slots);
        for (int i = 0; i < Math.min(items.size(), gui.getSize() - emptySlots); i++) {
            gui.setItem(slots.get(i), items.get(i));
        }
    }

    private ItemStack createItem(ConfigurationSection colorSection) {
        if (colorSection == null) return new ItemStack(Material.AIR);
        ItemStack item = new ItemStack(Material.valueOf(colorSection.getString("item-material")));
        ItemMeta meta = item.getItemMeta();
        Component display = plugin.getMiniMessage().deserialize(colorSection.getString("item-display", ""))
                .decoration(TextDecoration.ITALIC, false);
        meta.displayName(display);
        if (colorSection.contains("custom-model-data")) meta.setCustomModelData(colorSection.getInt("custom-model-data"));
        if (colorSection.getBoolean("glow", false)) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        if (colorSection.getBoolean("hide-all", false)) {
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        }
        item.setItemMeta(meta);
        return item;
    }

    private String getColorFromItem(ItemStack item) {
        ConfigurationSection colors = plugin.getConfig().getConfigurationSection("captcha_v2.colors");
        if (colors == null || item == null || item.getItemMeta() == null) return "";

        ItemMeta meta = item.getItemMeta();
        Integer customModelData = meta.hasCustomModelData() ? meta.getCustomModelData() : null;

        for (String color : colors.getKeys(false)) {
            ConfigurationSection colorSection = colors.getConfigurationSection(color);
            if (colorSection == null) continue;

            if (customModelData != null && colorSection.contains("custom-model-data")) {
                if (customModelData.equals(colorSection.getInt("custom-model-data"))) return color;
            } else {
                Component itemDisplay = plugin.getMiniMessage().deserialize(colorSection.getString("item-display", ""));
                String itemDisplayText = PlainTextComponentSerializer.plainText().serialize(itemDisplay);
                String actualDisplayText = PlainTextComponentSerializer.plainText().serialize(meta.displayName());
                if (itemDisplayText.equals(actualDisplayText)) return color;
            }
        }
        return "";
    }

    private void reopenInventory(Player player, CaptchaSession session, ConfigurationSection config, ConfigurationSection colors) {
        if (player == null || session == null || config == null || colors == null) return;

        String newTargetColor = getRandomColor(colors);
        session.setTargetColor(newTargetColor);

        Inventory newGui = createNewGui(config, colors, newTargetColor);
        fillInventory(newGui, config, newTargetColor);
        session.setGui(newGui);

        if (player.isOnline()) {
            playSound(player, config, "reopen-gui");
            player.openInventory(newGui);
        }
    }
}
