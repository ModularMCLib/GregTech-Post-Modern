package com.modularmc.gtpm.common.data;

import com.modularmc.registrate.localization.MinecraftLocale;
import com.modularmc.registrate.localization.annotation.EnUS;
import com.modularmc.registrate.localization.annotation.TransKey;
import com.modularmc.registrate.localization.annotation.ZhCN;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.JukeboxSong;

import static com.modularmc.gtpm.common.registry.GTRegistration.REGISTRATE;

public class GTJukeboxSongs {

    @TransKey("metaitem.record.sus.tooltip")
    @EnUS("§7Leonz - Among Us Drip")
    @ZhCN("§7Leonz - Among Us Drip")
    public static final ResourceKey<JukeboxSong> SUS = REGISTRATE.jukeboxSong("sus")
            .recordItem("sus_record")
            .localization(text -> text.source("§7sussy!").translation(MinecraftLocale.ZH_CN, "§7可疑！"))
            .register();

    public static void init() {}

    public static void bootstrap(BootstrapContext<JukeboxSong> ctx) {
        ctx.register(SUS, new JukeboxSong(
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(GTSoundEntries.SUS_RECORD.getMainEvent()),
                Component.translatable("item.gtpm.sus_record.desc"),
                820, 1));
    }
}
