package dev.saku.serverperformancehud;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.saku.serverperformancehud.config.HudConfigScreen;
import dev.saku.serverperformancehud.config.HudConfigStore;

public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new HudConfigScreen(parent, HudConfigStore.load());
    }
}
