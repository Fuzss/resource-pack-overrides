package fuzs.resourcepackoverrides.common.client.handler;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.client.ResourcePackOverridesClient;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.function.Predicate;

public final class PackSelectionScreenHandler {
    public static final String RELOAD_TOOLTIP_TRANSLATION_KEY = ResourcePackOverrides.id("pack_selection")
            .toLanguageKey("screen", "reload.tooltip");
    public static final String RELOAD_TOAST_TITLE_TRANSLATION_KEY = ResourcePackOverrides.id("reload")
            .toLanguageKey("toast");
    public static final String RELOAD_TOAST_SUCCESS_TRANSLATION_KEY = ResourcePackOverrides.id("reload")
            .toLanguageKey("toast", "success");
    public static final String RELOAD_TOAST_WARNINGS_TRANSLATION_KEY = ResourcePackOverrides.id("reload")
            .toLanguageKey("toast", "warnings");
    public static final String RESTORE_TOOLTIP_TRANSLATION_KEY = ResourcePackOverrides.id("pack_selection")
            .toLanguageKey("screen", "restore.tooltip");
    public static final String RESTORE_TOAST_TITLE_TRANSLATION_KEY = ResourcePackOverrides.id("restore")
            .toLanguageKey("toast");
    public static final String RESTORE_TOAST_MESSAGE_TRANSLATION_KEY = ResourcePackOverrides.id("restore")
            .toLanguageKey("toast", "message");
    private static final Identifier RELOAD_SPRITE = ResourcePackOverrides.id("pack_selection/reload");
    private static final Identifier EXPORT_SPRITE = ResourcePackOverrides.id("pack_selection/export");
    private static final Identifier RESTORE_SPRITE = ResourcePackOverrides.id("pack_selection/restore");
    private static final SystemToast.SystemToastId RELOAD_TOAST_ID = new SystemToast.SystemToastId();
    private static final SystemToast.SystemToastId RESTORE_TOAST_ID = new SystemToast.SystemToastId();
    private static final int ICON_BUTTON_SIZE = 20;
    private static final int ICON_SPRITE_SIZE = 16;
    private static final int BUTTON_SPACING = 4;

    @Nullable
    private static PackSelectionScreen activeScreen;
    @Nullable
    private static SpriteIconButton reloadButton;
    @Nullable
    private static SpriteIconButton restoreButton;
    @Nullable
    private static SpriteIconButton exportButton;
    private static ConfigExportMode exportMode = ConfigExportMode.Active.INSTANCE;

    private PackSelectionScreenHandler() {
        // NO-OP
    }

    public static void onScreenInit(Screen screen) {
        if (!(screen instanceof PackSelectionScreen packSelectionScreen)) {
            return;
        }

        if (!ResourcePackOverridesClient.isResourcePackSelectionScreen(packSelectionScreen)) {
            return;
        }

        if (activeScreen != null && activeScreen != packSelectionScreen) {
            removeButtons(activeScreen);
        }

        activeScreen = packSelectionScreen;
        syncButtons(packSelectionScreen);
    }

    public static void onScreenExtract(Screen screen) {
        if (!(screen instanceof PackSelectionScreen packSelectionScreen)) {
            return;
        }

        if (!ResourcePackOverridesClient.isResourcePackSelectionScreen(packSelectionScreen)
                || activeScreen != packSelectionScreen) {
            return;
        }

        positionButtons(packSelectionScreen);
        updateExportTooltip(packSelectionScreen);
    }

    public static void onScreenRemoved(Screen screen) {
        if (activeScreen != screen) {
            return;
        }

        activeScreen = null;
        reloadButton = null;
        restoreButton = null;
        exportButton = null;
        exportMode = ConfigExportMode.Active.INSTANCE;
    }

    private static void syncButtons(PackSelectionScreen screen) {
        if (!PackConfigLoader.get().debug()) {
            removeButtons(screen);
            return;
        }

        if (reloadButton == null || !screen.children().contains(reloadButton)) {
            reloadButton = screen.addRenderableWidget(createIconButton(Component.translatable(
                    RELOAD_TOOLTIP_TRANSLATION_KEY), (Button button) -> {
                reloadScreen(screen.minecraft, screen);
            }, RELOAD_SPRITE));
        }

        if (restoreButton == null || !screen.children().contains(restoreButton)) {
            restoreButton = screen.addRenderableWidget(createIconButton(Component.translatable(
                    RESTORE_TOOLTIP_TRANSLATION_KEY), (Button button) -> {
                restoreDefaultPacks(screen);
                showRestoreToast(screen.minecraft.gui);
            }, RESTORE_SPRITE));
        }

        if (exportButton == null || !screen.children().contains(exportButton)) {
            exportMode = ConfigExportMode.get(screen.minecraft.hasAltDown());
            exportButton = screen.addRenderableWidget(createIconButton(Component.translatable(exportMode.getTooltipTranslationKey()),
                    (Button button) -> {
                        ConfigExportHandler.export(screen.minecraft,
                                ConfigExportMode.get(screen.minecraft.hasAltDown()));
                    },
                    EXPORT_SPRITE));
        }

        positionButtons(screen);
    }

    private static void removeButtons(Screen screen) {
        if (reloadButton != null) {
            screen.removeWidget(reloadButton);
            reloadButton = null;
        }

        if (restoreButton != null) {
            screen.removeWidget(restoreButton);
            restoreButton = null;
        }

        if (exportButton != null) {
            screen.removeWidget(exportButton);
            exportButton = null;
        }
    }

    private static SpriteIconButton createIconButton(Component message, Button.OnPress onPress, Identifier sprite) {
        return SpriteIconButton.builder(message, onPress, true)
                .width(ICON_BUTTON_SIZE)
                .sprite(sprite, ICON_SPRITE_SIZE, ICON_SPRITE_SIZE)
                .tooltip(message)
                .build();
    }

    private static void positionButtons(Screen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox searchBox && searchBox.getMessage() == PackSelectionScreen.SEARCH) {
                positionButtons(searchBox);
                return;
            }
        }
    }

    private static void positionButtons(EditBox searchBox) {
        int buttonY = Mth.floor(searchBox.getY() + (searchBox.getHeight() - ICON_BUTTON_SIZE) / 2.0F);
        int leftX = searchBox.getX() - BUTTON_SPACING;
        if (restoreButton != null) {
            leftX -= ICON_BUTTON_SIZE;
            restoreButton.setX(leftX);
            restoreButton.setY(buttonY);
            leftX -= BUTTON_SPACING;
        }

        if (reloadButton != null) {
            leftX -= ICON_BUTTON_SIZE;
            reloadButton.setX(leftX);
            reloadButton.setY(buttonY);
        }

        if (exportButton != null) {
            exportButton.setX(searchBox.getX() + searchBox.getWidth() + BUTTON_SPACING);
            exportButton.setY(buttonY);
        }
    }

    private static void reloadScreen(Minecraft minecraft, PackSelectionScreen screen) {
        boolean debug = PackConfigLoader.get().debug();
        int warnings = ResourcePackOverridesClient.reloadConfig(minecraft);
        if (debug != PackConfigLoader.get().debug()) {
            syncButtons(screen);
        }

        screen.reload();
        showReloadToast(minecraft.gui, warnings);
    }

    private static void updateExportTooltip(Screen screen) {
        SpriteIconButton exportButton = PackSelectionScreenHandler.exportButton;
        if (exportButton == null) {
            return;
        }

        ConfigExportMode exportMode = ConfigExportMode.get(screen.minecraft.hasAltDown());
        if (exportMode != PackSelectionScreenHandler.exportMode) {
            PackSelectionScreenHandler.exportMode = exportMode;
            Component message = Component.translatable(exportMode.getTooltipTranslationKey());
            exportButton.setMessage(message);
            exportButton.setTooltip(Tooltip.create(message));
            screen.scheduleNarration();
        }
    }

    private static void restoreDefaultPacks(PackSelectionScreen screen) {
        PackRepository repository = screen.minecraft.getResourcePackRepository();
        repository.setSelected(PackOverrideManager.getDefaultSelection(repository));
        screen.model.selected.clear();
        screen.model.selected.addAll(repository.getSelectedPacks()
                .stream()
                .filter(Predicate.not(ClientAbstractions.INSTANCE::isHidden))
                .toList());
        Collections.reverse(screen.model.selected);
        screen.reload();
    }

    private static void showReloadToast(Gui gui, int warnings) {
        Component message = warnings > 0 ? Component.translatable(RELOAD_TOAST_WARNINGS_TRANSLATION_KEY, warnings) :
                Component.translatable(RELOAD_TOAST_SUCCESS_TRANSLATION_KEY);
        SystemToast.addOrUpdate(gui.toastManager(),
                RELOAD_TOAST_ID,
                Component.translatable(RELOAD_TOAST_TITLE_TRANSLATION_KEY),
                message);
    }

    private static void showRestoreToast(Gui gui) {
        SystemToast.addOrUpdate(gui.toastManager(),
                RESTORE_TOAST_ID,
                Component.translatable(RESTORE_TOAST_TITLE_TRANSLATION_KEY),
                Component.translatable(RESTORE_TOAST_MESSAGE_TRANSLATION_KEY));
    }
}
