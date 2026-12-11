package com.goldshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

public class GoldShopPlugin extends JavaPlugin implements Listener {

    private static final int MAX_ITEMS = 10;
    private static final int[] ITEM_SLOTS = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24};
    private static final int BALANCE_SLOT = 4;
    private static final int CLOSE_SLOT = 40;
    private static final int BACKPACK_BUTTON_SLOT = 41;

    private static final int BACKPACK_STORAGE_SIZE = 27;
    private static final int BACKPACK_GUI_SIZE = 36;
    private static final int BACKPACK_BACK_SLOT = 31;
    private static final int BACKPACK_CLOSE_SLOT = 35;

    private NamespacedKey itemKeyTag;
    private File backpacksFile;
    private FileConfiguration backpacksConfig;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadBackpacksFile();
        this.itemKeyTag = new NamespacedKey(this, "shop_item_key");
        getServer().getPluginManager().registerEvents(this, this);
    }

    private void loadBackpacksFile() {
        backpacksFile = new File(getDataFolder(), "backpacks.yml");
        if (!backpacksFile.exists()) {
            try {
                getDataFolder().mkdirs();
                backpacksFile.createNewFile();
            } catch (IOException e) {
                getLogger().severe("Could not create backpacks.yml!");
            }
        }
        backpacksConfig = YamlConfiguration.loadConfiguration(backpacksFile);
    }

    private void saveBackpacksFile() {
        try {
            backpacksConfig.save(backpacksFile);
        } catch (IOException e) {
            getLogger().severe("Could not save backpacks.yml!");
        }
    }

    private static class ShopHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }
    }

    private static class BackpackHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }
    }

    private void openBackpack(Player player) {
        BackpackHolder holder = new BackpackHolder();
        Inventory bp = Bukkit.createInventory(holder, BACKPACK_GUI_SIZE,
                Component.text("BACKPACK", NamedTextColor.DARK_AQUA, TextDecoration.BOLD));
        holder.setInventory(bp);

        ItemStack[] contents = loadBackpackContents(player.getUniqueId());
        for (int i = 0; i < BACKPACK_STORAGE_SIZE; i++) {
            bp.setItem(i, contents[i]);
        }

        ItemStack border = createFiller(Material.BLACK_STAINED_GLASS_PANE, Component.empty());
        for (int i = BACKPACK_STORAGE_SIZE; i < BACKPACK_GUI_SIZE; i++) {
            bp.setItem(i, border);
        }

        ItemStack backBtn = new ItemStack(Material.ARROW);
        ItemMeta backMeta = backBtn.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(Component.text("Back to Shop", NamedTextColor.YELLOW, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
            backMeta.lore(List.of(
                    Component.text("> Click to return to Gold Shop", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            backBtn.setItemMeta(backMeta);
        }
        bp.setItem(BACKPACK_BACK_SLOT, backBtn);

        ItemStack closeBtn = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = closeBtn.getItemMeta();
        if (closeMeta != null) {
            closeMeta.displayName(Component.text("Close", NamedTextColor.RED, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
            closeBtn.setItemMeta(closeMeta);
        }
        bp.setItem(BACKPACK_CLOSE_SLOT, closeBtn);

        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 1.1f);
        player.openInventory(bp);
    }

    private ItemStack[] loadBackpackContents(UUID uuid) {
        ItemStack[] contents = new ItemStack[BACKPACK_STORAGE_SIZE];
        String base = "players." + uuid.toString();
        for (int i = 0; i < BACKPACK_STORAGE_SIZE; i++) {
            if (backpacksConfig.isItemStack(base + "." + i)) {
                contents[i] = backpacksConfig.getItemStack(base + "." + i);
            }
        }
        return contents;
    }

    private void saveBackpackContents(UUID uuid, ItemStack[] contents) {
        String base = "players." + uuid.toString();
        backpacksConfig.set(base, null);
        for (int i = 0; i < Math.min(contents.length, BACKPACK_STORAGE_SIZE); i++) {
            if (contents[i] != null && contents[i].getType() != Material.AIR) {
                backpacksConfig.set(base + "." + i, contents[i]);
            }
        }
        saveBackpacksFile();
    }

    private boolean addItemToBackpack(UUID uuid, ItemStack item) {
        ItemStack[] contents = loadBackpackContents(uuid);
        ItemStack toAdd = item.clone();

        for (int i = 0; i < BACKPACK_STORAGE_SIZE; i++) {
            ItemStack slot = contents[i];
            if (slot != null && slot.isSimilar(toAdd) && slot.getAmount() < slot.getMaxStackSize()) {
                int space = slot.getMaxStackSize() - slot.getAmount();
                int transfer = Math.min(space, toAdd.getAmount());
                slot.setAmount(slot.getAmount() + transfer);
                toAdd.setAmount(toAdd.getAmount() - transfer);
                if (toAdd.getAmount() <= 0) {
                    saveBackpackContents(uuid, contents);
                    return true;
                }
            }
        }

        for (int i = 0; i < BACKPACK_STORAGE_SIZE; i++) {
            if (contents[i] == null || contents[i].getType() == Material.AIR) {
                contents[i] = toAdd;
                saveBackpackContents(uuid, contents);
                return true;
            }
        }

        return false;
    }

    private void openShop(Player player) {
        ShopHolder holder = new ShopHolder();
        Component title = Component.text("GOLD SHOP", NamedTextColor.GOLD, TextDecoration.BOLD);
        Inventory gui = Bukkit.createInventory(holder, 45, title);
        holder.setInventory(gui);

        ItemStack blackGlass = createFiller(Material.BLACK_STAINED_GLASS_PANE, Component.empty());
        ItemStack yellowGlass = createFiller(Material.YELLOW_STAINED_GLASS_PANE, Component.empty());
        ItemStack emptySlot = createFiller(Material.GRAY_STAINED_GLASS_PANE,
                Component.text("Empty Slot", NamedTextColor.DARK_GRAY).decoration(TextDecoration.ITALIC, false));

        for (int i = 0; i < 45; i++) {
            gui.setItem(i, blackGlass);
        }

        int[] corners = {0, 8, 36, 44};
        for (int c : corners) {
            gui.setItem(c, yellowGlass);
        }

        for (int slot : ITEM_SLOTS) {
            gui.setItem(slot, emptySlot);
        }

        // Balance indicator (Inventory + Backpack)
        int invGold = countGoldInArray(player.getInventory().getContents());
        int bpGold = countGoldInArray(loadBackpackContents(player.getUniqueId()));
        int totalGold = invGold + bpGold;
        int balBlocks = totalGold / 9;
        int balIngots = totalGold % 9;

        ItemStack balanceItem = new ItemStack(Material.GOLD_BLOCK);
        ItemMeta balMeta = balanceItem.getItemMeta();
        if (balMeta != null) {
            balMeta.displayName(Component.text("Your Gold Balance", NamedTextColor.GOLD, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
            List<Component> balLore = List.of(
                    Component.text("Total: ", NamedTextColor.GRAY)
                            .append(Component.text(totalGold + " Gold Ingots", NamedTextColor.YELLOW))
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("(" + balBlocks + " Gold Blocks + " + balIngots + " Ingots)", NamedTextColor.DARK_GRAY)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("Inv: " + invGold + " | Backpack: " + bpGold, NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
            );
            balMeta.lore(balLore);
            balanceItem.setItemMeta(balMeta);
        }
        gui.setItem(BALANCE_SLOT, balanceItem);

        // Close button
        ItemStack closeBtn = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = closeBtn.getItemMeta();
        if (closeMeta != null) {
            closeMeta.displayName(Component.text("Close Shop", NamedTextColor.RED, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
            closeBtn.setItemMeta(closeMeta);
        }
        gui.setItem(CLOSE_SLOT, closeBtn);

        // Backpack button
        ItemStack bpBtn = new ItemStack(Material.CHEST);
        ItemMeta bpMeta = bpBtn.getItemMeta();
        if (bpMeta != null) {
            bpMeta.displayName(Component.text("Open Backpack", NamedTextColor.AQUA, TextDecoration.BOLD)
                    .decoration(TextDecoration.ITALIC, false));
            bpMeta.lore(List.of(
                    Component.text("Store up to 27 items", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("> Click to open", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false)
            ));
            bpBtn.setItemMeta(bpMeta);
        }
        gui.setItem(BACKPACK_BUTTON_SLOT, bpBtn);

        // Populate up to 10 shop items
        ConfigurationSection section = getConfig().getConfigurationSection("items");
        if (section != null) {
            int index = 0;
            for (String key : section.getKeys(false)) {
                if (index >= MAX_ITEMS) break;
                ItemStack displayItem = loadItemStack(key);
                if (displayItem == null) continue;

                int price = section.getInt(key + ".price", 0);
                int blocks = price / 9;
                int ingots = price % 9;

                ItemMeta meta = displayItem.getItemMeta();
                if (meta != null) {
                    if (!meta.hasDisplayName()) {
                        meta.displayName(Component.text(key.toUpperCase(), NamedTextColor.AQUA, TextDecoration.BOLD)
                                .decoration(TextDecoration.ITALIC, false));
                    }

                    List<Component> lore = meta.hasLore() && meta.lore() != null
                            ? new ArrayList<>(meta.lore())
                            : new ArrayList<>();
                    lore.add(Component.empty());
                    lore.add(Component.text("Price: ", NamedTextColor.GRAY)
                            .append(Component.text(price + " Gold Ingots", NamedTextColor.GOLD, TextDecoration.BOLD))
                            .decoration(TextDecoration.ITALIC, false));
                    if (blocks > 0) {
                        lore.add(Component.text("or " + blocks + " Gold Blocks" + (ingots > 0 ? " + " + ingots + " Ingots" : ""),
                                NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
                    }
                    lore.add(Component.empty());
                    boolean canAfford = totalGold >= price;
                    if (canAfford) {
                        lore.add(Component.text("> Click to buy", NamedTextColor.GREEN, TextDecoration.BOLD)
                                .decoration(TextDecoration.ITALIC, false));
                        lore.add(Component.text("> Shift-Click to buy into Backpack", NamedTextColor.AQUA)
                                .decoration(TextDecoration.ITALIC, false));
                    } else {
                        lore.add(Component.text("x Not enough gold!", NamedTextColor.RED)
                                .decoration(TextDecoration.ITALIC, false));
                    }

                    meta.lore(lore);
                    meta.getPersistentDataContainer().set(itemKeyTag, PersistentDataType.STRING, key);
                    displayItem.setItemMeta(meta);
                }
                gui.setItem(ITEM_SLOTS[index++], displayItem);
            }
        }

        player.openInventory(gui);
    }

    private ItemStack createFiller(Material material, Component name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack loadItemStack(String key) {
        String path = "items." + key;
        if (getConfig().isItemStack(path + ".item")) {
            ItemStack saved = getConfig().getItemStack(path + ".item");
            if (saved != null) {
                ItemStack clone = saved.clone();
                clone.setAmount(1);
                return clone;
            }
        }
        String matName = getConfig().getString(path + ".material", "");
        Material mat = Material.matchMaterial(matName);
        return mat != null ? new ItemStack(mat, 1) : null;
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof BackpackHolder && event.getPlayer() instanceof Player player) {
            saveBackpackContents(player.getUniqueId(), event.getInventory().getContents());
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof BackpackHolder) {
            if (!(event.getWhoClicked() instanceof Player player)) return;
            int rawSlot = event.getRawSlot();
            if (rawSlot >= BACKPACK_STORAGE_SIZE && rawSlot < BACKPACK_GUI_SIZE) {
                event.setCancelled(true);
                if (rawSlot == BACKPACK_BACK_SLOT) {
                    saveBackpackContents(player.getUniqueId(), event.getInventory().getContents());
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1f);
                    openShop(player);
                } else if (rawSlot == BACKPACK_CLOSE_SLOT) {
                    saveBackpackContents(player.getUniqueId(), event.getInventory().getContents());
                    player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1f);
                    player.closeInventory();
                }
            }
            return;
        }

        if (!(event.getInventory().getHolder() instanceof ShopHolder)) return;
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getRawSlot() >= 45 || event.getRawSlot() < 0) return;

        if (event.getRawSlot() == CLOSE_SLOT) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1f);
            player.closeInventory();
            return;
        }

        if (event.getRawSlot() == BACKPACK_BUTTON_SLOT) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1f);
            openBackpack(player);
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR || !clicked.hasItemMeta()) return;

        String key = clicked.getItemMeta().getPersistentDataContainer().get(itemKeyTag, PersistentDataType.STRING);
        if (key == null || !getConfig().contains("items." + key)) return;

        int price = getConfig().getInt("items." + key + ".price");
        ItemStack reward = loadItemStack(key);
        if (reward == null) return;

        int invGold = countGoldInArray(player.getInventory().getContents());
        ItemStack[] bpContents = loadBackpackContents(player.getUniqueId());
        int bpGold = countGoldInArray(bpContents);
        int totalGold = invGold + bpGold;

        if (totalGold < price) {
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            player.sendMessage(Component.text("You don't have enough Gold! Need " + price + " Gold Ingots (You have " + totalGold + ").", NamedTextColor.RED));
            return;
        }

        boolean toBackpack = event.isShiftClick() || player.getInventory().firstEmpty() == -1;
        if (toBackpack) {
            deductGold(player, price, invGold, bpGold);
            if (addItemToBackpack(player.getUniqueId(), reward)) {
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
                player.sendMessage(Component.text("Purchased " + key.toUpperCase() + " into your Backpack for " + price + " Gold!", NamedTextColor.GREEN));
                openShop(player);
            } else {
                giveGoldToInventory(player, price);
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
                player.sendMessage(Component.text("Both your Inventory and Backpack are full!", NamedTextColor.RED));
            }
            return;
        }

        deductGold(player, price, invGold, bpGold);
        player.getInventory().addItem(reward);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
        player.sendMessage(Component.text("Purchased " + key.toUpperCase() + " for " + price + " Gold!", NamedTextColor.GREEN));
        openShop(player);
    }

    private int countGoldInArray(ItemStack[] items) {
        int total = 0;
        for (ItemStack item : items) {
            if (item == null) continue;
            if (item.getType() == Material.GOLD_INGOT) {
                total += item.getAmount();
            } else if (item.getType() == Material.GOLD_BLOCK) {
                total += item.getAmount() * 9;
            }
        }
        return total;
    }

    private void deductGold(Player player, int price, int invGold, int bpGold) {
        if (invGold >= price) {
            clearGoldFromInventory(player);
            giveGoldToInventory(player, invGold - price);
        } else {
            clearGoldFromInventory(player);
            int remainingToPay = price - invGold;
            ItemStack[] bp = loadBackpackContents(player.getUniqueId());
            for (int i = 0; i < bp.length; i++) {
                if (bp[i] != null && (bp[i].getType() == Material.GOLD_INGOT || bp[i].getType() == Material.GOLD_BLOCK)) {
                    bp[i] = null;
                }
            }
            saveBackpackContents(player.getUniqueId(), bp);

            int bpChange = bpGold - remainingToPay;
            int blocks = bpChange / 9;
            int ingots = bpChange % 9;
            if (blocks > 0 && !addItemToBackpack(player.getUniqueId(), new ItemStack(Material.GOLD_BLOCK, blocks))) {
                giveOrDrop(player, new ItemStack(Material.GOLD_BLOCK, blocks));
            }
            if (ingots > 0 && !addItemToBackpack(player.getUniqueId(), new ItemStack(Material.GOLD_INGOT, ingots))) {
                giveOrDrop(player, new ItemStack(Material.GOLD_INGOT, ingots));
            }
        }
    }

    private void clearGoldFromInventory(Player player) {
        for (int i = 0; i < player.getInventory().getSize(); i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item != null && (item.getType() == Material.GOLD_INGOT || item.getType() == Material.GOLD_BLOCK)) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    private void giveGoldToInventory(Player player, int goldAmount) {
        int blocks = goldAmount / 9;
        int ingots = goldAmount % 9;
        if (blocks > 0) giveOrDrop(player, new ItemStack(Material.GOLD_BLOCK, blocks));
        if (ingots > 0) giveOrDrop(player, new ItemStack(Material.GOLD_INGOT, ingots));
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(stack);
        for (ItemStack left : overflow.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), left);
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        if (command.getName().equalsIgnoreCase("backpack")) {
            openBackpack(player);
            return true;
        }

        if (args.length == 0) {
            openShop(player);
            return true;
        }

        if (!player.hasPermission("goldshop.admin")) {
            player.sendMessage(Component.text("Only OP can use this command!", NamedTextColor.RED));
            return true;
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "add" -> {
                if (args.length < 3) {
                    player.sendMessage(Component.text("Usage: /shop add <name> <gold_price> (hold item in hand)", NamedTextColor.YELLOW));
                    return true;
                }
                ConfigurationSection section = getConfig().getConfigurationSection("items");
                String name = args[1].toLowerCase();
                if (section != null && !section.contains(name) && section.getKeys(false).size() >= MAX_ITEMS) {
                    player.sendMessage(Component.text("Shop is full (max 10 items)! Remove an old item first using /shop remove <name>.", NamedTextColor.RED));
                    return true;
                }
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand.getType() == Material.AIR) {
                    player.sendMessage(Component.text("Please hold the item you want to sell in your main hand!", NamedTextColor.RED));
                    return true;
                }
                try {
                    int price = Integer.parseInt(args[2]);
                    if (price <= 0) throw new NumberFormatException();

                    ItemStack toSave = hand.clone();
                    toSave.setAmount(1);
                    getConfig().set("items." + name + ".item", toSave);
                    getConfig().set("items." + name + ".material", hand.getType().name());
                    getConfig().set("items." + name + ".price", price);
                    saveConfig();
                    player.sendMessage(Component.text("Added " + name + " for " + price + " Gold to the shop!", NamedTextColor.GREEN));
                } catch (NumberFormatException e) {
                    player.sendMessage(Component.text("Price must be a positive number!", NamedTextColor.RED));
                }
            }
            case "remove" -> {
                if (args.length < 2) {
                    player.sendMessage(Component.text("Usage: /shop remove <name>", NamedTextColor.YELLOW));
                    return true;
                }
                String name = args[1].toLowerCase();
                if (!getConfig().contains("items." + name)) {
                    player.sendMessage(Component.text("Item '" + name + "' not found in the shop!", NamedTextColor.RED));
                    return true;
                }
                getConfig().set("items." + name, null);
                saveConfig();
                player.sendMessage(Component.text("Removed " + name + " from the shop!", NamedTextColor.GREEN));
            }
            case "setprice" -> {
                if (args.length < 3) {
                    player.sendMessage(Component.text("Usage: /shop setprice <name> <new_price>", NamedTextColor.YELLOW));
                    return true;
                }
                String name = args[1].toLowerCase();
                if (!getConfig().contains("items." + name)) {
                    player.sendMessage(Component.text("Item '" + name + "' not found in the shop!", NamedTextColor.RED));
                    return true;
                }
                try {
                    int price = Integer.parseInt(args[2]);
                    if (price <= 0) throw new NumberFormatException();
                    getConfig().set("items." + name + ".price", price);
                    saveConfig();
                    player.sendMessage(Component.text("Updated price of " + name + " to " + price + " Gold!", NamedTextColor.GREEN));
                } catch (NumberFormatException e) {
                    player.sendMessage(Component.text("Price must be a positive number!", NamedTextColor.RED));
                }
            }
            case "reload" -> {
                reloadConfig();
                loadBackpacksFile();
                player.sendMessage(Component.text("Reloaded GoldShop config and backpacks!", NamedTextColor.GREEN));
            }
            default -> player.sendMessage(Component.text("Usage: /shop [add|remove|setprice|reload]", NamedTextColor.YELLOW));
        }
        return true;
    }
}
