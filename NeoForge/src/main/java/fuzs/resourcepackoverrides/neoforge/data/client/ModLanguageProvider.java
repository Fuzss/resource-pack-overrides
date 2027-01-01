package fuzs.resourcepackoverrides.neoforge.data.client;

import fuzs.resourcepackoverrides.common.client.handler.ConfigExportMode;
import fuzs.resourcepackoverrides.common.client.handler.PackSelectionScreenHandler;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class ModLanguageProvider extends LanguageProvider {

    public ModLanguageProvider(PackOutput packOutput) {
        super(packOutput, "en_us");
    }

    @Override
    protected void addTranslations() {
        this.add(PackSelectionScreenHandler.RELOAD_TOOLTIP_TRANSLATION_KEY, "Reload Config");
        this.add(ConfigExportMode.Active.TOOLTIP_TRANSLATION_KEY, "Export Active Config");
        this.add(ConfigExportMode.Default.TOOLTIP_TRANSLATION_KEY, "Export Default Config");
        this.add(PackSelectionScreenHandler.RESTORE_TOOLTIP_TRANSLATION_KEY, "Restore Default Packs");
        this.add(PackSelectionScreenHandler.RELOAD_TOAST_TITLE_TRANSLATION_KEY, "Reload Config");
        this.add(PackSelectionScreenHandler.RELOAD_TOAST_SUCCESS_TRANSLATION_KEY, "Resource pack overrides reloaded.");
        this.add(PackSelectionScreenHandler.RELOAD_TOAST_WARNINGS_TRANSLATION_KEY,
                "Reloaded with %s warnings. Check the log for details.");
        this.add(ConfigExportMode.Active.TOAST_TITLE_TRANSLATION_KEY, "Export Active Config");
        this.add(ConfigExportMode.Default.TOAST_TITLE_TRANSLATION_KEY, "Export Default Config");
        this.add(ConfigExportMode.EXPORT_SUCCESS_MESSAGE_TRANSLATION_KEY, "Exported to %s");
        this.add(ConfigExportMode.EXPORT_FAILURE_TITLE_TRANSLATION_KEY, "Export Failed");
        this.add(ConfigExportMode.EXPORT_FAILURE_MESSAGE_TRANSLATION_KEY, "Unable to write %s");
        this.add(PackSelectionScreenHandler.RESTORE_TOAST_TITLE_TRANSLATION_KEY, "Restore Default Packs");
        this.add(PackSelectionScreenHandler.RESTORE_TOAST_MESSAGE_TRANSLATION_KEY, "Default resource packs restored.");
    }
}
