package tw.sao;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.io.InputStream;
import java.net.URI;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class KiritoDualBlades extends JavaPlugin implements Listener {

    private NamespacedKey swordKey;
    private final Map<UUID, ItemStack> savedOffhand = new HashMap<>();
    private final Set<UUID> offhandComboLock = new HashSet<>();
    private final Map<UUID, Long> starburstCooldown = new HashMap<>();

    public static final int ELUCIDATOR_MODEL_DATA = 1001;
    public static final int DARK_REPULSER_MODEL_DATA = 1002;
    public static final int DARK_REPULSER_BLOCK_MODEL_DATA = 1003;

    private static final String PACK_URL = "https://raw.githubusercontent.com•/07231mike-tech/KiritoDualBlades/main/KiritoPack.zip";

    @Override
    public void onEnable() {
        swordKey = new NamespacedKey(this, "kirito_blade");
        getServer().getPluginManager().registerEvents(this, this);
        startTask();
    }

    @Override
    public void onDisable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            deactivateDualWield(player);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("kirito")) {
            if (sender instanceof Player player) {
                player.getInventory().addItem(createElucidator());
                player.sendMessage(Component.text("已獲得【闡釋者 & 逐暗者】雙劍！手持即可啟動二刀流。", NamedTextColor.AQUA));
                return true;
            }
        }
        return false;
    }

    public ItemStack createElucidator() {
        ItemStack sword = new ItemStack(Material.NETHERITE_SWORD);
        ItemMeta meta = sword.getItemMeta();
        meta.displayName(Component.text("闡釋者 Elucidator", NamedTextColor.DARK_PURPLE)
                .decoration(TextDecoration.ITALIC, false).decorate(TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("《二刀流》主手黑劍", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("左鍵：黑劍斬擊 + 副手藍劍追擊二連斬", NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false),
                Component.text("右鍵按住：雙劍交叉格擋防禦", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false),
                Component.text("蹲下 + 右鍵：發動《星爆氣流斬》16 連斬", NamedTextColor.LIGHT_PURPLE).decoration(TextDecoration.ITALIC, false)
        ));

        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(swordKey, PersistentDataType.STRING, "elucidator");
        applyMaxEnchantments(meta);
        sword.setItemMeta(meta);
        sword.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(1001f).build());
        sword.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .consumeSeconds(72000f)
                .animation(ItemUseAnimation.BLOCK)
                .hasConsumeParticles(false)
                .build());
        sword.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
        return sword;
    }

    public ItemStack createDarkRepulser(boolean blockingPose) {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = sword.getItemMeta();
        meta.displayName(Component.text("逐暗者 Dark Repulser", NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false).decorate(TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("《二刀流》副手藍劍", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
        ));

        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(swordKey, PersistentDataType.STRING, "dark_repulser");
        applyMaxEnchantments(meta);
        sword.setItemMeta(meta);
        sword.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(blockingPose ? 1003f : 1002f).build());
        sword.setData(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, false);
        return sword;
    }

    private void applyMaxEnchantments(ItemMeta meta) {
        meta.addEnchant(Enchantment.SHARPNESS, 10, true);
        meta.addEnchant(Enchantment.SWEEPING_EDGE, 3, true);
        meta.addEnchant(Enchantment.KNOCKBACK, 2, true);
        meta.addEnchant(Enchantment.FIRE_ASPECT, 2, true);
        meta.addEnchant(Enchantment.LOOTING, 3, true);
        meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        meta.addEnchant(Enchantment.MENDING, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
    }

    private boolean isBlade(ItemStack item, String type) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        String val = item.getItemMeta().getPersistentDataContainer().get(swordKey, PersistentDataType.STRING);
        return type.equals(val);
    }
    private void activateDualWield(Player player) {
        UUID uuid = player.getUniqueId();
        ItemStack currentOffhand = player.getInventory().getItemInOffHand();
        if (!isBlade(currentOffhand, "dark_repulser")) {
            if (currentOffhand.getType() != Material.AIR) {
                savedOffhand.put(uuid, currentOffhand.clone());
            }
            player.getInventory().setItemInOffHand(createDarkRepulser(false));
            player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_DIAMOND, 1.0f, 1.2f);
        }
    }

    private void deactivateDualWield(Player player) {
        UUID uuid = player.getUniqueId();
        ItemStack currentOffhand = player.getInventory().getItemInOffHand();
        if (isBlade(currentOffhand, "dark_repulser")) {
            ItemStack restored = savedOffhand.remove(uuid);
            player.getInventory().setItemInOffHand(restored != null ? restored : new ItemStack(Material.AIR));
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            try {
                URI uri = URI.create(PACK_URL);
                MessageDigest digest = MessageDigest.getInstance("SHA-1");
                try (InputStream in = uri.toURL().openStream()) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        digest.update(buffer, 0, read);
                    }
                }
                StringBuilder hex = new StringBuilder();
                for (byte b : digest.digest()) {
                    hex.append(String.format("%02x", b));
                }

                ResourcePackInfo packInfo = ResourcePackInfo.resourcePackInfo()
                        .uri(uri)
                        .hash(hex.toString())
                        .build();

                ResourcePackRequest request = ResourcePackRequest.resourcePackRequest()
                        .packs(packInfo)
                        .prompt(Component.text("載入《刀劍神域》桐人雙劍專屬材質包以顯示黑劍與藍劍！", NamedTextColor.AQUA))
                        .required(false)
                        .build();

                Bukkit.getScheduler().runTask(this, () -> player.sendResourcePacks(request));
            } catch (Exception e) {
                getLogger().warning("無法取得線上材質包，請確認 GitHub 倉庫為 Public 且已產生 KiritoPack.zip");
            }
        });
    }

    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(this, () -> {
            ItemStack main = player.getInventory().getItemInMainHand();
            if (isBlade(main, "elucidator")) {
                activateDualWield(player);
            } else {
                deactivateDualWield(player);
            }
        });
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (isBlade(event.getCurrentItem(), "dark_repulser") || isBlade(event.getCursor(), "dark_repulser")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        if (isBlade(event.getMainHandItem(), "elucidator") || isBlade(event.getOffHandItem(), "dark_repulser")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack dropped = event.getItemDrop().getItemStack();
        if (isBlade(dropped, "dark_repulser")) {
            event.setCancelled(true);
        } else if (isBlade(dropped, "elucidator")) {
            deactivateDualWield(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        deactivateDualWield(event.getPlayer());
    }

    @EventHandler
    public void onStarburstTrigger(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        if (!player.isSneaking()) {
            return;
        }
        if (!isBlade(player.getInventory().getItemInMainHand(), "elucidator")) {
            return;
        }

        event.setCancelled(true);
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        long cdEnd = starburstCooldown.getOrDefault(uuid, 0L);

        if (now < cdEnd) {
            double left = (cdEnd - now) / 1000.0;
            player.sendActionBar(Component.text(String.format("《星爆氣流斬》冷卻中：%.1f 秒", left), NamedTextColor.RED));
            return;
        }

        starburstCooldown.put(uuid, now + 30000L);
        executeStarburstStream(player);
    }

    private void executeStarburstStream(Player player) {
        UUID uuid = player.getUniqueId();
        player.sendActionBar(Component.text("★ 二刀流上位劍技：《星爆氣流斬》Starburst Stream ★", NamedTextColor.AQUA).decorate(TextDecoration.BOLD));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.8f);

        Vector dash = player.getLocation().getDirection().setY(0.15).normalize().multiply(1.3);
        player.setVelocity(dash);

        new BukkitRunnable() {
            int hitCount = 0;

            @Override
            public void run() {
                hitCount++;
                if (!player.isOnline() || hitCount > 16 || !isBlade(player.getInventory().getItemInMainHand(), "elucidator")) {
                    cancel();
                    return;
                }

                boolean isFinalHit = (hitCount == 16);
                boolean isOffhand = (hitCount % 2 == 0);

                if (isOffhand) {
                    player.swingOffHand();
                } else {
                    player.swingMainHand();
                }

                Location eye = player.getEyeLocation();
                Vector dir = eye.getDirection().normalize();
                Location slashCenter = eye.clone().add(dir.clone().multiply(2.2));

                if (isOffhand) {
                    player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, slashCenter, isFinalHit ? 40 : 12, 0.8, 0.6, 0.8, 0.08);
                    player.getWorld().playSound(slashCenter, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.3f + (hitCount * 0.03f));
                } else {
                    player.getWorld().spawnParticle(Particle.DRAGON_BREATH, slashCenter, isFinalHit ? 40 : 12, 0.8, 0.6, 0.8, 0.05);
                    player.getWorld().playSound(slashCenter, Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.0f, 1.0f + (hitCount * 0.03f));
                }
                player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, slashCenter, isFinalHit ? 5 : 1, 0.6, 0.4, 0.6, 0);

                if (isFinalHit) {
                    player.getWorld().spawnParticle(Particle.END_ROD, slashCenter, 35, 1.0, 1.0, 1.0, 0.15);
                    player.getWorld().playSound(slashCenter, Sound.ENTITY_GENERIC_EXPLODE, 0.9f, 1.4f);
                }

                double damagePerHit = isFinalHit ? 18.0 : 6.5;
                for (Entity entity : slashCenter.getWorld().getNearbyEntities(slashCenter, 2.8, 2.2, 2.8)) {
                    if (entity instanceof LivingEntity target && !entity.getUniqueId().equals(uuid)) {
                        target.setNoDamageTicks(0);
                        offhandComboLock.add(uuid);
                        try {
                            target.damage(damagePerHit, player);
                        } finally {
                            offhandComboLock.remove(uuid);
                        }

                        if (isFinalHit) {
                            Vector knock = dir.clone().multiply(1.4).setY(0.45);
                            target.setVelocity(knock);
                        } else {
                            target.setVelocity(new Vector(0, 0.05, 0));
                        }
                    }
                }

                if (isFinalHit) {
                    cancel();
                }
            }
        }.runTaskTimer(this, 0L, 2L);
    }

    @EventHandler
    public void onSwingAir(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getAction() != Action.LEFT_CLICK_AIR) {
            return;
        }
        Player player = event.getPlayer();
        if (!isBlade(player.getInventory().getItemInMainHand(), "elucidator")) {
            return;
        }

        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (player.isOnline() && isBlade(player.getInventory().getItemInOffHand(), "dark_repulser")) {
                player.swingOffHand();
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 1.5f);
            }
        }, 3L);
    }

    @EventHandler
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        UUID uuid = player.getUniqueId();

        if (offhandComboLock.contains(uuid)) {
            return;
        }

        ItemStack main = player.getInventory().getItemInMainHand();
        ItemStack off = player.getInventory().getItemInOffHand();
        if (!isBlade(main, "elucidator") || !isBlade(off, "dark_repulser")) {
            return;
        }

        Entity target = event.getEntity();
        Location loc = target.getLocation().add(0, 1.0, 0);

        player.getWorld().spawnParticle(Particle.DRAGON_BREATH, loc, 18, 0.4, 0.4, 0.4, 0.03);
        player.getWorld().playSound(loc, Sound.ENTITY_PLAYER_ATTACK_STRONG, 1.0f, 0.9f);

        double secondHitDamage = event.getDamage() * 0.95;

Bukkit.getScheduler().runTaskLater(this, () -> {
if (!player.isOnline() || !target.isValid() || target.isDead()) {
return;
}
if (!isBlade(player.getInventory().getItemInOffHand(), "dark_repulser")) {
return;
}
player.swingOffHand();
Location hitLoc = target.getLocation().add(0, 1.0, 0);
player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, hitLoc, 22, 0.4, 0.4, 0.4, 0.06);
player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, hitLoc, 1, 0, 0, 0, 0);
player.getWorld().playSound(hitLoc, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.0f, 1.4f);
if (target instanceof LivingEntity living) {
living.setNoDamageTicks(0);
offhandComboLock.add(uuid);
try {
living.damage(secondHitDamage, player);
} finally {
offhandComboLock.remove(uuid);
}
}
}, 3L);
}
private boolean isActivelyBlocking(Player player) {
if (!player.isHandRaised()) {
return false;
}
return isBlade(player.getItemInUse(), "elucidator");
}
@EventHandler
public void onPlayerDamaged(EntityDamageEvent event) {
if (!(event.getEntity() instanceof Player player)) {
return;
}
if (isActivelyBlocking(player)) {
event.setDamage(event.getDamage() * 0.2);
player.getWorld().playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 1.3f);
player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1.2, 0), 15, 0.4, 0.4, 0.4, 0.1);
if (event instanceof EntityDamageByEntityEvent byEntity) {
if (byEntity.getDamager() instanceof LivingEntity attacker) {
Vector knockback = attacker.getLocation().toVector().subtract(player.getLocation().toVector()).normalize().multiply(0.5);
attacker.setVelocity(knockback.setY(0.2));
}
}
}
}
private void startTask() {
new BukkitRunnable() {
double angle = 0;
@Override
public void run() {
angle += Math.PI / 8;
for (Player player : Bukkit.getOnlinePlayers()) {
ItemStack main = player.getInventory().getItemInMainHand();
if (!isBlade(main, "elucidator")) {
continue;
}
ItemStack off = player.getInventory().getItemInOffHand();
if (!isBlade(off, "dark_repulser")) {
activateDualWield(player);
off = player.getInventory().getItemInOffHand();
}
                    boolean blocking = isActivelyBlocking(player);
                    float targetModel = blocking ? 1003f : 1002f;
                    CustomModelData cmd = off.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
                    if (cmd == null || cmd.floats().isEmpty() || cmd.floats().get(0) != targetModel) {
                        off.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addFloat(targetModel).build());
                    }

}
if (blocking) {
Location eye = player.getEyeLocation();
Vector dir = eye.getDirection().normalize();
Location shieldLoc = eye.add(dir.multiply(1.1));
player.getWorld().spawnParticle(Particle.END_ROD, shieldLoc, 3, 0.25, 0.25, 0.25, 0.01);
player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, shieldLoc, 2, 0.2, 0.2, 0.2, 0.01);
}
Location base = player.getLocation().add(0, 1.0, 0);
double radius = 0.85;
double x1 = Math.cos(angle) * radius;
double z1 = Math.sin(angle) * radius;
player.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, base.clone().add(x1, 0.2, z1), 1, 0, 0, 0, 0);
player.getWorld().spawnParticle(Particle.DRAGON_BREATH, base.clone().add(-x1, -0.2, -z1), 1, 0, 0, 0, 0);
}
}
}.runTaskTimer(this, 0L, 2L);
}
}
