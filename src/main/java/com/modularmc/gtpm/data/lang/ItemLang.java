package com.modularmc.gtpm.data.lang;

import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.TransPrefix;
import com.modularmc.registrate.localization.annotation.VariantEnUS;
import com.modularmc.registrate.localization.annotation.VariantZhCN;
import com.modularmc.registrate.localization.annotation.ZhCN;

@TransKey("item.invalid.name")
@EnUS("Invalid item")
@ZhCN("无效物品")
@TransPrefix(valuePrefix = "metaitem")
@VariantEnUS(id = "tricorder_scanner.tooltip", value = "Tricorder")
@VariantZhCN(id = "tricorder_scanner.tooltip", value = "三录仪")
@VariantEnUS(id = "debug_scanner.tooltip", value = "Tricorder")
@VariantZhCN(id = "debug_scanner.tooltip", value = "三录仪")
@VariantEnUS(id = "terminal.tooltip", value = "Sharp tools make good work")
@VariantZhCN(id = "terminal.tooltip", value = "工欲善其事，必先利其器。")
@VariantEnUS(id = "terminal.tooltip.creative", value = "§bCreative Mode")
@VariantZhCN(id = "terminal.tooltip.creative", value = "§b创造模式")
@VariantEnUS(id = "terminal.tooltip.hardware", value = "§aHardware: %d")
@VariantZhCN(id = "terminal.tooltip.hardware", value = "§a硬件：%d")
@VariantEnUS(id = "plugin.tooltips.1", value = "Plugins can be added to the screen for more functionality.")
@VariantZhCN(id = "plugin.tooltips.1", value = "可为屏幕安装插件以实现更多功能。")
@VariantEnUS(id = "plugin.proxy.tooltips.1", value = "(Please adjust to proxy mode in the screen)")
@VariantZhCN(id = "plugin.proxy.tooltips.1", value = "（请将屏幕调整为代理模式）")
public class ItemLang {}
