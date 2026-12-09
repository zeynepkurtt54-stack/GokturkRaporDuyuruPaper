package com.gokturk.raporduyuru;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class GokturkRaporDuyuruPlugin extends JavaPlugin {

    private final Map<UUID, Long> reportCooldowns = new HashMap<>();
    private int cooldownSeconds;
    private String duyuruBaslik;

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public void onEnable() {
        setupDefaultConfig();
        loadConfigValues();
    }

    @Override
    public void onDisable() {
        saveConfig();
    }

    private void setupDefaultConfig() {
        FileConfiguration cfg = getConfig();
        cfg.addDefault("ayarlar.rapor-bekleme-saniye", 30);
        cfg.addDefault("ayarlar.duyuru-baslik", "&6&lDUYURU");
        cfg.options().copyDefaults(true);
        saveConfig();
    }

    private void loadConfigValues() {
        FileConfiguration cfg = getConfig();
        cooldownSeconds = cfg.getInt("ayarlar.rapor-bekleme-saniye", 30);
        duyuruBaslik = cfg.getString("ayarlar.duyuru-baslik", "&6&lDUYURU");
    }

    private String color(String text) {
        return text == null ? "" : text.replace("&", "§");
    }

    private void kaydetRapor(String raporlayan, String sikayetEdilen, String sebep) {
        FileConfiguration cfg = getConfig();
        String id = UUID.randomUUID().toString().substring(0, 8);
        String path = "raporlar." + id;
        cfg.set(path + ".tarih", LocalDateTime.now().format(DATE_FORMAT));
        cfg.set(path + ".raporlayan", raporlayan);
        cfg.set(path + ".sikayet-edilen", sikayetEdilen);
        cfg.set(path + ".sebep", sebep);
        saveConfig();
    }

    private void kaydetDuyuru(String gonderen, String mesaj) {
        FileConfiguration cfg = getConfig();
        String id = UUID.randomUUID().toString().substring(0, 8);
        String path = "duyurular." + id;
        cfg.set(path + ".tarih", LocalDateTime.now().format(DATE_FORMAT));
        cfg.set(path + ".gonderen", gonderen);
        cfg.set(path + ".mesaj", mesaj);
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmdName = command.getName().toLowerCase(Locale.ROOT);

        if (cmdName.equals("report")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Bu komut sadece oyuncular icindir.");
                return true;
            }
            Player reporter = (Player) sender;

            if (args.length < 2) {
                reporter.sendMessage("§cKullanim: §e/report <oyuncu> <sebep>");
                return true;
            }

            long now = System.currentTimeMillis();
            Long lastUse = reportCooldowns.get(reporter.getUniqueId());
            if (lastUse != null) {
                long diffSec = (now - lastUse) / 1000L;
                if (diffSec < cooldownSeconds) {
                    long kalan = cooldownSeconds - diffSec;
                    reporter.sendMessage("§cTekrar rapor gondermek icin §e" + kalan + " §csaniye beklemelisin.");
                    return true;
                }
            }

            String targetName = args[0];
            Player target = Bukkit.getPlayerExact(targetName);
            String finalTargetName = (target != null) ? target.getName() : targetName;

            if (finalTargetName.equalsIgnoreCase(reporter.getName())) {
                reporter.sendMessage("§cKendini raporlayamazsin!");
                return true;
            }

            String sebep = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
            if (sebep.isEmpty()) {
                reporter.sendMessage("§cBir rapor sebebi yazmalisin.");
                return true;
            }

            reportCooldowns.put(reporter.getUniqueId(), now);
            kaydetRapor(reporter.getName(), finalTargetName, sebep);

            reporter.sendMessage("§aRaporun yetkililere iletildi! §7(Hedef: §e" + finalTargetName + "§7 | Sebep: §f" + sebep + "§7)");
            reporter.playSound(reporter.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.2f);

            String alertLine1 = "§8§m----------------------------------------";
            String alertLine2 = "§c§lYENİ RAPOR §7| §e" + reporter.getName() + " §7-> §c" + finalTargetName;
            String alertLine3 = "§7Sebep: §f" + sebep;
            String alertLine4 = "§8§m----------------------------------------";

            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online.isOp() || online.hasPermission("gokturk.report.gor")) {
                    online.sendMessage(alertLine1);
                    online.sendMessage(alertLine2);
                    online.sendMessage(alertLine3);
                    online.sendMessage(alertLine4);
                    online.playSound(online.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.5f);
                }
            }
            return true;
        }

        if (cmdName.equals("duyuru")) {
            if (!sender.isOp() && !sender.hasPermission("gokturk.duyuru")) {
                sender.sendMessage("§cBu komutu sadece OP yetkisine sahip kisiler kullanabilir.");
                return true;
            }
            if (args.length < 1) {
                sender.sendMessage("§cKullanim: §e/duyuru <mesaj>");
                return true;
            }

            String rawMesaj = String.join(" ", args);
            String mesaj = color(rawMesaj);
            String baslik = color(duyuruBaslik);

            kaydetDuyuru(sender.getName(), rawMesaj);

            String chatLine1 = "§8§m----------------------------------------";
            String chatLine2 = baslik + " §8» §f" + mesaj;
            String chatLine3 = "§8§m----------------------------------------";

            for (Player online : Bukkit.getOnlinePlayers()) {
                online.sendMessage(chatLine1);
                online.sendMessage(chatLine2);
                online.sendMessage(chatLine3);
                online.sendTitle(baslik, mesaj, 10, 50, 10);
                online.playSound(online.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            }
            Bukkit.getConsoleSender().sendMessage(chatLine2);
            return true;
        }

        return false;
    }
              }
