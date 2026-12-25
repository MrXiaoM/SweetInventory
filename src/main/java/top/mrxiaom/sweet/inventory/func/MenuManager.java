package top.mrxiaom.sweet.inventory.func;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.permissions.Permissible;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import top.mrxiaom.pluginbase.actions.*;
import top.mrxiaom.pluginbase.api.InventoryViewAccessor;
import top.mrxiaom.pluginbase.func.AutoRegister;
import top.mrxiaom.pluginbase.utils.ConfigUtils;
import top.mrxiaom.pluginbase.utils.Util;
import top.mrxiaom.sweet.inventory.SweetInventory;
import top.mrxiaom.sweet.inventory.func.actions.*;
import top.mrxiaom.sweet.inventory.func.menus.MenuConfig;
import top.mrxiaom.sweet.inventory.func.menus.MenuInstance;

import java.io.File;
import java.util.*;

import static top.mrxiaom.sweet.inventory.func.actions.ActionTurnPage.NEXT;
import static top.mrxiaom.sweet.inventory.func.actions.ActionTurnPage.PREV;
import static top.mrxiaom.sweet.inventory.func.menus.MenuConfig.getBoolean;

/**
 * 菜单配置管理器
 */
@AutoRegister
public class MenuManager extends AbstractModule {
    private final MenuCommandManager commandManager;
    private final Map<String, MenuConfig> menus = new HashMap<>();
    private final Map<String, MenuConfig> menusById = new HashMap<>();
    private final File menusFolder;
    private final List<File> menuFolders = new ArrayList<>();
    public MenuManager(SweetInventory plugin) {
        super(plugin);
        this.registerAlternativeProvider();
        this.commandManager = instanceOf(MenuCommandManager.class);
        this.menusFolder = new File(plugin.getDataFolder(), "menus");
        plugin.getScheduler().runTaskTimer(this::onTick, 1L, 1L);
    }

    private void registerAlternativeProvider() {
        ActionProviders.registerActionProvider(input -> {
            if (input instanceof ConfigurationSection) {
                return null;
            } else {
                String s = String.valueOf(input);
                if (s.startsWith("[控制台执行]")) return new ActionConsole(s.substring(7));
                if (s.startsWith("控制台执行:")) return new ActionConsole(s.substring(6));
                if (s.startsWith("[玩家执行]")) return new ActionPlayer(s.substring(6));
                if (s.startsWith("玩家执行:")) return new ActionPlayer(s.substring(5));
                if (s.startsWith("[聊天消息]")) return new ActionMessageAdventure(s.substring(6), null, null, null);
                if (s.startsWith("聊天消息:")) return new ActionMessageAdventure(s.substring(5), null, null, null);
                if (s.startsWith("[动作消息]")) return new ActionActionBar(s.substring(6));
                if (s.startsWith("动作消息:")) return new ActionActionBar(s.substring(5));
                if (s.startsWith("[打开菜单]")) return ActionOpenMenu.of(s.substring(6).trim());
                if (s.startsWith("打开菜单:")) return ActionOpenMenu.of(s.substring(5).trim());
                if (s.startsWith("[open]")) return ActionOpenMenu.of(s.substring(6).trim());
                if (s.startsWith("open:")) return ActionOpenMenu.of(s.substring(5).trim());
                if (s.startsWith("[openguimenu]")) return ActionOpenMenu.of(s.substring(6).trim());
                if (s.startsWith("openguimenu:")) return ActionOpenMenu.of(s.substring(5).trim());
                if (s.startsWith("[连接子服]")) return new ActionConnectServer(s.substring(6));
                if (s.startsWith("连接子服:")) return new ActionConnectServer(s.substring(5));
                if (s.startsWith("[connect]")) return new ActionConnectServer(s.substring(9));
                if (s.startsWith("connect:")) return new ActionConnectServer(s.substring(8));
                //noinspection IfCanBeSwitch
                if (s.equals("[上一页]") || s.equals("上一页") || s.equals("[prev]") || s.equals("prev")) return PREV;
                if (s.equals("[下一页]") || s.equals("下一页") || s.equals("[next]") || s.equals("next")) return NEXT;
                if (s.equals("[刷新]") || s.equals("刷新") || s.equals("[refresh]") || s.equals("refresh")) return ActionRefresh.INSTANCE;
            }
            return null;
        });
        ActionProviders.registerActionProvider(ActionTakeItem.PROVIDER);
        ActionProviders.registerActionProvider(ActionSetVars.PROVIDER);
        ActionProviders.registerActionProvider(ActionReference.PROVIDER);
    }

    private void onTick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            InventoryViewAccessor view = Util.getOpenInventory(player);
            InventoryHolder holder = view.getTopInventory().getHolder();
            if (holder instanceof MenuInstance) {
                ((MenuInstance) holder).onTick();
            }
        }
    }

    @Override
    public void reloadConfig(MemoryConfiguration cfg) {
        if (!menusFolder.exists()) {
            Util.mkdirs(menusFolder);
            plugin.saveResource("menus/example.yml", new File(menusFolder, "example.yml"));
        }
        menus.clear();
        menusById.clear();
        menuFolders.clear();
        List<String> pathList = cfg.getStringList("extra-menus-folders");
        for (String path : pathList) {
            File folder = new File(path);
            if (!folder.exists()) {
                warn("目录 " + path + " 不存在");
                continue;
            }
            if (!folder.isDirectory()) {
                warn("路径 " + path + " 指向的不是一个目录");
                continue;
            }
            menuFolders.add(folder);
            Util.reloadFolder(folder, false, (id, file) -> {
                try {
                    loadConfig(id, file);
                } catch (Exception e) {
                    warn("加载菜单 " + id.replace("\\", "/") + " 时出现异常:" + e.getMessage());
                }
            });
        }
        menuFolders.add(menusFolder);
        Util.reloadFolder(menusFolder, false, (id, file) -> {
            try {
                loadConfig(id, file);
            } catch (Exception e) {
                warn("加载菜单 " + id.replace("\\", "/") + " 时出现异常: " + e.getMessage());
            }
        });
        menus.putAll(menusById);
        for (MenuConfig menu : menusById.values()) {
            updateAlias(menu);
        }
        refreshCommands();
        info("加载了 " + menusById.size() + " 个菜单");
    }

    public void refreshCommands() {
        commandManager.refreshCommands(menusById.values());
    }

    private void updateAlias(MenuConfig menu) {
        for (String aliasId : menu.aliasIds()) {
            MenuConfig exists = menus.get(aliasId);
            if (exists != null) {
                warn("菜单 " + menu.id() + " 的别名 " + aliasId + " 已被其它菜单占用 (" + exists.id() + ")");
            } else {
                menus.put(aliasId, menu);
            }
        }
    }

    private MenuConfig loadConfig(String id, File file) {
        FileConfiguration config = plugin.resolveGotoFlag(ConfigUtils.load(file));
        boolean alt = getBoolean(true, config, "中文配置", false);
        MenuConfig loaded = MenuConfig.load(alt, id.replace("\\", "/"), config);
        menusById.put(loaded.id(), loaded);
        return loaded;
    }

    protected void updateConfig(String id, File file) {
        // 重载单个菜单配置，先卸载菜单，然后再加载
        removeConfig(id, false);
        MenuConfig menu;
        try {
            menu = loadConfig(id, file);
            menus.put(menu.id(), menu);
        } catch (Exception e) {
            warn("单独重载菜单 " + id.replace("\\", "/") + " 时出现异常: " + e.getMessage());
            return;
        }
        // 加载完成后更新别名和命令列表
        updateAlias(menu);
        refreshCommands();
    }

    protected void removeConfig(String id, boolean refreshCommands) {
        MenuConfig exists = menusById.get(id);
        if (exists != null) {
            // 卸载所有菜单别名
            for (String aliasId : exists.aliasIds()) {
                if (menus.containsKey(aliasId)) continue;
                menus.remove(aliasId);
            }
            // 正式卸载菜单
            menus.remove(id);
            menusById.remove(id);
            // 如果需要，则刷新命令列表
            if (refreshCommands) {
                refreshCommands();
            }
            // 关闭所有打开了菜单的玩家的界面
            List<Player> players = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                MenuInstance gui = MenuInstance.get(p);
                if (gui != null && gui.config().id().equals(id)) {
                    players.add(p);
                }
            }
            if (!players.isEmpty()) {
                plugin.getScheduler().runTask(() -> {
                    for (Player p : players) {
                        plugin.getScheduler().closeInventory(p);
                    }
                });
            }
        }
    }

    /**
     * 获取所有 菜单ID
     */
    public Set<String> getMenuIds() {
        return Collections.unmodifiableSet(menusById.keySet());
    }

    /**
     * 获取所有 菜单ID 和 菜单别名
     */
    public Set<String> getMenuKeys() {
        return Collections.unmodifiableSet(menus.keySet());
    }

    /**
     * 获取目标拥有权限的所有 菜单ID 和 菜单别名
     * @param p 目标
     */
    public Set<String> getMenuKeys(Permissible p) {
        Set<String> sets = new HashSet<>();
        for (MenuConfig config : menusById.values()) {
            if (config.hasPermission(p)) {
                sets.add(config.id());
                sets.addAll(config.aliasIds());
            }
        }
        return Collections.unmodifiableSet(sets);
    }

    /**
     * 根据 菜单ID 获取菜单配置
     * @param id 菜单 ID
     */
    @Nullable
    public MenuConfig getMenuById(String id) {
        return menusById.get(id);
    }

    /**
     * 根据 菜单ID 或 菜单别名 获取菜单配置
     * @param key 输入键
     */
    @Nullable
    public MenuConfig getMenu(String key) {
        return menus.get(key);
    }

    /**
     * 获取所有可用的菜单目录列表
     */
    @NotNull
    public List<File> getMenuFolders() {
        return Collections.unmodifiableList(menuFolders);
    }

    @Override
    public void onDisable() {
        menus.clear();
        menusById.clear();
    }

    public static MenuManager inst() {
        return instanceOf(MenuManager.class);
    }
}
