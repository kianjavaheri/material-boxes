package dev.kianj.materialsgui.mixin;

import dev.kianj.materialsgui.box.SlotOverlay;
import dev.kianj.materialsgui.preview.ShulkerPreview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Since 26.4 each container slot is a {@link SlotWidget} that draws itself, in screen coordinates. */
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin {
	// TAIL only hooks the last return; vanilla returns early for an empty slot with a background icon, which no
	// Material Box slot has, so the count is still drawn wherever a plan is.
	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"))
	private void materialsgui$beforeSlot(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		SlotWidget self = (SlotWidget) (Object) this;
		if (Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen && self.slot().isActive()) {
			SlotOverlay.before(screen, graphics, self.slot(), self.getX() + 1, self.getY() + 1);
		}
	}

	@Inject(method = "extractWidgetRenderState", at = @At("RETURN"))
	private void materialsgui$afterSlot(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		SlotWidget self = (SlotWidget) (Object) this;
		if (Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen && self.slot().isActive()) {
			SlotOverlay.after(screen, graphics, self.slot(), self.getX() + 1, self.getY() + 1);
		}
	}

	// The shulker preview covers the slots, so the slot underneath mustn't show its tooltip.
	@Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
	private void materialsgui$hideUnderPreview(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (ShulkerPreview.isOpen(Minecraft.getInstance().gui.screen())) {
			ci.cancel();
		}
	}
}
