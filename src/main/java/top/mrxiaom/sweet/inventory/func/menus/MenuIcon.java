package top.mrxiaom.sweet.inventory.func.menus;

import com.google.common.collect.Lists;
import de.tr7zw.changeme.nbtapi.NBT;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.mrxiaom.pluginbase.api.IAction;
import top.mrxiaom.pluginbase.func.gui.IModifier;
import top.mrxiaom.pluginbase.func.gui.LoadedIcon;
import top.mrxiaom.pluginbase.utils.*;
import top.mrxiaom.pluginbase.utils.depend.PAPI;
import top.mrxiaom.sweet.inventory.SweetInventory;
import top.mrxiaom.sweet.inventory.fixer.ItemDupeFixer;
import top.mrxiaom.sweet.inventory.requirements.IRequirement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static top.mrxiaom.pluginbase.func.gui.IModifier.fit;
import static top.mrxiaom.sweet.inventory.func.menus.MenuConfig.getBoolean;
import static top.mrxiaom.sweet.inventory.requirements.RequirementsRegistry.loadRequirements;
import static top.mrxiaom.sweet.inventory.utils.ActionUtils.loadActions;

public class MenuIcon {
    private final SweetInventory plugin = SweetInventory.getInstance();
    private final @NotNull ConfigurationSection section;
    private final @NotNull String id;
    private final @NotNull List<Character> slots;
    private final @Nullable List<Integer> pageSequence;
    private final @Nullable List<Integer> menuSequence;
    private final @NotNull String material;
    private final @NotNull List<ItemFlag> itemFlags;
    private final int amount;
    private final @NotNull String display;
    private final @NotNull List<String> lore;
    private final boolean resetLore;
    private final boolean glow;
    private final @Nullable Integer customModelData;
    private final @Nullable String itemModel;
    private final @Nullable String tooltipStyle;
    private final boolean hideTooltip;
    private final boolean tooltipSplitLines;
    private final @NotNull Map<String, String> nbtStrings;
    private final @NotNull Map<String, String> nbtInts;
    private final boolean needsUpdate;
    private final int priority;
    private final long clickCooldownMs;
    private final @NotNull List<IRequirement> viewRequirements;
    private final @NotNull List<IAction> viewDenyCommands;
    private final @Nullable Click leftClick;
    private final @Nullable Click rightClick;
    private final @Nullable Click shiftLeftClick;
    private final @Nullable Click shiftRightClick;
    private final @Nullable Click dropClick;
    private final @Nullable Click ctrlDropClick;
    private final @NotNull ListPair<String, Object> extraValues;

    protected MenuIcon(boolean alt, @NotNull ConfigurationSection config, @NotNull String id, @NotNull MenuIconLoadContext context) {
        this.id = id;
        this.section = config;
        this.slots = loadSlots(alt, config);
        if (slots.isEmpty()) {
            throw new IllegalArgumentException("没有将图标 " + id + " 添加到布局的任意格子中");
        }
        this.menuSequence = parseSequence(config, alt ? "菜单格子顺序" : "menu-sequence", context.autoMenuSequence());
        this.pageSequence = parseSequence(config, alt ? "分页格子顺序" : "page-sequence", context.autoPageSequence());
        ConfigurationSection section;

        String material, materialStr = config.getString(alt ? "物品" : "material");
        if (materialStr != null) {
            if (!materialStr.contains(":") && config.contains(alt ? "子ID" : "data")) { // 兼容旧的选项
                material = materialStr + ":" + config.getInt(alt ? "子ID" : "data");
            } else material = materialStr;
        } else material = "PAPER";
        this.material = material;

        this.itemFlags = new ArrayList<>();
        for (String s : config.getStringList(alt ? "物品标记" : "item-flags")) {
            ItemFlag itemFlag = Util.valueOrNull(ItemFlag.class, s);
            if (itemFlag != null) {
                this.itemFlags.add(itemFlag);
            }
        }

        this.amount = config.getInt(alt ? "数量" : "amount", 1);
        if (config.contains("display_name")) {
            // DeluxeMenus fallback
            this.display = config.getString("display_name", "");
        } else {
            this.display = config.getString(alt ? "名字" : "display", "");
        }
        this.lore = config.getStringList(alt ? "描述" : "lore");
        this.resetLore = config.getBoolean(alt ? "重设描述" : "reset-lore");
        this.glow = getBoolean(alt, config, alt ? "发光" : "glow");
        this.customModelData = config.contains(alt ? "模型数据" : "custom-model-data") ? config.getInt(alt ? "模型数据" : "custom-model-data") : null;
        this.itemModel = config.getString(alt ? "物品模型" : "item-model", null);
        this.tooltipStyle = config.getString(alt ? "提示框样式" : "tooltip-style", null);
        this.hideTooltip = config.getBoolean(alt ? "隐藏提示框" : "hide-tooltip", false);
        this.tooltipSplitLines = config.getBoolean(alt ? "描述自动换行" : "tooltip-split-lines", false);
        this.nbtStrings = new HashMap<>();
        section = config.getConfigurationSection(alt ? "nbt字符串" : "nbt-strings");
        if (section != null) for (String key : section.getKeys(false)) {
            nbtStrings.put(key, section.getString(key, ""));
        }
        this.nbtInts = new HashMap<>();
        section = config.getConfigurationSection(alt ? "nbt整数" : "nbt-ints");
        if (section != null) for (String key : section.getKeys(false)) {
            nbtInts.put(key, section.getString(key, ""));
        }

        this.needsUpdate = getBoolean(alt, config, alt ? "需要更新" : "needs-update");
        this.priority = config.getInt(alt ? "优先级" : "priority");
        this.clickCooldownMs = Math.max(0, (int) (config.getDouble(alt ? "点击冷却" : "click-cooldown", 0.0) * 1000));
        this.viewRequirements = loadRequirements(alt, config, alt ? "查看图标" : "view");
        this.viewDenyCommands = new ArrayList<>();
        this.viewDenyCommands.addAll(loadActions(config, alt ? "查看图标.不满足需求执行" : "view.deny-commands"));
        this.viewDenyCommands.addAll(loadActions(config, alt ? "查看图标不满足需求执行" : "view-deny-commands"));
        this.leftClick = Click.load(alt, config, alt ? "左键点击" : "left-click");
        this.rightClick = Click.load(alt, config, alt ? "右键点击" : "right-click");
        this.shiftLeftClick = Click.load(alt, config, alt ? "Shift左键点击" : "shift-left-click");
        this.shiftRightClick = Click.load(alt, config, alt ? "Shift右键点击" : "shift-right-click");
        this.dropClick = Click.load(alt, config, alt ? "Q键点击" : "drop-click");
        this.ctrlDropClick = Click.load(alt, config, alt ? "Ctrl+Q键点击" : "ctrl-drop-click");
        this.extraValues = new ListPair<>();
        for (String key : config.getKeys(true)) {
            if (config.isConfigurationSection(key) || config.isList(key)) continue;
            String value = config.getString(key);
            this.extraValues.add("${this." + key + "}", value);
        }
    }

    @Nullable
    private static List<Integer> parseSequence(ConfigurationSection config, String key, AtomicInteger autoSequence) {
        if (config.contains(key)) {
            if ("auto".equalsIgnoreCase(config.getString(key))) {
                return Lists.newArrayList(autoSequence.getAndAdd(1));
            }
            if (config.isInt(key)) {
                return Lists.newArrayList(config.getInt(key));
            }
            if (config.isList(key)) {
                return config.getIntegerList(key);
            }
        }
        return null;
    }

    public SweetInventory plugin() {
        return plugin;
    }

    /**
     * 获取菜单图标配置
     */
    @NotNull
    public ConfigurationSection section() {
        return section;
    }

    /**
     * 获取菜单图标 ID，即图标在配置中的名称
     */
    @NotNull
    public String id() {
        return id;
    }

    /**
     * 获取图标物品类型
     */
    @NotNull
    public String material() {
        return material;
    }

    /**
     * 获取物品标记
     */
    @NotNull
    public List<ItemFlag> itemFlags() {
        return itemFlags;
    }

    /**
     * 获取图标物品数量
     */
    public int amount() {
        return amount;
    }

    /**
     * 获取图标物品显示名称
     */
    @NotNull
    public String display() {
        return display;
    }

    /**
     * 获取图标物品描述
     */
    @NotNull
    public List<String> lore() {
        return lore;
    }

    /**
     * 获取图标是否发光（即是否添加附魔光泽）
     */
    public boolean glow() {
        return glow;
    }

    /**
     * 获取图标物品的自定义模型数据值，用于修改图标贴图
     */
    @Nullable
    public Integer customModelData() {
        return customModelData;
    }

    /**
     * 添加物品模型标记 (命名空间:键)
     */
    @Nullable
    public String itemModel() {
        return itemModel;
    }

    /**
     * 添加物品悬停提示样式 (命名空间:键)
     */
    @Nullable
    public String tooltipStyle() {
        return tooltipStyle;
    }

    /**
     * 是否隐藏物品悬停提示
     */
    public boolean hideTooltip() {
        return hideTooltip;
    }

    /**
     * 物品描述是否自动换行
     */
    public boolean tooltipSplitLines() {
        return tooltipSplitLines;
    }

    /**
     * 获取图标物品 NBT 标签
     */
    @NotNull
    public Map<String, String> nbtStrings() {
        return nbtStrings;
    }

    /**
     * 获取图标物品 NBT 标签
     */
    @NotNull
    public Map<String, String> nbtInts() {
        return nbtInts;
    }

    /**
     * 获取图标物品会在哪些模板字符上显示
     */
    @NotNull
    public List<Character> slots() {
        return slots;
    }

    /**
     * 获取格子顺序是否在图标配置范围中
     */
    public boolean isInSequence(SlotChar slot) {
        if (slots().contains(slot.value())) {
            if (slot.type().equals(SlotChar.EnumType.MENU)) {
                return isInMenuSequence(slot.sequence());
            }
            if (slot.type().equals(SlotChar.EnumType.PAGE_GUIDE)) {
                return isInPageSequence(slot.sequence());
            }
        }
        return false;
    }

    /**
     * 获取图标物品的菜单位置顺序
     */
    @Nullable
    public List<Integer> menuSequence() {
        return menuSequence;
    }

    /**
     * 获取菜单格子顺序是否在图标配置范围中
     */
    public boolean isInMenuSequence(int sequence) {
        return menuSequence == null || menuSequence.contains(sequence);
    }

    /**
     * 获取图标物品的分页位置顺序
     */
    @Nullable
    public List<Integer> pageSequence() {
        return pageSequence;
    }

    /**
     * 获取分页格子顺序是否在图标配置范围中
     */
    public boolean isInPageSequence(int sequence) {
        return pageSequence == null || pageSequence.contains(sequence);
    }

    /**
     * 生成一个新的物品
     * @param player 玩家，用于替换 PAPI 变量
     * @see LoadedIcon#generateIcon(ItemStack, Player, IModifier, IModifier)
     */
    @NotNull
    public ItemStack generateIcon(@NotNull Player player) {
        return generateIcon(player, null, null);
    }

    /**
     * 生成一个新的物品
     * @param player 玩家，用于替换 PAPI 变量
     * @param displayNameModifier 物品名称修饰器
     * @param loreModifier 物品Lore修饰器
     * @see LoadedIcon#generateIcon(ItemStack, Player, IModifier, IModifier)
     */
    @NotNull
    public ItemStack generateIcon(@NotNull Player player, @Nullable IModifier<String> displayNameModifier, @Nullable IModifier<List<String>> loreModifier) {
        if (material.equals("AIR") || amount == 0) return new ItemStack(Material.AIR);
        ItemStack item = plugin.parseMaterial(player, this);
        return generateIcon(item, player, displayNameModifier, loreModifier);
    }

    /**
     * 基于已有物品，覆盖图标配置到该物品上。这个方法会忽略 <code>material</code> 选项。
     * @param item 原物品
     * @param player 玩家，用于替换 PAPI 变量
     * @return <code>item</code> 的引用
     * @see LoadedIcon#generateIcon(ItemStack, Player, IModifier, IModifier)
     */
    @NotNull
    public ItemStack generateIcon(@Nullable ItemStack item, @NotNull Player player) {
        return generateIcon(item, player, null, null);
    }

    /**
     * 基于已有物品，覆盖图标配置到该物品上。这个方法会忽略 <code>material</code> 选项。
     * @param item 原物品
     * @param player 玩家，用于替换 PAPI 变量
     * @param displayNameModifier 物品名称修饰器
     * @param loreModifier 物品Lore修饰器
     * @return 如果 <code>item</code> 不是 <code>null</code>，返回原物品的引用
     */
    @NotNull
    public ItemStack generateIcon(@Nullable ItemStack item, @NotNull Player player, @Nullable IModifier<String> displayNameModifier, @Nullable IModifier<List<String>> loreModifier) {
        if (item == null || amount == 0) return new ItemStack(Material.AIR);
        item.setAmount(amount);
        applyItemMeta(item, player, displayNameModifier, loreModifier);
        return item;
    }

    /**
     * 应用该图标配置中的 物品名、物品Lore、发光、自定义标记… 等元数据到指定物品
     * @param item 原物品
     * @param player 玩家，用于替换 PAPI 变量
     * @see LoadedIcon#applyItemMeta(ItemStack, Player, IModifier, IModifier)
     */
    public void applyItemMeta(@NotNull ItemStack item, @NotNull Player player) {
        applyItemMeta(item, player, null, null);
    }

    /**
     * 应用该图标配置中的 物品名、物品Lore、发光、自定义标记… 等元数据到指定物品
     * @param item 原物品
     * @param player 玩家，用于替换 PAPI 变量
     * @param displayNameModifier 物品名称修饰器
     * @param loreModifier 物品Lore修饰器
     */
    public void applyItemMeta(@NotNull ItemStack item, @NotNull Player player, @Nullable IModifier<String> displayNameModifier, @Nullable IModifier<List<String>> loreModifier) {
        if (!display.isEmpty()) {
            String displayName = PAPI.setPlaceholders(player, fit(displayNameModifier, Pair.replace(display, extraValues)));
            AdventureItemStack.setItemDisplayName(item, displayName);
        }
        if (!lore.isEmpty()) {
            List<String> loreList = PAPI.setPlaceholders(player, fit(loreModifier, Pair.replace(lore, extraValues)));
            if (resetLore) {
                AdventureItemStack.setItemLoreMiniMessage(item, loreList);
            } else {
                List<Component> lore = AdventureItemStack.getItemLore(item);
                lore.addAll(AdventureUtil.miniMessage(loreList));
                AdventureItemStack.setItemLore(item, lore);
            }
        }
        if (glow) ItemStackUtil.setGlow(item);
        if (customModelData != null) {
            ItemStackUtil.setCustomModelData(item, customModelData);
        }
        if (itemModel != null) {
            ItemStackUtil.setItemModel(item, itemModel);
        }
        if (tooltipStyle != null) {
            ItemStackUtil.setTooltipStyle(item, tooltipStyle);
        }
        if (hideTooltip) {
            ItemStackUtil.setHideTooltip(item, true);
        }
        ItemStackUtil.setTooltipSplitLines(item, tooltipSplitLines);
        NBT.modify(item, nbt -> {
            nbt.setString(ItemDupeFixer.TAG, id);
            if (!nbtStrings.isEmpty() || !nbtInts.isEmpty()) {
                for (Map.Entry<String, String> entry : nbtStrings.entrySet()) {
                    String value = PAPI.setPlaceholders(player, Pair.replace(entry.getValue(), extraValues));
                    nbt.setString(entry.getKey(), value);
                }
                for (Map.Entry<String, String> entry : nbtInts.entrySet()) {
                    String value = PAPI.setPlaceholders(player, Pair.replace(entry.getValue(), extraValues));
                    Integer i = Util.parseInt(value).orElse(null);
                    if (i == null) continue;
                    nbt.setInteger(entry.getKey(), i);
                }
            }
        });
        if (!itemFlags.isEmpty()) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                for (ItemFlag itemFlag : itemFlags) {
                    meta.addItemFlags(itemFlag);
                }
                item.setItemMeta(meta);
            }
        }
    }

    /**
     * 是否需要在 tick 循环中更新物品信息
     */
    public boolean needsUpdate() {
        return needsUpdate;
    }

    /**
     * 图标显示优先级，数值越小越先显示
     */
    public int priority() {
        return priority;
    }

    /**
     * 获取全局图标点击冷却时间 (毫秒)
     */
    public long clickCooldownMs() {
        return clickCooldownMs;
    }

    /**
     * 图标查看需求，不满足需求时不添加图标
     */
    @NotNull
    public List<IRequirement> viewRequirements() {
        return viewRequirements;
    }

    /**
     * 图标查看需求不满足时执行的操作
     */
    @NotNull
    public List<IAction> viewDenyCommands() {
        return viewDenyCommands;
    }

    /**
     * 获取 左键 点击需求与执行操作
     */
    @Nullable
    public Click leftClick() {
        return leftClick;
    }

    /**
     * 获取 右键 点击需求与执行操作
     */
    @Nullable
    public Click rightClick() {
        return rightClick;
    }

    /**
     * 获取 Shift+左键 点击需求与执行操作
     */
    @Nullable
    public Click shiftLeftClick() {
        return shiftLeftClick;
    }

    /**
     * 获取 Shift+右键 点击需求与执行操作
     */
    @Nullable
    public Click shiftRightClick() {
        return shiftRightClick;
    }

    /**
     * 获取 Q键 点击需求与执行操作
     */
    @Nullable
    public Click dropClick() {
        return dropClick;
    }

    /**
     * 获取 Ctrl+Q键 点击需求与执行操作
     */
    @Nullable
    public Click ctrlDropClick() {
        return ctrlDropClick;
    }

    @NotNull
    public ListPair<String, Object> extraValues() {
        return extraValues;
    }

    /**
     * 从配置中加载菜单图标配置
     * @param alt 是否使用中文配置
     * @param section 图标配置
     * @param id 图标ID
     * @throws IllegalArgumentException 当图标配置错误时抛出
     */
    @NotNull
    public static MenuIcon load(boolean alt, @NotNull ConfigurationSection section, @NotNull String id) {
        return load(alt, section, id, MenuIconLoadContext.create());
    }

    /**
     * 从配置中加载菜单图标配置
     * @param alt 是否使用中文配置
     * @param section 图标配置
     * @param id 图标ID
     * @throws IllegalArgumentException 当图标配置错误时抛出
     */
    @NotNull
    public static MenuIcon load(boolean alt, @NotNull ConfigurationSection section, @NotNull String id, @NotNull MenuIconLoadContext context) {
        return new MenuIcon(alt, section, id, context);
    }

    @NotNull
    private static List<Character> loadSlots(boolean alt, @NotNull ConfigurationSection section) {
        List<Character> list = new ArrayList<>();
        String slotKey = alt ? "格子" : "slot";
        String slotsKey = alt ? "格子" : "slots";

        if (section.isList(slotsKey)) {
            list.addAll(section.getCharacterList(slotsKey));
        }
        if (section.isString(slotKey) || section.isInt(slotKey)) {
            String slotStr = section.getString(slotKey, "");
            if (!slotStr.isEmpty()) {
                char[] charArray = slotStr.toCharArray();
                for (char c : charArray) {
                    list.add(c);
                }
            }
        }
        return list;
    }
}
