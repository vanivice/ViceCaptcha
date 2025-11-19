package com.minecraft.plugin.captcha.commands;

import com.minecraft.plugin.captcha.ViceCaptcha;
import com.minecraft.plugin.captcha.session.StatsManager;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;


public class ViceCommand implements CommandExecutor, TabCompleter {

    private final ViceCaptcha plugin;

    public ViceCommand(ViceCaptcha plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!sender.hasPermission("vicecaptcha.help")) {
                sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.no-permission")));
                return true;
            }
            sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.help")));
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "bypass":
                if (!sender.hasPermission("vicecaptcha.bypass")) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.no-permission")));
                    return true;
                }
                return handleBypass(sender, args);
            case "reload":
                if (!sender.hasPermission("vicecaptcha.reload")) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.no-permission")));
                    return true;
                }
                plugin.reload();
                sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.reload-success")));
                return true;
            case "help":
                if (!sender.hasPermission("vicecaptcha.help")) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.no-permission")));
                    return true;
                }
                sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.help")));
                return true;
            case "stats":
                if (!sender.hasPermission("vicecaptcha.stats")) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.no-permission")));
                    return true;
                }
                handleStats(sender, args);
                return true;
            case "clearstats":
                if (!sender.hasPermission("vicecaptcha.clearStats")) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.no-permission")));
                    return true;
                }
                plugin.getStatsManager().clearStats();
                sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.stats-cleared")));
                return true;
            default:
                sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.unknown-command")));
                return true;
        }
    }

    private boolean handleBypass(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.bypass-usage")));
            return true;
        }
        switch (args[1].toLowerCase()) {
            case "add":
                if (args.length != 3) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.bypass-add-usage")));
                    return true;
                }
                Player targetAdd = Bukkit.getPlayerExact(args[2]);
                if (targetAdd == null) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.player-not-found")));
                    return true;
                }
                plugin.getBypassedPlayers().add(targetAdd.getUniqueId());
                plugin.saveBypassedPlayers();
                sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.bypass-add-success").replace("{player}", targetAdd.getName())));
                return true;
            case "remove":
                if (args.length != 3) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.bypass-remove-usage")));
                    return true;
                }
                Player targetRemove = Bukkit.getPlayerExact(args[2]);
                if (targetRemove == null) {
                    sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.player-not-found")));
                    return true;
                }
                plugin.getBypassedPlayers().remove(targetRemove.getUniqueId());
                plugin.saveBypassedPlayers();
                sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.bypass-remove-success").replace("{player}", targetRemove.getName())));
                return true;
            case "list":
                String bypassList = plugin.getBypassedPlayers().stream()
                        .map(uuid -> Bukkit.getOfflinePlayer(uuid).getName())
                        .filter(Objects::nonNull)
                        .collect(Collectors.joining(", "));
                sender.sendMessage(plugin.getMiniMessage().deserialize(
                        bypassList.isEmpty() ? plugin.getConfig().getString("captcha_v2.messages.bypass-list-empty") :
                                plugin.getConfig().getString("captcha_v2.messages.bypass-list").replace("{list}", bypassList)));
                return true;
            default:
                sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.bypass-usage")));
                return true;
        }
    }

    private void handleStats(CommandSender sender, String[] args) {
        StatsManager stats = plugin.getStatsManager();
        int[] serverStats;
        String period = args.length > 1 ? args[1].toLowerCase() : "all";

        switch (period) {
            case "day":
                serverStats = stats.getServerStatsForPeriod(1);
                break;
            case "week":
                serverStats = stats.getServerStatsForPeriod(7);
                break;
            case "month":
                serverStats = stats.getServerStatsForPeriod(30);
                break;
            default:
                serverStats = stats.getServerStatsForPeriod(-1); // ALL
                break;
        }

        if (serverStats[0] == 0 && serverStats[1] == 0 && serverStats[2] == 0) {
            sender.sendMessage(plugin.getMiniMessage().deserialize(plugin.getConfig().getString("captcha_v2.messages.stats-empty")));
        } else {
            String statsMessage = plugin.getConfig().getString("captcha_v2.messages.stats-server")
                    .replace("{successes}", String.valueOf(serverStats[0]))
                    .replace("{failures}", String.valueOf(serverStats[1]))
                    .replace("{potentialBot}", String.valueOf(serverStats[2]))
                    .replace("{period}", period.equals("all") ? "за всё время" : period.equals("day") ? "за день" : period.equals("week") ? "за неделю" : "за месяц");
            sender.sendMessage(plugin.getMiniMessage().deserialize(statsMessage));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            completions.addAll(Arrays.asList("bypass", "reload", "help", "stats", "clearStats"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("bypass")) {
            completions.addAll(Arrays.asList("add", "remove", "list"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("stats")) {
            completions.addAll(Arrays.asList("day", "week", "month", "all"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("bypass") && (args[1].equalsIgnoreCase("add") || args[1].equalsIgnoreCase("remove"))) {
            completions.addAll(Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()));
        }
        return completions.stream().filter(s -> s.toLowerCase().startsWith(args[args.length - 1].toLowerCase())).collect(Collectors.toList());
    }
}
