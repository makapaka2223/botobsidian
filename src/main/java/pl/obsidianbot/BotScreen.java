package pl.obsidianbot;

import net.minecraft.block.BarrelBlock;
import net.minecraft.block.ChestBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public class BotScreen extends Screen {
    private final ObsidianBot bot = ObsidianBot.INSTANCE;
    private final BotConfig cfg = bot.cfg;
    private TextFieldWidget blockField;

    public BotScreen() { super(Text.literal("ObsidianBot")); }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 - 105, w = 220, x = cx - w / 2;

        blockField = new TextFieldWidget(textRenderer, x + 24, y, w - 24, 20, Text.literal("block"));
        blockField.setMaxLength(100);
        blockField.setText(cfg.block);
        blockField.setChangedListener(s -> cfg.block = s.trim());
        addDrawableChild(blockField);
        y += 28;

        addDrawableChild(ButtonWidget.builder(Text.literal((cfg.hasHome ? "§a✔ " : "§c✘ ") + "Ustaw HOME (wpisz /home, potem klik)"), b -> {
            BlockPos p = MinecraftClient.getInstance().player.getBlockPos();
            cfg.hasHome = true; cfg.homeX = p.getX(); cfg.homeY = p.getY(); cfg.homeZ = p.getZ();
            cfg.save(); clearAndInit();
        }).dimensions(x, y, w, 20).build());
        y += 24;

        addDrawableChild(ButtonWidget.builder(Text.literal((cfg.hasChest ? "§a✔ " : "§c✘ ") + "Ustaw SKRZYNKE (patrz na nia)"), b -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                var block = mc.world.getBlockState(hit.getBlockPos()).getBlock();
                if (block instanceof ChestBlock || block instanceof BarrelBlock) {
                    BlockPos p = hit.getBlockPos();
                    cfg.hasChest = true; cfg.chestX = p.getX(); cfg.chestY = p.getY(); cfg.chestZ = p.getZ();
                    cfg.save(); clearAndInit();
                    return;
                }
            }
            mc.player.sendMessage(Text.literal("§c[ObsidianBot] Patrz na skrzynke/beczke i kliknij ponownie."), false);
        }).dimensions(x, y, w, 20).build());
        y += 24;

        String rec = bot.recording ? "§c■ ZAKONCZ nagrywanie trasy (" + bot.routeSize() + " pkt)"
            : (cfg.route.size() >= 2 ? "§a✔ " : "§c✘ ") + "NAGRAJ trase HOME -> portal (" + cfg.route.size() + " pkt)";
        addDrawableChild(ButtonWidget.builder(Text.literal(rec), b -> {
            bot.toggleRecording(MinecraftClient.getInstance());
            close();
        }).dimensions(x, y, w, 20).build());
        y += 28;

        addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> { cfg.stacks = Math.max(1, cfg.stacks - 1); cfg.save(); })
            .dimensions(x, y, 30, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> { cfg.stacks = Math.min(30, cfg.stacks + 1); cfg.save(); })
            .dimensions(x + w - 30, y, 30, 20).build());
        y += 28;

        addDrawableChild(ButtonWidget.builder(Text.literal("Odlacz przy zagrozeniu: " + (cfg.disconnectOnDanger ? "§aTAK" : "§cNIE")), b -> {
            cfg.disconnectOnDanger = !cfg.disconnectOnDanger; cfg.save(); clearAndInit();
        }).dimensions(x, y, w, 20).build());
        y += 28;

        addDrawableChild(ButtonWidget.builder(Text.literal(bot.isRunning() ? "§c■ STOP" : "§a▶ START"), b -> {
            cfg.block = blockField.getText().trim(); cfg.save();
            bot.toggle(MinecraftClient.getInstance());
            close();
        }).dimensions(x, y, w, 24).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int cx = width / 2, y0 = height / 2 - 105, x = cx - 110;
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("§6§lObsidianBot"), cx, y0 - 16, 0xFFFFFF);
        ctx.drawItem(new ItemStack(bot.itemOf()), x + 2, y0 + 2);
        ctx.drawCenteredTextWithShadow(textRenderer,
            Text.literal("Prog odlozenia: " + cfg.stacks + " stackow (" + cfg.stacks * 64 + " szt.)"),
            cx, y0 + 28 + 24 * 3 + 4 + 10 - 0, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Stan: " + bot.state), cx, height / 2 + 105, 0xAAAAAA);
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() { cfg.block = blockField.getText().trim(); cfg.save(); }
}
