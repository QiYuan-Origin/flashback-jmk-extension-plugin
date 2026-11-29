package dev.jmk.flashback.recording;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;

public final class RecordingNotice {
    private static final String NAMESPACE = "flashback-jmk-extension-plugin";
    private static final Identifier CARD = Identifier.fromNamespaceAndPath(NAMESPACE, "textures/gui/recording_notice.png");
    private static final Identifier BADGE = Identifier.fromNamespaceAndPath(NAMESPACE, "textures/gui/recording_badge.png");
    private static final double SCENE_WIDTH = 2560;
    private static final double SCENE_HEIGHT = 1440;
    private static final double CARD_HALF_WIDTH = 142 * 2.335;
    private static final double CARD_HALF_HEIGHT = 27 * 2.335;
    private static final double FIRST_X = 2907.3125;
    private static final double FINAL_X = 2357.5625;
    private static final double PIVOT_X = -151.854736;
    private static final double CENTER_Y = 87.5;
    private static final double DURATION_MS = 732;
    private static final Component TITLE = defaultFont(Component.translatable(RecordingGate.KEY + "notice"));
    private static final Component ACTION = defaultFont(Component.translatable(RecordingGate.KEY + "action"));
    private static final Component WARNING = defaultFont(Component.literal("！"));

    private RecordingNotice() {}

    public record Bounds(int x, int y, int width, int height) {}

    public static Bounds bounds(int width, int height, long age) {
        double scale = scale(width, height);
        double center = centerX(age) - SCENE_WIDTH;
        int x = Math.clamp((int) Math.floor(width + (center - CARD_HALF_WIDTH) * scale), 0, width);
        int y = Math.max(0, (int) Math.floor((CENTER_Y - CARD_HALF_HEIGHT) * scale));
        int bottom = (int) Math.ceil((CENTER_Y + CARD_HALF_HEIGHT) * scale);
        int right = Math.clamp((int) Math.ceil(width + (center + CARD_HALF_WIDTH) * scale), x, width);
        return new Bounds(x, y, right - x, bottom - y);
    }

    public static void render(GuiGraphics graphics, long age) {
        double scale = scale(graphics.guiWidth(), graphics.guiHeight());
        double centerX = centerX(age);
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate((float) (graphics.guiWidth() + (centerX - SCENE_WIDTH) * scale), (float) (CENTER_Y * scale));
            pose.scale((float) scale);
            texture(graphics, CARD, (float) -CARD_HALF_WIDTH, (float) -CARD_HALF_HEIGHT,
                (float) (2 * CARD_HALF_WIDTH), (float) (2 * CARD_HALF_HEIGHT), 664, 128);
            texture(graphics, BADGE, -267.4375f - 43, 1.1875f - 43, 86, 86, 86, 86);
            drawText(graphics, WARNING, -267.4375f, 0, 3.050782f, 0xFFFFFFFF);
            drawText(graphics, TITLE, -14.8125f, -32.996582f, 2, 0xFFFFFFFF);
            drawText(graphics, ACTION, -33.25f, 33.104980f, 2, 0xFFBEBEBE);
        } finally {
            pose.popMatrix();
        }
    }

    private static void texture(GuiGraphics graphics, Identifier texture, float x, float y,
                                float width, float height, int texWidth, int texHeight) {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y);
            pose.scale(width / texWidth, height / texHeight);
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0, 0, texWidth, texHeight, texWidth, texHeight);
        } finally {
            pose.popMatrix();
        }
    }

    private static void drawText(GuiGraphics graphics, Component text, float x, float y, float scale, int color) {
        var font = Minecraft.getInstance().font;
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(x - font.width(text) * scale / 2, y - font.lineHeight * scale / 2);
            pose.scale(scale);
            graphics.drawString(font, text, 0, 0, color, false);
        } finally {
            pose.popMatrix();
        }
    }

    private static Component defaultFont(net.minecraft.network.chat.MutableComponent text) {
        return text.withStyle(style -> style.withFont(FontDescription.DEFAULT));
    }

    private static double scale(int width, int height) {
        return Math.min(width / SCENE_WIDTH, height / SCENE_HEIGHT);
    }

    private static double centerX(long age) {
        double phase = Math.clamp((age / DURATION_MS - 0.010929) / (0.990437 - 0.010929), 0, 1);
        return FIRST_X + (FINAL_X - FIRST_X) * ease(phase) + PIVOT_X;
    }

    private static double ease(double x) {
        double low = 0;
        double high = 1;
        for (int step = 0; step < 20; step++) {
            double mid = (low + high) / 2;
            if (bezier(mid, 0.5733092, 0.12500003) < x) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return x == 0 || x == 1 ? x : bezier((low + high) / 2, 0, 0.89903843);
    }

    private static double bezier(double t, double a, double b) {
        double other = 1 - t;
        return 3 * other * other * t * a + 3 * other * t * t * b + t * t * t;
    }
}
