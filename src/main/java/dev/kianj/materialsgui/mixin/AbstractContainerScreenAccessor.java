package dev.kianj.materialsgui.mixin;

import java.util.Set;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int materialsgui$getLeftPos();

	@Accessor("topPos")
	int materialsgui$getTopPos();

	@Accessor("imageWidth")
	int materialsgui$getImageWidth();

	@Accessor("imageHeight")
	int materialsgui$getImageHeight();

	@Invoker("getHoveredSlot")
	@Nullable SlotWidget materialsgui$getHoveredSlotWidget();

	@Accessor("isQuickCrafting")
	boolean materialsgui$isQuickCrafting();

	@Accessor("quickCraftSlots")
	Set<SlotWidget> materialsgui$getQuickCraftSlots();
}
