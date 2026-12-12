package dev.kikugie.techutils.mixin.containerscan;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.kikugie.techutils.config.LitematicConfigs;
import dev.kikugie.techutils.feature.containerscan.verifier.InventoryOverlay;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin extends AbstractWidget {

	public SlotWidgetMixin(int x, int y, int width, int height, Component message) {
		super(x, y, width, height, message);
	}

	@Shadow @Final private Slot slot;

	@ModifyExpressionValue(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;getItem()Lnet/minecraft/world/item/ItemStack;", ordinal = 0))
	private ItemStack injectTransparency(ItemStack stack, @Local(argsOnly = true) GuiGraphicsExtractor graphics) {
		return InventoryOverlay.drawStack(graphics, new Slot(slot.container, slot.getContainerSlot(), this.getX() + 1, this.getY() + 1, slot.getSection()), stack);
	}

	@Inject(method = "extractWidgetRenderState", at = @At("RETURN"))
	private void finalizeDraw(CallbackInfo ci) {
		InventoryOverlay.finalizeDrawStack();
	}

	@ModifyExpressionValue(method = "extractTooltipForNextRenderPass", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;hasItem()Z"))
	private boolean tryDrawTooltipOfSchematicItem(boolean hasStack, @Share("prevItem") LocalRef<ItemStack> prevItemRef) {
		var prevItem = slot.getItem();
		if ((!hasStack || LitematicConfigs.FORCE_SCHEMATIC_ITEM_OVERLAY.getBooleanValue())
			&& InventoryOverlay.setSlotToSchematicItem(slot)
		) {
			hasStack = slot.hasItem();
			prevItemRef.set(prevItem);
		}
		return hasStack;
	}

	@Inject(method = "extractTooltipForNextRenderPass", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/AbstractWidget;extractTooltipForNextRenderPass(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
	private void trySetFocusedSlotBackToPrev(CallbackInfo ci, @Share("prevItem") LocalRef<ItemStack> prevItemRef) {
		var prevItem = prevItemRef.get();
		if (prevItem != null) {
			slot.setByPlayer(prevItem);
		}
	}
}
