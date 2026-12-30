package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.menu.AbstractSimiContainerScreen;
import com.simibubi.create.foundation.item.TooltipHelper;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.compat.viewer.RecipeViews;
import io.github.ashrielv.thebrine.metal.Etcher;
import io.github.ashrielv.thebrine.metal.PatternMenu;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The window in which one tells an invar blaze in a prism what to make, and how: with the names of the recipes, or with their pictures if there is EMI or JEI. Only for clients with Create. */
public final class EtcherScreen extends AbstractSimiContainerScreen<PatternMenu> {
    private static final ResourceLocation PICTURE = TheBrine.id("textures/gui/invar_prism.png");
    private static final int WIDTH = 248, HEIGHT = 126, GAP = 4;
    /** The paper with all recipes, and the handle next to it. */
    private static final int LIST_X = 51, LIST_Y = 24, LIST_WIDTH = 182, LIST_HEIGHT = 91, BAR_X = 236, HANDLE = 14;
    /** Everything that is on a list, if there is one in the slot. */
    private static final int ITEMS_X = 9, ITEMS_Y = 51, ITEM = 18, COLUMNS = 2, ROWS = 3;
    /** How high a name is, and how much is around a picture. */
    private static final int ROW = 15, LINE = 9, EDGE = 3;
    private static final int INK = 0xDDEEFF, CHOSEN = 0xFFD65C, SHEET = 0xFFC6C6C6;

    /** Where something is in the picture of the window. */
    private enum Mark {
        CHOSEN(8, 8, 7), OPEN(18, 6, 8), NONE(28, 7, 7), FUEL(38, 8, 9);

        private final int u, width, height;

        Mark(int u, int width, int height) {
            this.u = u;
            this.width = width;
            this.height = height;
        }

        void draw(GuiGraphics graphics, int x, int y) {
            graphics.blit(PICTURE, x, y, this.u, 130, this.width, this.height);
        }
    }

    /** @param name what it is called, on as many lines as that takes */
    private record Entry(Etcher.Option option, @Nullable RecipeViews.View view, List<String> name, int top, int height) {
        /** Those that are too wide get smaller. */
        float scale() {
            return this.view == null ? 1 : Math.min(1, (LIST_WIDTH - 4F) / this.view.width());
        }

        int left() {
            return this.view == null ? 0 : (LIST_WIDTH - Math.round(this.view.width() * this.scale())) / 2;
        }
    }

    private List<ItemStack> targets = List.of();
    private List<Etcher.Option> options = List.of();
    private List<Entry> entries = List.of();
    private ItemStack target = ItemStack.EMPTY;
    private int row;
    private float scroll, seen;
    private boolean pulling;
    /** Ticks since it has asked for pictures. */
    private int asked;

    public EtcherScreen(PatternMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static void listen(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(Content.PATTERN_MENU.get(), EtcherScreen::new));
    }

    @Override
    protected void init() {
        this.setWindowSize(WIDTH, HEIGHT + GAP + AllGuiTextures.PLAYER_INVENTORY.getHeight());
        super.init();
        this.refresh();
    }

    // What there is to choose from

    /** Where the slot is on the screen. */
    public Rect2i slot() {
        return new Rect2i(this.leftPos + PatternMenu.SLOT_X, this.topPos + PatternMenu.SLOT_Y, 16, 16);
    }

    /** Somebody has dragged a picture of this into the slot. */
    public void show(ItemStack stack) {
        if (!stack.isEmpty()) this.send(stack.copyWithCount(1), null);
    }

    private void send(ItemStack item, @Nullable ResourceLocation recipe) {
        PatternMenu.Choice choice = new PatternMenu.Choice(this.menu.containerId, item, Optional.ofNullable(recipe));
        if (this.minecraft == null || this.minecraft.player == null) return;
        choice.handle(this.minecraft.player);
        PacketDistributor.sendToServer(choice);
        this.refresh();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.refresh();
        // EMI and JEI may still be busy when somebody opens this right after they have joined.
        if (++this.asked % 20 == 0 && this.entries.stream().anyMatch(entry -> entry.view == null)) this.arrange(RecipeViews.of(this.target, this.options));
        for (Entry entry : this.entries) if (entry.view != null) entry.view.tick();
    }

    private void refresh() {
        Etcher etcher = this.menu.etcher();
        if (etcher == null) return;
        this.targets = etcher.targets();
        if (this.targets.stream().noneMatch(one -> ItemStack.isSameItemSameComponents(one, this.target)))
            // The first one that still needs a choice.
            this.target = this.targets.stream().filter(one -> etcher.choice(one) == null && !etcher.options(one).isEmpty()).findFirst().orElse(this.targets.isEmpty() ? ItemStack.EMPTY : this.targets.getFirst());
        this.row = Mth.clamp(this.row, 0, this.rows());
        List<Etcher.Option> options = etcher.options(this.target);
        if (options.equals(this.options)) return;
        this.options = options;
        this.entries = List.of();
        this.arrange(RecipeViews.of(this.target, options));
        this.scroll = this.seen = 0;
        // What somebody has chosen is there at once.
        Etcher.Option choice = etcher.choice(this.target);
        for (Entry entry : this.entries) if (choice != null && entry.option.id().equals(choice.id())) this.scroll = this.seen = Mth.clamp(entry.top, 0, this.most());
    }

    /** One below the other, as long as there are more pictures of them than before. */
    private void arrange(Map<ResourceLocation, RecipeViews.View> views) {
        if (!this.entries.isEmpty() && views.size() <= this.entries.stream().filter(entry -> entry.view != null).count()) return;
        this.entries = new ArrayList<>();
        int top = 0;
        for (Etcher.Option option : this.options) {
            RecipeViews.View view = views.get(option.picture());
            Entry entry = new Entry(option, view, this.lines(option), top, 0);
            int height = view == null ? ROW + (entry.name.size() - 1) * LINE : Math.round(view.height() * entry.scale()) + 2 * EDGE;
            this.entries.add(new Entry(option, view, entry.name, top, height));
            top += height + 1;
        }
        this.scroll = Mth.clamp(this.scroll, 0, this.most());
    }

    /** All of its name. If that is too long, there is a new line behind a slash. */
    private List<String> lines(Etcher.Option option) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String part : option.id().toString().split("(?<=[/:])")) {
            if (!line.isEmpty() && this.font.width(line + part) > LIST_WIDTH - 30) {
                lines.add(line);
                line = "  ";
            }
            line += part;
        }
        lines.add(line);
        return lines;
    }

    /** How far one can go down in the list of recipes, and in that of items. */
    private int most() {
        return this.entries.isEmpty() ? 0 : Math.max(0, this.entries.getLast().top + this.entries.getLast().height - LIST_HEIGHT);
    }

    private int rows() {
        return Math.max(0, (this.targets.size() + COLUMNS - 1) / COLUMNS - ROWS);
    }

    // The mouse

    private boolean isInList(double x, double y) {
        return x >= this.leftPos + LIST_X && x < this.leftPos + LIST_X + LIST_WIDTH && y >= this.topPos + LIST_Y && y < this.topPos + LIST_Y + LIST_HEIGHT;
    }

    @Nullable
    private Entry entry(double x, double y) {
        if (!this.isInList(x, y)) return null;
        double at = y - this.topPos - LIST_Y + this.seen;
        return this.entries.stream().filter(entry -> at >= entry.top && at < entry.top + entry.height).findFirst().orElse(null);
    }

    @Nullable
    private ItemStack item(double x, double y) {
        int column = Mth.floor((x - this.leftPos - ITEMS_X) / ITEM), row = Mth.floor((y - this.topPos - ITEMS_Y) / ITEM), number = (this.row + row) * COLUMNS + column;
        return column < 0 || column >= COLUMNS || row < 0 || row >= ROWS || number >= this.targets.size() ? null : this.targets.get(number);
    }

    private boolean isOnBar(double x, double y) {
        return x >= this.leftPos + BAR_X - 1 && x < this.leftPos + BAR_X + 6 && y >= this.topPos + LIST_Y && y < this.topPos + LIST_Y + LIST_HEIGHT;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        Entry entry = this.entry(x, y);
        ItemStack item = this.item(x, y);
        if (entry != null) this.send(this.target, entry.option.id());
        else if (item != null) {
            this.target = item;
            this.refresh();
        } else if (this.isOnBar(x, y) && this.most() > 0) {
            this.pulling = true;
            this.pull(y);
            return true;
        } else return super.mouseClicked(x, y, button);
        if (this.minecraft != null) this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        return true;
    }

    private void pull(double y) {
        this.scroll = this.seen = Mth.clamp((float) (y - this.topPos - LIST_Y - HANDLE / 2.0) / (LIST_HEIGHT - HANDLE), 0, 1) * this.most();
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
        if (!this.pulling) return super.mouseDragged(x, y, button, dragX, dragY);
        this.pull(y);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        this.pulling = false;
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.isInList(x, y) || this.isOnBar(x, y)) this.scroll = Mth.clamp(this.scroll - (float) scrollY * 24, 0, this.most());
        else if (x >= this.leftPos + ITEMS_X && x < this.leftPos + ITEMS_X + ITEM * COLUMNS && y >= this.topPos + ITEMS_Y && y < this.topPos + ITEMS_Y + ITEM * ROWS) this.row = Mth.clamp(this.row - (int) Math.signum(scrollY), 0, this.rows());
        else return super.mouseScrolled(x, y, scrollX, scrollY);
        return true;
    }

    // Looks

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        this.renderPlayerInventory(graphics, this.getLeftOfCentered(AllGuiTextures.PLAYER_INVENTORY.getWidth()), this.topPos + HEIGHT + GAP);
        graphics.blit(PICTURE, this.leftPos, this.topPos, 0, 0, WIDTH, HEIGHT);
        graphics.drawString(this.font, this.title, this.leftPos + (WIDTH - this.font.width(this.title)) / 2, this.topPos + 5, 0x3A4444, false);
        Etcher etcher = this.menu.etcher();
        if (etcher == null) return;
        this.renderItems(graphics, etcher, mouseX, mouseY);
        this.seen = Math.abs(this.scroll - this.seen) < 0.5F ? this.scroll : Mth.lerp(0.3F, this.seen, this.scroll);
        int left = this.leftPos + LIST_X, top = this.topPos + LIST_Y;
        if (this.entries.isEmpty()) {
            Component text = Component.translatable(this.target.isEmpty() ? "the_brine.prism.invar.empty" : "the_brine.prism.invar.none");
            List<FormattedCharSequence> lines = this.font.split(text, LIST_WIDTH - 24);
            int y = top + (LIST_HEIGHT - lines.size() * 10) / 2;
            for (FormattedCharSequence line : lines) {
                graphics.drawString(this.font, line, left + (LIST_WIDTH - this.font.width(line)) / 2, y, INK, false);
                y += 10;
            }
            return;
        }
        Etcher.Option choice = etcher.choice(this.target);
        Entry pointed = this.entry(mouseX, mouseY);
        graphics.enableScissor(left, top, left + LIST_WIDTH, top + LIST_HEIGHT);
        for (Entry entry : this.entries) {
            int y = Math.round(entry.top - this.seen);
            if (y + entry.height < 0 || y > LIST_HEIGHT) continue;
            boolean chosen = choice != null && choice.id().equals(entry.option.id());
            graphics.pose().pushPose();
            graphics.pose().translate(left, top + y, 0);
            if (entry.view == null) this.renderName(graphics, entry, chosen, entry == pointed);
            else this.renderPicture(graphics, entry, chosen, entry == pointed, mouseX - left, mouseY - top - y, partialTick);
            graphics.pose().popPose();
        }
        graphics.disableScissor();
        if (this.most() > 0) graphics.blit(PICTURE, this.leftPos + BAR_X, top + Math.round(this.seen / this.most() * (LIST_HEIGHT - HANDLE)), 0, 130, 5, HANDLE);
    }

    private void renderItems(GuiGraphics graphics, Etcher etcher, int mouseX, int mouseY) {
        ItemStack pointed = this.item(mouseX, mouseY);
        for (int i = 0; i < ROWS * COLUMNS && this.row * COLUMNS + i < this.targets.size(); i++) {
            ItemStack item = this.targets.get(this.row * COLUMNS + i);
            int x = this.leftPos + ITEMS_X + i % COLUMNS * ITEM, y = this.topPos + ITEMS_Y + i / COLUMNS * ITEM;
            boolean shown = ItemStack.isSameItemSameComponents(item, this.target);
            graphics.fill(x, y, x + ITEM - 1, y + ITEM - 1, shown ? 0xFFE29626 : 0xFF343E40);
            graphics.fill(x + 1, y + 1, x + ITEM - 2, y + ITEM - 2, item == pointed ? 0xFF7E9094 : 0xFF546062);
            graphics.renderItem(item, x, y);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            Mark mark = etcher.choice(item) != null ? Mark.CHOSEN : etcher.options(item).isEmpty() ? Mark.NONE : Mark.OPEN;
            mark.draw(graphics, x + ITEM - 1 - mark.width, y + ITEM - 1 - mark.height);
            graphics.pose().popPose();
        }
    }

    /** Only what it is called, if nobody knows more than that. */
    private void renderName(GuiGraphics graphics, Entry entry, boolean chosen, boolean pointed) {
        graphics.fill(1, 1, LIST_WIDTH - 1, entry.height, chosen ? 0xFF6E4A1C : pointed ? 0xFF3E6A9E : 0xC01C3454);
        if (chosen) graphics.renderOutline(1, 1, LIST_WIDTH - 2, entry.height - 1, 0xFFE29626);
        if (chosen) Mark.CHOSEN.draw(graphics, LIST_WIDTH - 12, 4);
        if (entry.option.fueled()) Mark.FUEL.draw(graphics, LIST_WIDTH - (chosen ? 23 : 12), 3);
        for (int i = 0; i < entry.name.size(); i++) graphics.drawString(this.font, entry.name.get(i), 5, 4 + i * LINE, chosen ? CHOSEN : INK, false);
    }

    private void renderPicture(GuiGraphics graphics, Entry entry, boolean chosen, boolean pointed, int mouseX, int mouseY, float partialTick) {
        int left = Math.max(entry.left() - EDGE, 0), right = LIST_WIDTH - left, bottom = entry.height;
        graphics.fill(left, 0, right, bottom, chosen ? 0xFFE29626 : pointed ? 0xFFF2FFFC : 0xFF343E40);
        if (chosen) graphics.fill(left, 0, right, 1, 0xFFFFD65C);
        graphics.fill(left + (chosen ? 2 : 1), chosen ? 2 : 1, right - (chosen ? 2 : 1), bottom - (chosen ? 2 : 1), SHEET);
        float scale = entry.scale();
        graphics.pose().pushPose();
        graphics.pose().translate(entry.left(), EDGE, 0);
        graphics.pose().scale(scale, scale, 1);
        entry.view.draw(graphics, Math.round((mouseX - entry.left()) / scale), Math.round((mouseY - EDGE) / scale), partialTick);
        graphics.pose().popPose();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        if (chosen) Mark.CHOSEN.draw(graphics, right - 11, 3);
        if (entry.option.fueled()) Mark.FUEL.draw(graphics, left + 3, 3);
        graphics.pose().popPose();
    }

    @Override
    protected void renderForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Entry entry = this.entry(mouseX, mouseY);
        ItemStack item = this.item(mouseX, mouseY);
        if (this.hoveredSlot != null && this.hoveredSlot.index == 0 && !this.hoveredSlot.hasItem())
            graphics.renderComponentTooltip(this.font, TooltipHelper.cutTextComponent(Component.translatable("the_brine.prism.invar.slot"), FontHelper.Palette.GRAY_AND_BLUE), mouseX, mouseY);
        else if (item != null && this.menu.getCarried().isEmpty()) graphics.renderTooltip(this.font, item, mouseX, mouseY);
        else if (entry != null && !this.explain(graphics, entry, mouseX, mouseY)) this.name(graphics, entry, mouseX, mouseY);
        super.renderForeground(graphics, mouseX, mouseY, partialTick);
    }

    /** Lets the picture say what is below the mouse. */
    private boolean explain(GuiGraphics graphics, Entry entry, int mouseX, int mouseY) {
        if (entry.view == null) return false;
        int left = this.leftPos + LIST_X + entry.left(), top = this.topPos + LIST_Y + Math.round(entry.top - this.seen) + EDGE;
        float scale = entry.scale();
        int x = Math.round((mouseX - left) / scale), y = Math.round((mouseY - top) / scale);
        return entry.view.hint(graphics, mouseX - x, mouseY - y, x, y);
    }

    private void name(GuiGraphics graphics, Entry entry, int mouseX, int mouseY) {
        Etcher etcher = this.menu.etcher();
        Etcher.Option choice = etcher == null ? null : etcher.choice(this.target);
        List<Component> lines = new ArrayList<>(List.of(Component.literal(entry.option.id().toString())));
        if (entry.option.fueled()) lines.add(Component.translatable("the_brine.prism.invar.fueled").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(choice != null && choice.id().equals(entry.option.id()) ? "the_brine.prism.invar.chosen" : "the_brine.prism.invar.click").withStyle(ChatFormatting.GRAY));
        graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
    }
}
