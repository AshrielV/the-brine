package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.CreateClient;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.item.TooltipHelper;
import com.simibubi.create.foundation.utility.CreateLang;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.metal.MasonMenu;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.ArrayList;
import java.util.List;

/** The window of a pylon with an invar blaze. Its buttons are those of a schematicannon. Only for clients with Create. */
public final class MasonScreen extends AbstractSimiContainerScreen<MasonMenu> {
    private static final ResourceLocation PICTURE = TheBrine.id("textures/gui/invar_pylon.png");
    private static final int WIDTH = 212, HEIGHT = 95, GAP = 4;
    /** The paper that it writes on. */
    private static final int PAPER_X = 46, PAPER_Y = 23, PAPER_WIDTH = 150, PAPER_HEIGHT = 36, BUTTONS_Y = 68;
    private static final int INK = 0xDDEEFF, ALARM = 0xFFC9A8;

    /** With its number in the menu, and the name of what it does. */
    private record Choice(IconButton button, int number, String name) {
    }

    private final List<Choice> choices = new ArrayList<>();

    public MasonScreen(MasonMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static void listen(IEventBus modBus, IEventBus bus) {
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(Content.MASON_MENU.get(), MasonScreen::new));
        // After Create, which says of everything on a plaque that one has to click and hold.
        bus.addListener(EventPriority.LOW, (ClientTickEvent.Post event) -> hint(Minecraft.getInstance()));
    }

    private static void hint(Minecraft game) {
        if (game.level == null || !(game.hitResult instanceof BlockHitResult hit) || !(game.level.getBlockEntity(hit.getBlockPos()) instanceof WorkingPylon pylon)) return;
        if (pylon.getBehaviour(ScrollValueBehaviour.TYPE) instanceof MasonPanel panel && panel.isActive() && panel.testHit(hit.getLocation()))
            CreateClient.VALUE_SETTINGS_HANDLER.showHoverTip(List.of(panel.label.copy(), Component.translatable("the_brine.pylon.click_to_open")));
    }

    @Override
    protected void init() {
        this.setWindowSize(WIDTH, HEIGHT + GAP + AllGuiTextures.PLAYER_INVENTORY.getHeight());
        super.init();
        this.choices.clear();
        List<AllIcons> modes = List.of(AllIcons.I_DONT_REPLACE, AllIcons.I_REPLACE_SOLID, AllIcons.I_REPLACE_ANY, AllIcons.I_REPLACE_EMPTY);
        List<String> names = List.of("dontReplaceSolid", "replaceWithSolid", "replaceWithAny", "replaceWithEmpty");
        for (int i = 0; i < modes.size(); i++) this.add(i, modes.get(i), 46 + i * 18, names.get(i));
        this.add(InvarMason.SKIP, AllIcons.I_SKIP_MISSING, 126, "skipMissing");
        this.add(InvarMason.SPARE, AllIcons.I_SKIP_BLOCK_ENTITIES, 146, "skipBlockEntities");
        IconButton done = new IconButton(this.leftPos + 180, this.topPos + BUTTONS_Y, AllIcons.I_CONFIRM);
        done.withCallback(this::onClose);
        this.addRenderableWidget(done);
        this.containerTick();
    }

    private void add(int number, AllIcons icon, int x, String name) {
        IconButton button = new IconButton(this.leftPos + x, this.topPos + BUTTONS_Y, icon);
        button.withCallback(() -> {
            if (this.minecraft != null && this.minecraft.gameMode != null) this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, number);
        });
        this.addRenderableWidget(button);
        this.choices.add(new Choice(button, number, name));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        Mason mason = this.menu.mason();
        if (mason == null) return;
        for (Choice choice : this.choices) {
            boolean on = choice.button.green = mason.isChosen(choice.number);
            choice.button.setToolTip(CreateLang.translateDirect("gui.schematicannon.option." + choice.name));
            if (!choice.button.isHovered()) continue;
            choice.button.getToolTip().add(TooltipHelper.holdShift(FontHelper.Palette.BLUE, hasShiftDown()));
            if (!hasShiftDown()) continue;
            choice.button.getToolTip().add(CreateLang.translateDirect(on ? "gui.schematicannon.optionEnabled" : "gui.schematicannon.optionDisabled").withStyle(on ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
            choice.button.getToolTip().addAll(TooltipHelper.cutTextComponent(CreateLang.translateDirect("gui.schematicannon.option." + choice.name + ".description"), FontHelper.Palette.ALL_GRAY));
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        this.renderPlayerInventory(graphics, this.getLeftOfCentered(AllGuiTextures.PLAYER_INVENTORY.getWidth()), this.topPos + HEIGHT + GAP);
        graphics.blit(PICTURE, this.leftPos, this.topPos, 0, 0, WIDTH, HEIGHT);
        graphics.drawString(this.font, this.title, this.leftPos + (WIDTH - this.font.width(this.title)) / 2, this.topPos + 5, 0x3A4444, false);
        Mason mason = this.menu.mason();
        if (mason == null) return;
        boolean picture = !mason.wanted().isEmpty();
        List<FormattedCharSequence> lines = this.font.split(mason.message(), PAPER_WIDTH - (picture ? 24 : 6));
        int y = this.topPos + PAPER_Y + (PAPER_HEIGHT - lines.size() * 10) / 2 + 1;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(this.font, line, this.leftPos + PAPER_X + 3, y, mason.needsHelp() ? ALARM : INK, false);
            y += 10;
        }
        if (picture) graphics.renderItem(mason.wanted(), this.leftPos + PAPER_X + PAPER_WIDTH - 20, this.topPos + PAPER_Y + (PAPER_HEIGHT - 16) / 2);
    }

    @Override
    protected void renderForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (this.hoveredSlot != null && this.hoveredSlot.index == 0 && !this.hoveredSlot.hasItem())
            graphics.renderComponentTooltip(this.font, TooltipHelper.cutTextComponent(Component.translatable("the_brine.pylon.invar.slot"), FontHelper.Palette.GRAY_AND_BLUE), mouseX, mouseY);
        super.renderForeground(graphics, mouseX, mouseY, partialTick);
    }
}
