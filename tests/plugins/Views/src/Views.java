import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.boss.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.*;

/** /views WHAT: things shown to one player, to compare with the reference server. */
public class Views extends JavaPlugin {
    private Scoreboard board;
    private Objective side;
    private BossBar bar;
    private net.kyori.adventure.bossbar.BossBar bar2;

    @Override public boolean onCommand(CommandSender sender, Command c, String label, String[] a) {
        Player p = (Player) sender;
        Location at = p.getLocation().getBlock().getLocation();
        switch (a[0]) {
            case "board" -> {
                board = Bukkit.getScoreboardManager().getNewScoreboard();
                side = board.registerNewObjective("side", Criteria.DUMMY, Component.text("Side", NamedTextColor.GOLD));
                side.setDisplaySlot(DisplaySlot.SIDEBAR);
                side.getScore("one").setScore(1);
                side.getScore("two").setScore(2);
                Team t = board.registerNewTeam("red");
                t.color(NamedTextColor.RED); t.prefix(Component.text("[R] ")); t.addEntry(p.getName());
                p.setScoreboard(board);
            }
            case "board2" -> { side.displayName(Component.text("Side 2")); board.resetScores("one"); side.getScore("two").setScore(5); board.getTeam("red").suffix(Component.text(" !")); }
            case "health" -> { Objective h = board.registerNewObjective("hp", Criteria.HEALTH, Component.text("HP")); h.setDisplaySlot(DisplaySlot.PLAYER_LIST); p.setHealth(15); }
            case "noboard" -> p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            case "bar" -> { bar = Bukkit.createBossBar("§aBar", BarColor.RED, BarStyle.SEGMENTED_10); bar.setProgress(0.5); bar.addPlayer(p); bar.setTitle("Bar 2"); bar.setProgress(0.25); }
            case "nobar" -> bar.removeAll();
            case "bar2" -> { bar2 = net.kyori.adventure.bossbar.BossBar.bossBar(Component.text("Kyori"), 1, net.kyori.adventure.bossbar.BossBar.Color.BLUE, net.kyori.adventure.bossbar.BossBar.Overlay.PROGRESS); p.showBossBar(bar2); bar2.name(Component.text("Kyori 2")); p.hideBossBar(bar2); }
            case "speed" -> { p.setWalkSpeed(0.4f); p.setFlySpeed(0.2f); p.sendMessage(p.getWalkSpeed() + " " + p.getFlySpeed()); p.setWalkSpeed(0.2f); p.setFlySpeed(0.1f); }
            case "time" -> { p.setPlayerTime(18000, false); p.resetPlayerTime(); }
            case "weather" -> { p.setPlayerWeather(WeatherType.DOWNFALL); p.resetPlayerWeather(); }
            case "book" -> { ItemStack b = new ItemStack(Material.WRITTEN_BOOK); b.editMeta(org.bukkit.inventory.meta.BookMeta.class, m -> { m.setTitle("T"); m.setAuthor("A"); m.addPages(Component.text("Page")); }); p.openBook(b); }
            case "block" -> { p.sendBlockChange(at.clone().add(1, 0, 0), Material.DIAMOND_BLOCK.createBlockData()); p.sendSignChange(at, new String[]{"a", "b", "c", "d"}); p.sendBlockDamage(at, 0.5f); }
            case "effect" -> { p.playEffect(at, Effect.STEP_SOUND, Material.STONE); p.getWorld().playEffect(at, Effect.CLICK2, 0); p.stopSound(Sound.ENTITY_PIG_AMBIENT); p.stopAllSounds(); }
            case "tab" -> { p.setPlayerListHeaderFooter("§eHead", "Foot"); p.setPlayerListName("§bNick"); p.setPlayerListOrder(3); }
            case "title" -> { p.sendTitle(new com.destroystokyo.paper.Title("Old", "Sub", 1, 2, 3)); p.sendActionBar('&', "&cBar"); p.showTitle(net.kyori.adventure.title.Title.title(Component.text("New"), Component.text("S"))); }
            case "misc" -> { p.setCooldown(Material.ENDER_PEARL, 40); p.setCompassTarget(at); p.addCustomChatCompletions(List.of("hop")); p.sendHurtAnimation(0); p.sendHealthUpdate(3, 4, 5); p.swingMainHand(); p.sendMessage(p.hasCooldown(Material.ENDER_PEARL) + " " + p.getCompassTarget().getBlockX()); }
            case "border" -> { WorldBorder b = Bukkit.createWorldBorder(); b.setCenter(at); b.setSize(20); p.setWorldBorder(b); }
            case "noborder" -> p.setWorldBorder(null);
            case "pack" -> { p.setResourcePack(UUID.fromString("00000000-0000-0001-0000-000000000002"), "http://127.0.0.1:9/p.zip", (byte[]) null, Component.text("Take it"), false); }
            case "text" -> p.getWorld().spawn(p.getEyeLocation(), TextDisplay.class, t -> { t.text(Component.text("Hello")); t.setBillboard(Display.Billboard.CENTER); t.setSeeThrough(true); t.setBackgroundColor(Color.fromARGB(64, 1, 2, 3)); });
            case "item" -> p.getWorld().spawn(p.getEyeLocation(), ItemDisplay.class, t -> { t.setItemStack(new ItemStack(Material.DIAMOND)); t.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI); });
            case "stand" -> { ArmorStand s = p.getWorld().spawn(p.getLocation(), ArmorStand.class); s.setVisible(false); s.setMarker(true); s.setSmall(true); s.setCustomName("Stand"); s.setCustomNameVisible(true); s.getEquipment().setHelmet(new ItemStack(Material.STONE)); }
            case "villager" -> { Villager v = p.getWorld().spawn(p.getLocation(), Villager.class); v.setAI(false); v.setProfession(Villager.Profession.FARMER); v.setVillagerType(Villager.Type.DESERT); v.setVillagerLevel(3); v.setAdult();
                MerchantRecipe r = new MerchantRecipe(new ItemStack(Material.DIAMOND), 5); r.addIngredient(new ItemStack(Material.DIRT, 3)); v.setRecipes(List.of(r)); p.openMerchant(v, true); }
            case "falling" -> p.getWorld().spawnFallingBlock(at.clone().add(2, 4, 0), Material.GOLD_BLOCK.createBlockData());
            case "frame" -> { at.clone().add(0, 1, 2).getBlock().setType(Material.STONE); ItemFrame f = p.getWorld().spawn(at.clone().add(0, 1, 1), ItemFrame.class, x -> x.setFacingDirection(org.bukkit.block.BlockFace.NORTH, true)); f.setItem(new ItemStack(Material.APPLE)); f.setVisible(false); f.setRotation(Rotation.CLOCKWISE); }
            case "snapshot" -> { Pig pig = p.getWorld().spawn(p.getLocation(), Pig.class); pig.customName(Component.text("Oink")); pig.setBaby(); EntitySnapshot s = pig.createSnapshot(); pig.remove(); Entity copy = s.createEntity(p.getLocation()); p.sendMessage(copy.getType() + " " + copy.getName() + " " + ((Pig) copy).isAdult()); }
            default -> p.sendMessage("?");
        }
        p.sendMessage("done " + a[0]);
        return true;
    }
}
