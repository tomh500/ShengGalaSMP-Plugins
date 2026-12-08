package top.luotiany1.duilisauce;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Crafter;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.KnowledgeBookMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.meta.components.FoodComponent;
import org.bukkit.inventory.recipe.CraftingBookCategory;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionType;

public final class DuiliSauce extends JavaPlugin implements Listener {
    private static final UUID RESOURCE_PACK_ID = UUID.fromString("c840fb17-4c93-4e4c-8a05-3155cc7ade23");
    private static final String PACK_PROMPT = "加载资源包以显示对立酱的外观";
    private static final int NUTRITION = 12;
    private static final float SATURATION = 14.4f;

    private NamespacedKey sauceKey;
    private boolean recipeRegistered;
    private String packUrl;
    private byte[] packHash;
    private boolean packRequired;

    @Override
    public void onEnable() {
        sauceKey = new NamespacedKey(this, "duili_sauce");
        saveDefaultConfig();
        readPackConfiguration();

        ShapelessRecipe recipe = new ShapelessRecipe(sauceKey, createSauce());
        recipe.setCategory(CraftingBookCategory.MISC);
        recipe.addIngredient(new RecipeChoice.ExactChoice(waterBottle()));
        recipe.addIngredient(Material.COOKED_BEEF);
        recipe.addIngredient(Material.COOKED_CHICKEN);
        recipeRegistered = Bukkit.addRecipe(recipe);
        if (!recipeRegistered) {
            throw new IllegalStateException("Recipe already registered: " + sauceKey);
        }
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getOnlinePlayers().forEach(this::preparePlayer);
    }

    @Override
    public void onDisable() {
        if (recipeRegistered) {
            Bukkit.removeRecipe(sauceKey);
            recipeRegistered = false;
        }
    }

    private ItemStack createSauce() {
        ItemStack item = new ItemStack(Material.MUSHROOM_STEW);
        ItemMeta meta = item.getItemMeta();
        meta.setItemName("对立酱");
        meta.setItemModel(sauceKey);
        FoodComponent food = meta.getFood();
        food.setNutrition(NUTRITION);
        food.setSaturation(SATURATION);
        food.setCanAlwaysEat(false);
        meta.setFood(food);
        // Replace the vanilla bowl. Let Minecraft process the single remainder.
        meta.setUseRemainder(new ItemStack(Material.GLASS_BOTTLE));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack waterBottle() {
        ItemStack water = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) water.getItemMeta();
        meta.setBasePotionType(PotionType.WATER);
        water.setItemMeta(meta);
        return water;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player) || args.length > 1) {
            return false;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("recipe")) {
            player.discoverRecipe(sauceKey);
            player.sendMessage("对立酱：水瓶 ×1、熟牛排 ×1、熟鸡肉 ×1，无序合成。可在工作台配方书中查看。");
            return true;
        }
        ItemStack stack;
        if (args[0].equalsIgnoreCase("book")) {
            stack = new ItemStack(Material.KNOWLEDGE_BOOK);
            KnowledgeBookMeta meta = (KnowledgeBookMeta) stack.getItemMeta();
            meta.setItemName("知识之书：对立酱");
            meta.addRecipe(sauceKey);
            stack.setItemMeta(meta);
        } else if (args[0].equalsIgnoreCase("give")) {
            if (!player.hasPermission("duilisauce.give")) {
                player.sendMessage("你没有领取对立酱的权限。");
                return true;
            }
            stack = createSauce();
        } else {
            return false;
        }
        if (!player.getInventory().addItem(stack).isEmpty()) {
            player.sendMessage("背包已满，无法领取。");
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        if (isSauceRecipe(event.getRecipe()) && !validInputs(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (isSauceRecipe(event.getRecipe()) && !validInputs(event.getInventory().getMatrix())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCrafterCraft(CrafterCraftEvent event) {
        if (isSauceRecipe(event.getRecipe())
                && (!(event.getBlock().getState() instanceof Crafter crafter)
                || !validInputs(crafter.getInventory().getContents()))) {
            event.setCancelled(true);
        }
    }

    private boolean isSauceRecipe(Recipe recipe) {
        return recipe instanceof Keyed keyed && sauceKey.equals(keyed.getKey());
    }

    // The server's shapeless matcher can resolve exact choices by material alone.
    private static boolean validInputs(ItemStack[] matrix) {
        int water = 0;
        int beef = 0;
        int chicken = 0;
        for (ItemStack item : matrix) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            switch (item.getType()) {
                case POTION -> {
                    if (!(item.getItemMeta() instanceof PotionMeta potion)
                            || potion.getBasePotionType() != PotionType.WATER || potion.hasCustomEffects()) {
                        return false;
                    }
                    water++;
                }
                case COOKED_BEEF -> beef++;
                case COOKED_CHICKEN -> chicken++;
                default -> {
                    return false;
                }
            }
        }
        return water == 1 && beef == 1 && chicken == 1;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        preparePlayer(event.getPlayer());
    }

    private void preparePlayer(Player player) {
        player.discoverRecipe(sauceKey);
        if (packUrl != null) {
            player.addResourcePack(RESOURCE_PACK_ID, packUrl, packHash, PACK_PROMPT, packRequired);
        }
    }

    private void readPackConfiguration() {
        String configured = getConfig().getString("resource-pack.url", "").trim();
        if (configured.isEmpty()) {
            getLogger().warning("Java resource pack is disabled until resource-pack.url is configured.");
            return;
        }

        URI uri = URI.create(configured);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!(scheme.equals("https") || scheme.equals("http")) || uri.getHost() == null
                || uri.getUserInfo() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("resource-pack.url must be a direct HTTP(S) pack URL.");
        }
        try (InputStream hash = getResource("resource-pack.sha1")) {
            if (hash == null) {
                throw new IllegalStateException("Missing Java resource pack SHA-1 in the plugin.");
            }
            byte[] digest = HexFormat.of().parseHex(new String(hash.readAllBytes(),
                    java.nio.charset.StandardCharsets.US_ASCII).trim());
            if (digest.length != 20) {
                throw new IllegalStateException("Invalid Java resource pack SHA-1 in the plugin.");
            }
            packHash = digest;
        } catch (IOException failure) {
            throw new IllegalStateException("Unable to read Java resource pack SHA-1.", failure);
        }
        packUrl = uri.toASCIIString();
        packRequired = getConfig().getBoolean("resource-pack.required", true);
    }
}
