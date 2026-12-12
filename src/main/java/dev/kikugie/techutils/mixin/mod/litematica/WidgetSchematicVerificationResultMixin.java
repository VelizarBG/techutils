package dev.kikugie.techutils.mixin.mod.litematica;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.kikugie.techutils.feature.containerscan.LinkedStorageEntry;
import dev.kikugie.techutils.feature.containerscan.verifier.BlockMismatchExtension;
import fi.dy.masa.litematica.gui.GuiSchematicVerifier;
import fi.dy.masa.litematica.gui.widgets.WidgetSchematicVerificationResult;
import fi.dy.masa.litematica.render.RenderUtils;
import fi.dy.masa.litematica.util.BlockInfoAlignment;
import fi.dy.masa.malilib.gui.LeftRight;
import fi.dy.masa.malilib.gui.widgets.WidgetListEntrySortable;
import fi.dy.masa.malilib.render.GuiContext;
import fi.dy.masa.malilib.render.InventoryOverlay;
import fi.dy.masa.malilib.render.InventoryOverlay.InventoryProperties;
import fi.dy.masa.malilib.render.InventoryOverlayContext;
import fi.dy.masa.malilib.render.InventoryOverlayType;
import fi.dy.masa.malilib.util.data.DataBlockUtils;
import fi.dy.masa.malilib.util.data.tag.converter.DataConverterNbt;
import fi.dy.masa.malilib.util.game.BlockUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.HashSet;
import java.util.Set;

import static dev.kikugie.techutils.feature.containerscan.verifier.InventoryOverlay.delayRenderingHoveredStack;
import static dev.kikugie.techutils.feature.containerscan.verifier.InventoryOverlay.hoveredStackToRender;
import static dev.kikugie.techutils.feature.containerscan.verifier.InventoryOverlay.infoOverlayInstance;

@Mixin(value = WidgetSchematicVerificationResult.class, remap = false)
public abstract class WidgetSchematicVerificationResultMixin<InventoryBE extends BlockEntity & Container> extends WidgetListEntrySortable<GuiSchematicVerifier.BlockMismatchEntry> {
	public WidgetSchematicVerificationResultMixin(int x, int y, int width, int height, @Nullable GuiSchematicVerifier.BlockMismatchEntry entry, int listIndex) {
		super(x, y, width, height, entry, listIndex);
	}

	@Shadow @Final private GuiSchematicVerifier.BlockMismatchEntry mismatchEntry;

	@Shadow protected abstract boolean shouldRenderAsSelected();

	@Unique
	private dev.kikugie.techutils.feature.containerscan.verifier.InventoryOverlay infoOverlay;

	@WrapWithCondition(method = "postRenderHovered", at = @At(value = "INVOKE", target = "Lfi/dy/masa/litematica/gui/widgets/WidgetSchematicVerificationResult$BlockMismatchInfo;render(Lfi/dy/masa/malilib/render/GuiContext;II)V", remap = true))
	private boolean renderInventoryOverlayIfNecessary(WidgetSchematicVerificationResult.BlockMismatchInfo instance, GuiContext ctx, int x, int y, GuiContext unused, boolean selected) {
		//noinspection unchecked
		var inventories = mismatchEntry.blockMismatch() == null ? null : ((BlockMismatchExtension<InventoryBE>) (Object) mismatchEntry.blockMismatch()).getInventories$techutils();
		if (inventories == null) {
			return true;
		}

		boolean skipTooltip = false;
		if (shouldRenderAsSelected()) {
			if (!selected) {
				return false;
			}
		} else {
			skipTooltip = true;
		}

		InventoryBE left = inventories.getLeft();
		InventoryBE right = inventories.getRight();
		if (infoOverlay == null) {
			infoOverlay = new dev.kikugie.techutils.feature.containerscan.verifier.InventoryOverlay(new LinkedStorageEntry(BlockPos.ZERO, right, left));
		}

		delayRenderingHoveredStack = true;

		renderInventoryOverlay(ctx, BlockInfoAlignment.CENTER, LeftRight.LEFT, 0, left);

		infoOverlayInstance = infoOverlay;
		renderInventoryOverlay(ctx, BlockInfoAlignment.CENTER, LeftRight.RIGHT, 0, right);
		infoOverlayInstance = null;

		delayRenderingHoveredStack = false;

		if (!skipTooltip && hoveredStackToRender != null) {
			InventoryOverlay.renderStackToolTipStyled(ctx, ctx.mouseX(), ctx.mouseY(), hoveredStackToRender);
			hoveredStackToRender = null;
		}

		return false;
	}

	/**
	 * Basically a clone of {@link RenderUtils#renderInventoryOverlay(GuiContext, BlockInfoAlignment, LeftRight, int, Level, BlockPos)}
	 */
	@Unique
	private int renderInventoryOverlay(GuiContext guiCtx, BlockInfoAlignment align, LeftRight side,
									   int offY, InventoryBE inventoryBE)
	{
		var nbt = DataConverterNbt.fromVanillaCompound(inventoryBE.saveWithFullMetadata(mc.level.registryAccess()));
		InventoryOverlayContext ctx = new InventoryOverlayContext(InventoryOverlay.getBestInventoryType(inventoryBE, nbt), inventoryBE, inventoryBE, null, nbt, null);

		if (ctx.inv() != null)
		{
			final InventoryProperties props = InventoryOverlay.getInventoryPropsTemp(ctx.type(), ctx.inv().getContainerSize());

//            Litematica.LOGGER.error("render(): type [{}], inv [{}], be [{}], nbt [{}]", ctx.type().name(), ctx.inv().size(), ctx.be() != null, ctx.nbt() != null ? ctx.nbt().getString("id") : new NbtCompound());

			// Try to draw Locked Slots on Crafter Grid
			if (ctx.type() == InventoryOverlayType.CRAFTER)
			{
				Set<Integer> disabledSlots = new HashSet<>();

				if (ctx.data() != null && !ctx.data().isEmpty())
				{
					disabledSlots = DataBlockUtils.getDisabledSlots(ctx.data());
				}
				else if (ctx.be() instanceof CrafterBlockEntity cbe)
				{
					disabledSlots = BlockUtils.getDisabledSlots(cbe);
				}

				return RenderUtils.renderInventoryOverlay(guiCtx, align, side, offY, ctx.inv(), ctx.type(), props, disabledSlots);
			}
			else
			{
				return RenderUtils.renderInventoryOverlay(guiCtx, align, side, offY, ctx.inv(), ctx.type(), props, Set.of());
			}
		}

		return 0;
	}
}
