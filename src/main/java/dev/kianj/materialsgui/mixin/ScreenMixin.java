package dev.kianj.materialsgui.mixin;

import dev.kianj.materialsgui.box.SlotTooltip;
import dev.kianj.materialsgui.preview.ShulkerPreview;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
	// Tooltips must be set before the screen's deferred tooltip pass; Fabric's afterExtract is too late for the frame.
	// Hooked here rather than in AbstractContainerScreen.extractRenderState because recipe-book screens (the inventory,
	// crafting table, furnaces) override that without calling it.
	// Slot widgets set their own tooltips while they're extracted, before this, and the first tooltip set in a frame
	// wins. An empty slot sets none, so the ghost tooltip still shows; SlotWidgetMixin suppresses the slot tooltips
	// while the shulker preview is open.
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements()V"))
	private void materialsgui$beforeDeferred(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (!((Object) this instanceof AbstractContainerScreen<?> screen)) {
			return;
		}
		// While a shulker preview is open it draws on top and replaces the tooltip of whatever slot is underneath.
		if (ShulkerPreview.extract(screen, graphics, graphics.mouseX(), graphics.mouseY())) {
			SlotTooltip.lastGhostTooltip = null;
			return;
		}
		SlotTooltip.extractGhostTooltip(screen, graphics, graphics.mouseX(), graphics.mouseY());
	}
}
