package eu.pankraz01.villagertradings.api.trade;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import eu.pankraz01.villagertradings.VillagerTradings;
import eu.pankraz01.villagertradings.config.TranslationConfig;

@Environment(EnvType.CLIENT)
public final class TradeScreen extends Screen {
    private static final ResourceLocation BACKGROUND =
        ResourceLocation.fromNamespaceAndPath(VillagerTradings.MOD_ID, "textures/gui/inventory.png");

    private static final int TEXTURE_WIDTH = 256;
    private static final int TEXTURE_HEIGHT = 256;
    private static final int PANEL_WIDTH = 248;
    private static final int PANEL_HEIGHT = 180;
    private static final int PADDING = 12;
    private static final int SLOT_SIZE = 18;
    private static final int SLOT_SPACING = 10;

    private final TradeRecipe recipe;
    private final UUID villagerId;

    private Button tradeButton;
    private List<SlotRenderData> slots = List.of();
    private int panelLeft;
    private int panelTop;
    private int panelRight;
    private int panelBottom;

    private TradeScreen(TradeRecipe recipe, UUID villagerId) {
        super(TranslationConfig.component("screen.title"));
        this.recipe = recipe;
        this.villagerId = villagerId;
    }

    public static void open(TradeRecipe recipe, UUID villagerId) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new TradeScreen(recipe, villagerId));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        this.panelLeft = centerX - PANEL_WIDTH / 2;
        this.panelTop = centerY - PANEL_HEIGHT / 2;
        this.panelRight = centerX + PANEL_WIDTH / 2;
        this.panelBottom = centerY + PANEL_HEIGHT / 2;

        int buttonY = panelBottom - PADDING - 20;
        int buttonWidth = 90;
        int buttonHeight = 20;
        int buttonGap = 8;
        int totalWidth = buttonWidth * 2 + buttonGap;
        int startX = centerX - totalWidth / 2;

        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .pos(startX, buttonY).size(buttonWidth, buttonHeight).build());
        this.tradeButton = Button.builder(TranslationConfig.component("screen.trade_button"), button -> {
            TradeNetworking.requestTrade(villagerId);
            updateButtonState();
        }).pos(startX + buttonWidth + buttonGap, buttonY).size(buttonWidth, buttonHeight).build();

        addRenderableWidget(tradeButton);

        this.slots = buildSlots();
        updateButtonState();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        renderPanel(graphics);
        renderSlots(graphics);
        renderFlowArrows(graphics);
        renderTooltipIfNeeded(graphics, mouseX, mouseY);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        int targetWidth = PANEL_WIDTH + PADDING * 2;
        int targetHeight = PANEL_HEIGHT + PADDING * 2;
        int left = this.width / 2 - targetWidth / 2;
        int top = this.height / 2 - targetHeight / 2;
        graphics.blit(BACKGROUND, left, top, 0, 0, targetWidth, targetHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        graphics.fill(0, 0, this.width, this.height, 0x60000000);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void tick() {
        updateButtonState();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void updateButtonState() {
        Player player = this.minecraft != null ? this.minecraft.player : null;
        if (player == null) return;

        boolean hasItems = TradeUtil.hasRequiredItems(player, recipe.inputs());
        if (this.tradeButton != null) {
            this.tradeButton.active = hasItems;
        }
    }

    private void renderPanel(GuiGraphics graphics) {
        int headerHeight = 28;
        int containerTop = panelTop + headerHeight;
        int halfWidth = (PANEL_WIDTH - (PADDING * 3)) / 2;
        int leftBoxLeft = panelLeft + PADDING;
        int rightBoxLeft = panelLeft + PADDING * 2 + halfWidth;

        // Container style similar to vanilla inventories.
        graphics.fill(panelLeft - 2, panelTop - 2, panelRight + 2, panelBottom + 2, 0xC0302F30);
        graphics.fill(panelLeft, panelTop, panelRight, panelBottom, 0xFF373737);
        graphics.fill(panelLeft + 1, panelTop + 1, panelRight - 1, panelBottom - 1, 0xFFBEBEBE);
        graphics.fill(panelLeft + 1, panelTop + 1, panelRight - 1, panelTop + headerHeight, 0xFFE0E0E0);

        graphics.drawString(this.font, this.title, panelLeft + PADDING, panelTop + 10, 0x3F3F3F, false);
        graphics.drawString(this.font, TranslationConfig.text("screen.required_label"), leftBoxLeft + 4, panelTop + 34, 0x4F4F4F, false);
        String resultLabel = TranslationConfig.text("screen.result_label");
        graphics.drawString(this.font, resultLabel, panelRight - PADDING - this.font.width(resultLabel), panelTop + 34, 0x4F4F4F, false);

        renderContainer(graphics, leftBoxLeft, containerTop, leftBoxLeft + halfWidth, panelBottom - PADDING);
        renderContainer(graphics, rightBoxLeft, containerTop, rightBoxLeft + halfWidth, panelBottom - PADDING);
    }

    private void renderContainer(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, 0xFFD0D0D0);
        graphics.fill(left, top, right, top + 1, 0xFF8B8B8B);
        graphics.fill(left, bottom - 1, right, bottom, 0xFF8B8B8B);
        graphics.fill(left, top, left + 1, bottom, 0xFF8B8B8B);
        graphics.fill(right - 1, top, right, bottom, 0xFF8B8B8B);
    }

    private List<SlotRenderData> buildSlots() {
        int headerHeight = 32;
        int containerTop = panelTop + headerHeight;
        int containerBottom = panelBottom - PADDING;
        int halfWidth = (PANEL_WIDTH - (PADDING * 3)) / 2;
        int leftBoxLeft = panelLeft + PADDING;
        int rightBoxLeft = panelLeft + PADDING * 2 + halfWidth;

        List<SlotRenderData> renderSlots = new ArrayList<>();
        int outputAreaX = rightBoxLeft + (halfWidth - SLOT_SIZE) / 2;
        int containerHeight = containerBottom - containerTop;

        int maxColumns = Math.min(3, Math.max(1, (halfWidth + SLOT_SPACING) / (SLOT_SIZE + SLOT_SPACING)));
        int inputCount = recipe.inputs().size();
        int columns = Math.min(maxColumns, Math.max(1, inputCount));
        int rows = (int) Math.ceil(inputCount / (double) columns);
        int inputBlockWidth = columns * SLOT_SIZE + Math.max(0, columns - 1) * SLOT_SPACING;
        int inputBlockHeight = rows * SLOT_SIZE + Math.max(0, rows - 1) * SLOT_SPACING;

        int inputStartX = leftBoxLeft + Math.max(4, (halfWidth - inputBlockWidth) / 2);
        int inputStartY = containerTop + Math.max(8, (containerHeight - inputBlockHeight) / 2);

        for (int i = 0; i < inputCount; i++) {
            int row = i / columns;
            int col = i % columns;
            int x = inputStartX + col * (SLOT_SIZE + SLOT_SPACING);
            int y = inputStartY + row * (SLOT_SIZE + SLOT_SPACING);
            renderSlots.add(new SlotRenderData(x, y, recipe.inputs().get(i)));
        }

        int outputY = containerTop + containerHeight / 2 - SLOT_SIZE / 2;
        renderSlots.add(new SlotRenderData(outputAreaX, outputY, recipe.result()));
        return List.copyOf(renderSlots);
    }

    private void renderSlots(GuiGraphics graphics) {
        for (SlotRenderData slot : slots) {
            graphics.fill(slot.x - 1, slot.y - 1, slot.x + SLOT_SIZE + 1, slot.y + SLOT_SIZE + 1, 0xFF8B8B8B);
            graphics.fill(slot.x, slot.y, slot.x + SLOT_SIZE, slot.y + SLOT_SIZE, 0xFFC6C6C6);
            graphics.renderItem(slot.stack, slot.x, slot.y);
            graphics.renderItemDecorations(this.font, slot.stack, slot.x, slot.y);
        }
    }

    private void renderFlowArrows(GuiGraphics graphics) {
        int centerY = panelTop + (panelBottom - panelTop) / 2 - 4;
        int startX = panelLeft + PANEL_WIDTH / 2 - 12;
        graphics.drawString(this.font, TranslationConfig.text("screen.flow_label"), startX - 20, centerY - 20, 0x3F3F3F, false);
        graphics.drawString(this.font, "=>", startX, centerY, 0x3F3F3F, false);
    }

    private void renderTooltipIfNeeded(GuiGraphics graphics, int mouseX, int mouseY) {
        SlotRenderData hovered = hoveredSlot(mouseX, mouseY);
        if (hovered != null) {
            graphics.renderTooltip(this.font, hovered.stack, mouseX, mouseY);
        }
    }

    private SlotRenderData hoveredSlot(int mouseX, int mouseY) {
        for (SlotRenderData slot : slots) {
            if (mouseX >= slot.x && mouseX <= slot.x + SLOT_SIZE && mouseY >= slot.y && mouseY <= slot.y + SLOT_SIZE) {
                return slot;
            }
        }
        return null;
    }

    private record SlotRenderData(int x, int y, ItemStack stack) {}
}
