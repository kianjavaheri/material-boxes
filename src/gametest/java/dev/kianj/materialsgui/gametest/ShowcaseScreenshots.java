package dev.kianj.materialsgui.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import dev.kianj.materialsgui.box.BoxTracker;
import dev.kianj.materialsgui.data.BoxKey;
import dev.kianj.materialsgui.data.Layout;
import dev.kianj.materialsgui.data.ModConfig;
import dev.kianj.materialsgui.data.Project;
import dev.kianj.materialsgui.data.ProjectStore;
import dev.kianj.materialsgui.data.SavedLists;
import dev.kianj.materialsgui.mixin.AbstractContainerScreenAccessor;
import dev.kianj.materialsgui.preview.ShulkerPreview;
import dev.kianj.materialsgui.screen.MaterialsScreen;
import dev.kianj.materialsgui.screen.ShareScreen;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Not a test: builds a small storage room and takes 1920x1080 screenshots of the mod for the portfolio. Runs only with
 * {@code ./gradlew runClientGameTest -Pshowcase}, which also skips {@link MaterialBoxGameTest}, and writes the
 * images to {@code portfolio/}.
 */
public class ShowcaseScreenshots implements FabricClientGameTest {
	static final boolean ENABLED = Boolean.getBoolean("materialsgui.showcase");
	private static final int WIDTH = 1920;
	private static final int HEIGHT = 1080;
	private static final int GUI_SCALE = 3;
	private static final String LIST_NAME = "Castle Keep";

	private Path dir;
	private BlockPos base;
	private Direction forward;
	private Direction right;

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!ENABLED) {
			return;
		}
		dir = Path.of(System.getProperty("materialsgui.showcaseDir", "portfolio"));
		ctx.getInput().resizeWindow(WIDTH, HEIGHT);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(GUI_SCALE);
			mc.resizeGui();
			ModConfig.get().importPanelOpen = false;
			ModConfig.get().hudEnabled = true;
			ModConfig.get().hudCompact = false;
			ModConfig.get().hudOnRight = false;
			ModConfig.get().highlightSlots = true;
			// Background checks open the lids, which would show up in the room shot.
			ModConfig.get().refreshBoxes = false;
			// No advancement messages in chat, and no "Saving world" in the corner.
			mc.options.chatVisibility().set(ChatVisiblity.HIDDEN);
			mc.options.showAutosaveIndicator().set(false);
		});

		try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
			sp.getConnection().waitForChunksRender();
			sp.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
				base = player.blockPosition();
				forward = player.getDirection();
				right = forward.getClockWise();
			});
			buildRoom(sp);
			fillBoxes(sp);
			giveInventory(sp);
			sp.getConnection().waitForChunksRender();

			ctx.runOnClient(mc -> {
				Project project = ProjectStore.project();
				project.listName = null;
				project.replacements.clear();
				project.boxes.clear();
				project.materials.clear();
				material(project, "stone_bricks", 640);
				material(project, "spruce_planks", 384);
				material(project, "stone_brick_stairs", 128);
				material(project, "spruce_log", 128);
				material(project, "glass_pane", 96);
				material(project, "stone_brick_wall", 64);
				material(project, "spruce_stairs", 64);
				material(project, "torch", 32);
				material(project, "lantern", 24);
				material(project, "spruce_trapdoor", 16);
				material(project, "spruce_door", 4);
				ProjectStore.changed();
			});

			// Mark the boxes, standing close enough to reach them.
			teleport(sp, 3, 0);
			markBox(ctx, at(5, -2, 0), ContainerScreen.class);
			markBox(ctx, at(5, 0, 0), ContainerScreen.class);
			markBox(ctx, at(5, 1, 0), ShulkerBoxScreen.class);

			// The double chest, hovering a missing slot.
			openContainer(ctx, at(5, -2, 0), ContainerScreen.class);
			hoverSlot(ctx, (slot, plan) -> slot.getItem().isEmpty() && plan != null && plan.item() == Items.STONE_BRICKS);
			shot(ctx, "02-material-box-missing-slot");
			// A partly filled stack: its progress, and the total across every box.
			hoverSlot(ctx, (slot, plan) -> plan != null && slot.getItem().is(Items.STONE_BRICKS) && slot.getItem().getCount() < plan.target());
			shot(ctx, "03-material-box-progress");
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(2);

			// Previewing a shulker box from the inventory.
			ctx.getInput().pressKey(options -> options.keyInventory);
			ctx.waitForScreen(InventoryScreen.class);
			ctx.waitTicks(2);
			hoverSlot(ctx, (slot, plan) -> slot.getItem().is(Items.DYED_SHULKER_BOX.pick(DyeColor.LIME)));
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			ctx.waitTicks(3);
			ctx.runOnClient(mc -> {
				if (!ShulkerPreview.isOpen(mc.gui.screen())) {
					throw new AssertionError("The shulker preview didn't open");
				}
			});
			moveToPreviewSlot(ctx, 1);
			shot(ctx, "06-shulker-preview");
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(2);
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);

			// The room, with the missing-materials HUD, holding stone bricks. Wait for the lids to close.
			teleport(sp, 0, 0);
			sp.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory().setSelectedSlot(2));
			ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(2));
			sp.getServer().runCommand("time set 1000");
			sp.getServer().runCommand("weather clear");
			ctx.getInput().lookAt(at(7, 0, 1));
			ctx.waitTicks(60);
			shot(ctx, "01-storage-room-hud");

			// The Materials List, sorted by what's missing, with one material crossed off.
			// Saved, so the title doesn't say "unsaved changes".
			ctx.runOnClient(mc -> {
				ProjectStore.project().materials.get(7).crossedOff = true;
				SavedLists.save(LIST_NAME, ProjectStore.project(), ProjectStore.worldKey());
				ProjectStore.changed();
			});
			ctx.setScreen(MaterialsScreen::new);
			ctx.waitTicks(2);
			ctx.clickScreenButton("Sort: List");
			ctx.waitTicks(2);
			ctx.getInput().setCursorPos(0, 0);
			shot(ctx, "04-materials-list");

			// The import panel, with a list pasted in from chat.
			ctx.clickScreenButton("Show Import");
			ctx.waitTicks(2);
			ctx.runOnClient(mc -> {
				for (var child : mc.gui.screen().children()) {
					if (child instanceof MultiLineEditBox box) {
						box.setValue("""
							Castle gatehouse:
							10 stacks of stone bricks
							2 sb spruce planks
							64 stone brick slabs
							48 iron bars
							2 oak doors
							12 lanterns""", true);
					}
				}
			});
			ctx.waitTicks(2);
			shot(ctx, "05-import-panel");
			ctx.clickScreenButton("Hide Import");
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);

			ctx.setScreen(() -> ShareScreen.of(new MaterialsScreen(), ProjectStore.project()));
			ctx.waitTicks(2);
			shot(ctx, "07-share-list");
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);

			// Leave nothing behind for the real test, whose config folder this shares.
			ctx.runOnClient(mc -> {
				Project project = ProjectStore.project();
				project.listName = null;
				project.boxes.clear();
				project.materials.clear();
				ProjectStore.changed();
				SavedLists.SavedList saved = SavedLists.find(LIST_NAME);
				if (saved != null) {
					SavedLists.delete(saved);
				}
				ModConfig.get().refreshBoxes = true;
				mc.options.chatVisibility().set(ChatVisiblity.FULL);
				mc.options.showAutosaveIndicator().set(true);
			});
		}
		ctx.getInput().resizeWindow(854, 480);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(0);
			mc.resizeGui();
		});
	}

	/** A position {@code f} blocks forward, {@code x} to the right and {@code y} up from where the player spawned. */
	private BlockPos at(int f, int x, int y) {
		return base.relative(forward, f).relative(right, x).above(y);
	}

	private static String pos(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}

	private void fill(TestSingleplayerContext sp, BlockPos a, BlockPos b, String block) {
		sp.getServer().runCommand("fill " + pos(a) + " " + pos(b) + " " + block);
	}

	private void set(TestSingleplayerContext sp, BlockPos p, String block) {
		sp.getServer().runCommand("setblock " + pos(p) + " " + block);
	}

	private void buildRoom(TestSingleplayerContext sp) {
		String facing = forward.getOpposite().getSerializedName();
		String along = right.getSerializedName();
		fill(sp, at(-3, -7, 0), at(8, 7, 6), "minecraft:air");
		fill(sp, at(-3, -7, -1), at(8, 7, -1), "minecraft:grass_block");
		fill(sp, at(-2, -5, -1), at(6, 5, -1), "minecraft:spruce_planks");
		// Back wall with log pillars and two windows, and side walls.
		fill(sp, at(6, -5, 0), at(6, 5, 3), "minecraft:stone_bricks");
		fill(sp, at(-2, -5, 0), at(6, -5, 3), "minecraft:stone_bricks");
		fill(sp, at(-2, 5, 0), at(6, 5, 3), "minecraft:stone_bricks");
		for (int x : new int[] {-5, 5}) {
			fill(sp, at(6, x, 0), at(6, x, 4), "minecraft:spruce_log");
			fill(sp, at(-2, x, 0), at(-2, x, 4), "minecraft:spruce_log");
		}
		fill(sp, at(6, -4, 4), at(6, 4, 4), "minecraft:stone_brick_wall");
		fill(sp, at(6, -3, 2), at(6, -2, 2), "minecraft:glass_pane[" + along + "=true]");
		fill(sp, at(6, 2, 2), at(6, 3, 2), "minecraft:glass_pane[" + along + "=true]");
		// A trim of spruce stairs along the top of the back wall.
		fill(sp, at(5, -4, 3), at(5, 4, 3), "minecraft:spruce_stairs[facing=" + forward.getSerializedName() + ",half=top]");

		// The Material Boxes: a double chest, a barrel and a shulker box. A chest's partner is clockwise of its facing
		// for type=left.
		BlockPos left = at(5, -2, 0);
		set(sp, left, "minecraft:chest[facing=" + facing + ",type=left]");
		set(sp, left.relative(forward.getOpposite().getClockWise()), "minecraft:chest[facing=" + facing + ",type=right]");
		set(sp, at(5, 0, 0), "minecraft:barrel[facing=" + facing + "]");
		set(sp, at(5, 1, 0), "minecraft:purple_shulker_box[facing=up]");
		// Decoration that isn't a Material Box.
		set(sp, at(5, 0, 1), "minecraft:barrel[facing=up]");
		set(sp, at(5, 0, 2), "minecraft:lantern");
		set(sp, at(5, 3, 0), "minecraft:crafting_table");
		set(sp, at(5, 4, 0), "minecraft:chest[facing=" + facing + "]");
		set(sp, at(5, -4, 0), "minecraft:smithing_table");
		set(sp, at(5, -4, 1), "minecraft:lantern");
		set(sp, at(5, 3, 1), "minecraft:flower_pot");
		sp.getServer().runCommand("time set 1000");
		sp.getServer().runCommand("weather clear");
	}

	private void fillBoxes(TestSingleplayerContext sp) {
		BlockPos chestRight = at(5, -2, 0).relative(forward.getOpposite().getClockWise());
		BlockPos chestLeft = at(5, -2, 0);
		sp.getServer().runOnServer(server -> {
			// The menu shows the type=right half first.
			Container top = container(server, chestRight);
			for (int i = 0; i < 5; i++) {
				top.setItem(i, new ItemStack(Items.STONE_BRICKS, 64));
			}
			top.setItem(5, new ItemStack(Items.STONE_BRICKS, 40));
			for (int i = 9; i < 13; i++) {
				top.setItem(i, new ItemStack(Items.SPRUCE_PLANKS, 64));
			}
			top.setItem(13, new ItemStack(Items.SPRUCE_PLANKS, 30));
			top.setItem(18, new ItemStack(Items.SPRUCE_LOG, 64));
			top.setItem(19, new ItemStack(Items.GLASS_PANE, 64));
			top.setItem(20, new ItemStack(Items.GLASS_PANE, 12));
			top.setItem(21, new ItemStack(Items.TORCH, 32));
			top.setItem(22, new ItemStack(Items.LANTERN, 10));
			container(server, chestLeft).clearContent();

			Container barrel = container(server, at(5, 0, 0));
			barrel.setItem(0, new ItemStack(Items.STONE_BRICK_STAIRS, 64));
			barrel.setItem(1, new ItemStack(Items.STONE_BRICK_STAIRS, 64));
			barrel.setItem(2, new ItemStack(Items.STONE_BRICK_WALL, 30));

			Container shulker = container(server, at(5, 1, 0));
			shulker.setItem(0, new ItemStack(Items.SPRUCE_TRAPDOOR, 16));
			shulker.setItem(1, new ItemStack(Items.SPRUCE_DOOR, 4));
			shulker.setItem(2, new ItemStack(Items.SPRUCE_STAIRS, 24));

			Container decor = container(server, at(5, 4, 0));
			decor.setItem(0, new ItemStack(Items.COBBLESTONE, 64));
		});
	}

	private void giveInventory(TestSingleplayerContext sp) {
		sp.getServer().runOnServer(server -> {
			var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
			inventory.clearContent();
			inventory.setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
			inventory.setItem(1, new ItemStack(Items.DIAMOND_AXE));
			inventory.setItem(2, new ItemStack(Items.STONE_BRICKS, 64));
			inventory.setItem(3, new ItemStack(Items.SPRUCE_PLANKS, 48));
			inventory.setItem(8, new ItemStack(Items.BREAD, 21));
			inventory.setItem(9, new ItemStack(Items.STONE_BRICKS, 64));
			inventory.setItem(10, new ItemStack(Items.STONE_BRICKS, 37));
			inventory.setItem(11, new ItemStack(Items.SPRUCE_LOG, 22));
			inventory.setItem(12, new ItemStack(Items.SPRUCE_STAIRS, 40));
			inventory.setItem(18, new ItemStack(Items.COBBLESTONE, 51));
			inventory.setItem(19, new ItemStack(Items.DIRT, 17));
			ItemStack lighting = new ItemStack(Items.DYED_SHULKER_BOX.pick(DyeColor.LIME));
			lighting.set(DataComponents.CUSTOM_NAME, Component.literal("Lighting & Glass"));
			lighting.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
				new ItemStack(Items.LANTERN, 14), new ItemStack(Items.GLASS_PANE, 20), new ItemStack(Items.TORCH, 64),
				ItemStack.EMPTY, new ItemStack(Items.SEA_LANTERN, 8), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
				ItemStack.EMPTY, new ItemStack(Items.GLASS, 64), new ItemStack(Items.GLASS, 64), new ItemStack(Items.TINTED_GLASS, 6))));
			inventory.setItem(13, lighting);
		});
		sp.getConnection().waitForClientboundPackets();
	}

	private static Container container(MinecraftServer server, BlockPos pos) {
		return (Container) server.overworld().getBlockEntity(pos);
	}

	private static void material(Project project, String id, int count) {
		project.materials.add(new Project.MaterialEntry("minecraft:" + id, count));
	}

	private void teleport(TestSingleplayerContext sp, int f, int x) {
		BlockPos p = at(f, x, 0);
		sp.getServer().runCommand("tp @a " + (p.getX() + 0.5) + " " + p.getY() + " " + (p.getZ() + 0.5));
		sp.getConnection().waitForClientboundPackets();
	}

	private static void markBox(ClientGameTestContext ctx, BlockPos pos, Class<? extends Screen> screen) {
		openContainer(ctx, pos, screen);
		ctx.clickScreenButton("+ Material Box");
		ctx.waitTicks(2);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
	}

	private static void openContainer(ClientGameTestContext ctx, BlockPos pos, Class<? extends Screen> screen) {
		ctx.getInput().lookAt(pos);
		ctx.waitTicks(2);
		ctx.getInput().pressKey(options -> options.keyUse);
		ctx.waitForScreen(screen);
		ctx.waitTicks(3);
	}

	private interface SlotMatch {
		boolean test(Slot slot, Layout.SlotPlan plan);
	}

	/** Puts the cursor on the first slot that matches; a match that's never true just moves it off the slots. */
	private static void hoverSlot(ClientGameTestContext ctx, SlotMatch match) {
		double[] cursor = ctx.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			AbstractContainerScreenAccessor acc = (AbstractContainerScreenAccessor) screen;
			double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
			BoxKey key = BoxTracker.keyFor(screen);
			for (Slot slot : screen.getMenu().slots) {
				Layout.SlotPlan plan = key == null ? null : ProjectStore.layout().plan(key, slot.index);
				if (match.test(slot, plan)) {
					return new double[] {(acc.materialsgui$getLeftPos() + slot.x + 8) * scale, (acc.materialsgui$getTopPos() + slot.y + 8) * scale};
				}
			}
			return new double[] {2, 2};
		});
		// Minecraft ignores the first cursor move after a screen opens, so nudge it first.
		ctx.getInput().setCursorPos(cursor[0] + 1, cursor[1] + 1);
		ctx.waitTick();
		ctx.getInput().setCursorPos(cursor[0], cursor[1]);
		ctx.waitTicks(3);
	}

	/** Hovers slot {@code index} of the shulker preview, a 176x76 panel centered on the screen. */
	private static void moveToPreviewSlot(ClientGameTestContext ctx, int index) {
		double[] cursor = ctx.computeOnClient(mc -> {
			Screen screen = mc.gui.screen();
			double scale = (double) mc.getWindow().getScreenWidth() / mc.getWindow().getGuiScaledWidth();
			int left = (screen.width - 176) / 2;
			int top = (screen.height - 76) / 2;
			return new double[] {(left + 8 + (index % 9) * 18 + 8) * scale, (top + 18 + (index / 9) * 18 + 8) * scale};
		});
		ctx.getInput().setCursorPos(cursor[0], cursor[1]);
		ctx.waitTicks(3);
	}

	private void shot(ClientGameTestContext ctx, String name) {
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		ctx.waitTicks(2);
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDTH, HEIGHT).withDestinationDir(dir).disableCounterPrefix());
	}
}
