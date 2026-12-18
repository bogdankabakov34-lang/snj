package dev.snj.nightmare;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.blaze3d.vertex.PoseStack;

import java.util.Random;

/** Automatic, escalating client-side hallucinations. No player-facing toggles or control binds. */
@Mod.EventBusSubscriber(modid = NightmareMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class NightmareClient {
    private static final Random RANDOM = new Random();
    private static long ticksInRoom;
    private static long lastAudioTick;
    private static long lastWhisperTick;
    private static Object lastLevel;
    private static String whisper = "";
    private static int whisperTicks;

    private NightmareClient() { }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            lastLevel = null;
            ticksInRoom = 0;
            return;
        }
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            ticksInRoom = 0;
            lastAudioTick = 0;
            lastWhisperTick = 0;
        }
        ticksInRoom++;
        if (whisperTicks > 0) whisperTicks--;

        float dread = intensity();
        // Short, rare, quiet high-pitched ticks. Never changes system or master volume.
        if (ticksInRoom - lastAudioTick > 280 + RANDOM.nextInt(420)
                && RANDOM.nextFloat() < 0.025f + dread * 0.11f) {
            mc.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT, 0.025f,
                    1.55f + RANDOM.nextFloat() * 0.4f);
            lastAudioTick = ticksInRoom;
        }
        if (ticksInRoom - lastWhisperTick > 320 + RANDOM.nextInt(500)
                && RANDOM.nextFloat() < 0.05f + dread * 0.17f) {
            String[] thoughts = {
                    "ТЫ ЗДЕСЬ ДАВНО", "СТЕНЫ СТАЛИ БЛИЖЕ", "НЕЧЕГО ЖДАТЬ",
                    "ОНА ПОМНИТ ТЕБЯ", "ВОЗДУХ СТАНОВИТСЯ ТЯЖЕЛЕЕ", "ТЫ УЖЕ СЛЫШАЛ ЭТО"
            };
            whisper = thoughts[RANDOM.nextInt(thoughts.length)];
            whisperTicks = 45 + RANDOM.nextInt(50);
            lastWhisperTick = ticksInRoom;
        }
    }

    /** Unease for 45s, then a slow deterioration over about 18 minutes. */
    public static float intensity() {
        if (ticksInRoom < 20L * 45L) return 0.025f;
        return Math.min(1.0f, (ticksInRoom - 20L * 45L) / (20.0f * 17.0f));
    }

    @SubscribeEvent
    public static void overlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        drawDread(event.getMatrixStack(), mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), intensity());
        drawInventoryAfterimages(mc);
    }

    @SubscribeEvent
    public static void screenOverlay(GuiScreenEvent.DrawScreenEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        PoseStack pose = event.getPoseStack();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        float dread = intensity();
        drawDread(pose, width, height, dread);
        if (event.getGui() instanceof AbstractContainerScreen<?> && dread > 0.08f) {
            // Render-only drifting afterimages over inventory icons. Slot contents and click targets stay intact.
            drawContainerAfterimages(event, mc, dread);
        }
    }

    private static void drawDread(PoseStack pose, int width, int height, float dread) {
        if (dread <= 0.01f) return;
        int blood = (int) (Math.min(0.20f, dread * 0.20f) * 255);
        int cold = (int) ((1.0f - Math.min(dread * 1.5f, 1.0f)) * 7);
        GuiComponent.fill(pose, 0, 0, width, height, (blood << 24) | 0x560006);
        if (cold > 0) GuiComponent.fill(pose, 0, 0, width, height, (cold << 24) | 0x123A60);

        long phase = ticksInRoom / 4;
        int strips = 2 + (int) (dread * 10);
        for (int i = 0; i < strips; i++) {
            int y = Math.floorMod((int) (phase * (i + 3) * 13 + i * 97), Math.max(1, height));
            int shift = (int) (Math.sin(phase * 0.12 + i * 4.1) * dread * 14);
            int alpha = 6 + (int) (dread * 18);
            GuiComponent.fill(pose, Math.max(0, shift), y, Math.max(0, shift) + width, Math.min(height, y + 1 + (int) (dread * 3)),
                    (alpha << 24) | 0xD6D6D6);
        }

        if (dread > 0.3f) {
            int drops = 2 + (int) (dread * 8);
            for (int i = 0; i < drops; i++) {
                int x = Math.floorMod(i * 173 + 43, Math.max(1, width));
                if (x > width / 3 && x < width * 2 / 3) continue;
                int length = (int) ((dread - 0.25f) * 48) + Math.floorMod(i * 19, 18);
                int alpha = 48 + (int) (dread * 86);
                GuiComponent.fill(pose, x, 0, Math.min(width, x + 2 + i % 3), Math.min(height, length),
                        (alpha << 24) | 0x76000A);
            }
        }

        int edge = (int) (dread * Math.min(width, height) * 0.045f);
        int edgeAlpha = (int) (dread * 25);
        if (edge > 0) {
            int color = (edgeAlpha << 24) | 0x690006;
            GuiComponent.fill(pose, 0, 0, edge, height, color);
            GuiComponent.fill(pose, Math.max(0, width - edge), 0, width, height, color);
            GuiComponent.fill(pose, 0, 0, width, Math.max(1, edge / 3), color);
        }

        if (whisperTicks > 0 && !whisper.isEmpty()) {
            int alpha = Math.min(210, 90 + (int) (dread * 100));
            int x = (width - Minecraft.getInstance().font.width(whisper)) / 2;
            GuiComponent.drawString(pose, Minecraft.getInstance().font, whisper, x, height / 2 + 31,
                    (alpha << 24) | 0xC9A9A9);
        }
    }

    private static void drawInventoryAfterimages(Minecraft mc) {
        // Hotbar afterimages are drawn at the same moment as the rest of the HUD.
        float dread = intensity();
        if (dread < 0.12f) return;
        int left = mc.getWindow().getGuiScaledWidth() / 2 - 91;
        int y = mc.getWindow().getGuiScaledHeight() - 19;
        Random glitch = new Random(ticksInRoom / 12L * 31L);
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.isEmpty() || glitch.nextFloat() > dread * 0.27f) continue;
            int dx = (int) ((glitch.nextFloat() - 0.5f) * dread * 12);
            int dy = (int) ((glitch.nextFloat() - 0.5f) * dread * 8);
            mc.getItemRenderer().renderAndDecorateItem(stack, left + 1 + i * 20 + dx, y + dy);
        }
    }

    private static void drawContainerAfterimages(GuiScreenEvent.DrawScreenEvent.Post event, Minecraft mc, float dread) {
        // Keep this restrained: occasional duplicate ghosts suggest the remembered item position is wrong.
        Random glitch = new Random(ticksInRoom / 12L * 101L);
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) event.getGui();
        // Vanilla player inventory geometry. Copies drift from their slots as render-only hallucinations.
        int left = (screen.width - 176) / 2;
        int top = (screen.height - 166) / 2;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (stack.isEmpty() || glitch.nextFloat() > dread * 0.10f) continue;
            int slotX = i < 9 ? left + 8 + i * 18 : left + 8 + (i - 9) % 9 * 18;
            int slotY = i < 9 ? top + 142 : top + 84 + (i - 9) / 9 * 18;
            int dx = (int) ((glitch.nextFloat() - 0.5f) * dread * 20);
            int dy = (int) ((glitch.nextFloat() - 0.5f) * dread * 14);
            mc.getItemRenderer().renderAndDecorateItem(stack, slotX + dx, slotY + dy);
        }
        // A carried stack sometimes leaves a second, false afterimage near the cursor.
        ItemStack held = mc.player.containerMenu.getCarried();
        if (!held.isEmpty() && glitch.nextFloat() < dread * 0.18f) {
            int dx = (int) ((glitch.nextFloat() - 0.5f) * dread * 16);
            int dy = (int) ((glitch.nextFloat() - 0.5f) * dread * 12);
            mc.getItemRenderer().renderAndDecorateItem(held, (int) event.getMouseX() + dx, (int) event.getMouseY() + dy);
        }
    }
}
