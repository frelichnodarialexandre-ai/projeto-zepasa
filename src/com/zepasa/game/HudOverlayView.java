package com.zepasa.game;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/**
 * Custom hardware-accelerated multi-touch HUD & ergonomic mobile touch controller.
 * - Left half: Floating virtual joystick + stealth/sprint lock buttons
 * - Right half: Smooth touch-drag camera look
 * - Ergonomic buttons: Agachar, Pular, Interagir (contextual), Largar/Arremessar (tap/hold),
 *   Lanterna, Contador Geiger, Rádio PTT, Pausa
 * - Visual feedback: Weight bar, Radiation + Filter bar, Noise bars (steps + mic),
 *   CO2 suffocation vignette, Frost/Poison/Damage vignettes, and Vintage CCTV Spectator overlay!
 */
public final class HudOverlayView extends View {
    public interface HudActionListener {
        void onPausePressed();
    }

    private final GameWorld world;
    private final GameSettings settings;
    private final GameRenderer renderer;
    private final HudActionListener listener;

    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTextBold = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Multi-touch pointer tracking
    private int joyPointerId = -1;
    private float joyOriginX, joyOriginY, joyCurX, joyCurY;
    private int lookPointerId = -1;
    private float lookLastX, lookLastY;
    private int pttPointerId = -1;
    private int dropPointerId = -1;
    private long dropDownTimeMs = 0L;

    // Ergonomic button hitboxes (computed dynamically on layout)
    private final RectF btnPause = new RectF();
    private final RectF btnStealth = new RectF();
    private final RectF btnSprint = new RectF();
    private final RectF btnCrouch = new RectF();
    private final RectF btnJump = new RectF();
    private final RectF btnInteract = new RectF();
    private final RectF btnDrop = new RectF();
    private final RectF btnFlashlight = new RectF();
    private final RectF btnGeiger = new RectF();
    private final RectF btnRadioPtt = new RectF();

    // Spectator CCTV camera switch hitboxes
    private final RectF btnCamPrev = new RectF();
    private final RectF btnCamNext = new RectF();

    private float dp = 1f;
    private int vw = 1280, vh = 720;

    public HudOverlayView(Context ctx, GameWorld world, GameSettings settings,
                          GameRenderer renderer, HudActionListener listener) {
        super(ctx);
        this.world = world;
        this.settings = settings;
        this.renderer = renderer;
        this.listener = listener;
        dp = ctx.getResources().getDisplayMetrics().density;

        pStroke.setStyle(Paint.Style.STROKE);
        pText.setColor(Color.WHITE);
        pText.setTextSize(12f * dp);
        pTextBold.setColor(Color.WHITE);
        pTextBold.setFakeBoldText(true);
        pTextBold.setTextSize(13f * dp);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        vw = Math.max(1, w);
        vh = Math.max(1, h);
        layoutButtons();
    }

    private void layoutButtons() {
        float m = 14f * dp;
        float b = 52f * dp;
        float bs = 44f * dp;

        // Top-right Pause button
        btnPause.set(vw - m - 48f * dp, m, vw - m, m + 36f * dp);

        // Left side: Stealth Walk / Sprint lock toggles (above joystick area)
        btnStealth.set(m, vh - m - 175f * dp, m + 76f * dp, vh - m - 140f * dp);
        btnSprint.set(m + 84f * dp, vh - m - 175f * dp, m + 160f * dp, vh - m - 140f * dp);

        // Left-bottom-center: Radio Push-to-Talk button (easy left/right thumb reach)
        btnRadioPtt.set(m, vh - m - 230f * dp, m + 112f * dp, vh - m - 186f * dp);

        // Right-bottom ergonomic arc: Jump, Crouch, Drop/Throw, Flashlight, Geiger
        float rx = vw - m;
        float by = vh - m;
        btnJump.set(rx - b, by - b, rx, by);
        btnCrouch.set(rx - b * 2.18f, by - b, rx - b * 1.18f, by);
        btnDrop.set(rx - b, by - b * 2.18f, rx, by - b * 1.18f);
        btnFlashlight.set(rx - b * 2.18f, by - b * 2.18f, rx - b * 1.18f, by - b * 1.18f);
        btnGeiger.set(rx - bs * 3.55f, by - bs, rx - bs * 2.55f, by);

        // Contextual Interact button (center-lower right, only shown when interactive target exists!)
        float iw = 230f * dp;
        float ih = 46f * dp;
        btnInteract.set(vw * 0.5f - iw * 0.5f, vh - m - ih - 24f * dp, vw * 0.5f + iw * 0.5f, vh - m - 24f * dp);

        // CCTV Spectator buttons
        btnCamPrev.set(vw * 0.5f - 170f * dp, vh - m - 48f * dp, vw * 0.5f - 20f * dp, vh - m);
        btnCamNext.set(vw * 0.5f + 20f * dp, vh - m - 48f * dp, vw * 0.5f + 170f * dp, vh - m);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!world.matchActive) return;
        GameWorld.PlayerState lp = world.localPlayer();

        // === 1. FULLSCREEN HAZARD VIGNETTES ===
        drawVignettes(c, lp);

        if (lp.status != GameWorld.STATUS_ALIVE) {
            drawSpectatorCctvHud(c, lp);
            return;
        }

        // === 2. CENTER RETICLE ===
        float cx = vw * 0.5f, cy = vh * 0.5f;
        pFill.setColor(world.contextKind > 0 ? Color.argb(230, 255, 215, 70) : Color.argb(175, 235, 235, 235));
        c.drawCircle(cx, cy, (world.contextKind > 0 ? 4.2f : 2.5f) * dp, pFill);

        // === 3. TOP-LEFT COMPACT STATUS BARS (Sector, HP, Weight, Radiation, Filters, Noise) ===
        drawTopLeftHud(c, lp);

        // === 4. TOP-CENTER ALERT BANNER ===
        if (world.statusBannerTimer > 0f && world.statusBanner != null && !world.statusBanner.isEmpty()) {
            drawBanner(c, world.statusBanner);
        }

        // === 5. TOP-RIGHT BODYCAM REC, HEARTBEAT BPM, FPS & PAUSE BUTTON ===
        drawButton(c, btnPause, "II", false, Color.argb(145, 28, 32, 30));
        pText.setColor(Color.argb(200, 185, 210, 185));
        pText.setTextAlign(Paint.Align.RIGHT);
        pText.setTextSize(10.5f * dp);
        c.drawText(renderer.displayedFps + " FPS", btnPause.left - 8f * dp, btnPause.centerY() + 4f * dp, pText);

        // Bodycam live REC indicator + elapsed horror clock
        int totalSec = (int) world.worldTime;
        int mm = (14 + totalSec / 60) % 60;
        int ss = totalSec % 60;
        boolean blinkOn = ((int) (world.worldTime * 2.0f) % 2) == 0;
        float recRight = btnPause.left - 8f * dp;
        float recY = btnPause.bottom + 14f * dp;
        pTextBold.setTextAlign(Paint.Align.RIGHT);
        pTextBold.setTextSize(10.2f * dp);
        pTextBold.setColor(Color.argb(220, 225, 232, 224));
        String recLabel = String.format("REC 02:%02d:%02d // ZEPASA CAM", mm, ss);
        c.drawText(recLabel, recRight, recY, pTextBold);
        if (blinkOn) {
            float dotX = recRight - pTextBold.measureText(recLabel) - 7f * dp;
            pFill.setColor(Color.rgb(235, 38, 32));
            c.drawCircle(dotX, recY - 3.5f * dp, 3.6f * dp, pFill);
        }

        // Pulsing Heartbeat BPM indicator (turns crimson during panic/pursuit!)
        int bpm = Math.round(world.heartBpm);
        float pulse = 1.0f + 0.14f * (float) Math.max(0.0, Math.sin(world.worldTime * (bpm / 60f) * Math.PI * 2.0));
        pTextBold.setTextSize(10.8f * dp * pulse);
        pTextBold.setColor(bpm >= 120 ? Color.rgb(245, 58, 48)
                : (bpm >= 92 ? Color.rgb(240, 175, 65) : Color.rgb(155, 220, 165)));
        c.drawText("♥ " + bpm + " BPM", recRight, recY + 15f * dp, pTextBold);
        pTextBold.setTextAlign(Paint.Align.LEFT);
        pText.setTextAlign(Paint.Align.LEFT);

        // === 6. FLOATING VIRTUAL JOYSTICK ===
        if (joyPointerId != -1) {
            float rOuter = 54f * dp;
            float rKnob = 22f * dp;
            pFill.setColor(Color.argb(55, 220, 225, 220));
            c.drawCircle(joyOriginX, joyOriginY, rOuter, pFill);
            pStroke.setColor(Color.argb(150, 210, 220, 200));
            pStroke.setStrokeWidth(2f * dp);
            c.drawCircle(joyOriginX, joyOriginY, rOuter, pStroke);

            float dx = joyCurX - joyOriginX;
            float dy = joyCurY - joyOriginY;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            if (dist > rOuter) {
                dx = dx / dist * rOuter;
                dy = dy / dist * rOuter;
            }
            pFill.setColor(Color.argb(175, 235, 220, 150));
            c.drawCircle(joyOriginX + dx, joyOriginY + dy, rKnob, pFill);
        } else {
            // Subtle hint ring on bottom-left
            pStroke.setColor(Color.argb(65, 200, 210, 200));
            pStroke.setStrokeWidth(1.5f * dp);
            c.drawCircle(90f * dp, vh - 80f * dp, 40f * dp, pStroke);
            pText.setColor(Color.argb(110, 220, 220, 220));
            pText.setTextAlign(Paint.Align.CENTER);
            pText.setTextSize(10f * dp);
            c.drawText(Lang.t("hud_move"), 90f * dp, vh - 76f * dp, pText);
            pText.setTextAlign(Paint.Align.LEFT);
        }

        // === 7. ERGONOMIC CONTROL BUTTONS ===
        drawButton(c, btnStealth, world.inputStealthLock ? Lang.t("hud_slow_on") : Lang.t("hud_slow"), world.inputStealthLock, Color.argb(135, 34, 48, 38));
        drawButton(c, btnSprint, world.inputSprintLock ? Lang.t("hud_run_on") : Lang.t("hud_run"), world.inputSprintLock, Color.argb(135, 58, 44, 28));
        drawButton(c, btnRadioPtt, lp.radioPtt ? Lang.t("hud_radio_on") : Lang.t("hud_radio"), lp.radioPtt, Color.argb(145, 42, 56, 72));

        drawButton(c, btnJump, Lang.t("hud_jump"), false, Color.argb(135, 34, 38, 36));
        drawButton(c, btnCrouch, lp.crouching ? Lang.t("hud_crouch_on") : Lang.t("hud_crouch"), lp.crouching, Color.argb(135, 34, 38, 36));
        drawButton(c, btnDrop, Lang.t("hud_drop"), dropPointerId != -1, Color.argb(135, 62, 42, 34));
        drawButton(c, btnFlashlight, lp.flashlightOn ? Lang.t("hud_light_on") : Lang.t("hud_light"), lp.flashlightOn, Color.argb(135, 62, 58, 28));
        if (lp.hasGeiger) {
            drawButton(c, btnGeiger, lp.geigerOn ? Lang.t("hud_geiger_on") : Lang.t("hud_geiger_off"), lp.geigerOn, Color.argb(145, 80, 68, 22));
        }

        // Contextual Interact Button — ONLY visible when an interactive object is in front of player!
        if (world.contextKind > 0 && world.contextPrompt != null && !world.contextPrompt.isEmpty()) {
            drawButton(c, btnInteract, world.contextPrompt, true, Color.argb(195, 168, 126, 26));
        }
    }

    private void drawVignettes(Canvas c, GameWorld.PlayerState lp) {
        // CO2 silent suffocation progressive dark vignette!
        if (lp.co2Level > 3f) {
            float t = Math3D.clamp(lp.co2Level / 100f, 0f, 1f);
            int alpha = (int) (t * 230);
            RadialGradient rg = new RadialGradient(
                    vw * 0.5f, vh * 0.5f, Math.max(vw, vh) * (0.72f - t * 0.35f),
                    Color.argb((int) (alpha * 0.25f), 8, 10, 12),
                    Color.argb(alpha, 2, 4, 6),
                    Shader.TileMode.CLAMP);
            pFill.setShader(rg);
            c.drawRect(0, 0, vw, vh, pFill);
            pFill.setShader(null);

            pTextBold.setColor(Color.argb(230, 235, 220, 170));
            pTextBold.setTextAlign(Paint.Align.CENTER);
            pTextBold.setTextSize(14f * dp);
            c.drawText(Lang.f("hud_co2_warn", Math.round(lp.co2Level)), vw * 0.5f, vh * 0.24f, pTextBold);
            pTextBold.setTextAlign(Paint.Align.LEFT);
        }

        // N2 Liquid Nitrogen cold frost border
        if (lp.coldTimer > 0.05f) {
            int a = (int) (Math3D.clamp(lp.coldTimer, 0f, 1f) * 110);
            pStroke.setColor(Color.argb(a, 150, 220, 255));
            pStroke.setStrokeWidth(22f * dp);
            c.drawRect(0, 0, vw, vh, pStroke);
        }

        // Snake poison green tint
        if (lp.poisonTimer > 0.05f) {
            int a = (int) (Math3D.clamp(lp.poisonTimer / 4f, 0f, 1f) * 95);
            pStroke.setColor(Color.argb(a, 85, 210, 65));
            pStroke.setStrokeWidth(18f * dp);
            c.drawRect(0, 0, vw, vh, pStroke);
        }

        // Damage flash red
        if (lp.damageFlash > 0.05f) {
            int a = (int) (lp.damageFlash * 125);
            pFill.setColor(Color.argb(a, 210, 28, 22));
            c.drawRect(0, 0, vw, vh, pFill);
        }

        // Sinking in Água-Cimento grey overlay
        if (lp.sinkDepth > 0.05f) {
            int a = (int) (Math3D.clamp(lp.sinkDepth / 1.35f, 0f, 1f) * 235);
            pFill.setColor(Color.argb(a, 78, 82, 80));
            c.drawRect(0, 0, vw, vh, pFill);
        }
    }

    private void drawTopLeftHud(Canvas c, GameWorld.PlayerState lp) {
        float x = 12f * dp;
        float y = 10f * dp;
        float panelW = 240f * dp;
        float panelH = 128f * dp;

        pFill.setColor(Color.argb(156, 12, 16, 15));
        c.drawRoundRect(x, y, x + panelW, y + panelH, 8f * dp, 8f * dp, pFill);
        pStroke.setColor(Color.argb(125, 140, 148, 130));
        pStroke.setStrokeWidth(1.2f * dp);
        c.drawRoundRect(x, y, x + panelW, y + panelH, 8f * dp, 8f * dp, pStroke);

        // Sector badge
        int sec = lp.getSector();
        pTextBold.setTextSize(11.5f * dp);
        pTextBold.setColor(sec == FactoryMap.SECTOR_SUBSOIL ? Color.rgb(155, 225, 105)
                : (sec == FactoryMap.SECTOR_UPPER ? Color.rgb(150, 205, 240) : Color.rgb(235, 210, 135)));
        c.drawText(FactoryMap.sectorName(sec), x + 8f * dp, y + 16f * dp, pTextBold);

        // Health bar
        drawMiniBar(c, x + 8f * dp, y + 23f * dp, 106f * dp, 9f * dp, lp.health / 100f,
                Color.rgb(195, 58, 52), Lang.f("hud_hp", Math.round(lp.health)));
        // Backpack weight bar (warns when heavy over fragile floors!)
        float weightFrac = Math3D.clamp(lp.totalWeightKg / 24f, 0f, 1f);
        int wCol = weightFrac > 0.65f ? Color.rgb(235, 115, 42) : Color.rgb(205, 178, 84);
        drawMiniBar(c, x + 122f * dp, y + 23f * dp, 108f * dp, 9f * dp, weightFrac,
                wCol, Lang.f("hud_weight", lp.totalWeightKg));

        // Radiation bar
        drawMiniBar(c, x + 8f * dp, y + 46f * dp, 106f * dp, 9f * dp, lp.radiation / 100f,
                Color.rgb(152, 222, 54), Lang.f("hud_rad", Math.round(lp.radiation)));
        // Mask Filter bar
        drawMiniBar(c, x + 122f * dp, y + 46f * dp, 108f * dp, 9f * dp, lp.filterDurability / 100f,
                Color.rgb(88, 178, 220), Lang.f("hud_filter", lp.filterCount));

        // Discrete Noise Level meter (6 bars reacting to footsteps + live mic!)
        pText.setTextSize(9.5f * dp);
        pText.setColor(Color.rgb(205, 210, 200));
        String micTag = world.voice.isMicActive() ? Lang.t("hud_noise_mic_on") : Lang.t("hud_noise_mic_off");
        c.drawText(micTag, x + 8f * dp, y + 73f * dp, pText);
        int litBars = Math.round(lp.noiseLevel * 6f);
        for (int i = 0; i < 6; i++) {
            float bx = x + 126f * dp + i * 16f * dp;
            pFill.setColor(i < litBars
                    ? (i >= 4 ? Color.rgb(235, 65, 45) : Color.rgb(235, 195, 65))
                    : Color.argb(75, 120, 125, 120));
            c.drawRect(bx, y + 64f * dp, bx + 11f * dp, y + 74f * dp, pFill);
        }

        // Held item & backpack summary
        LootItem held = lp.heldItemId >= 0 ? world.findLoot(lp.heldItemId) : null;
        String itemText;
        if (held != null) {
            itemText = Lang.f("hud_hand_item", held.getDisplayName(), held.currentValue)
                    + (held.helperId >= 0 ? Lang.t("hud_dual_tag") : "");
        } else {
            itemText = Lang.f("hud_hand_empty", lp.backpackIds.size());
        }
        pText.setColor(Color.rgb(245, 232, 168));
        pText.setTextSize(9.8f * dp);
        c.drawText(itemText, x + 8f * dp, y + 91f * dp, pText);

        // Lore progress + vault radar hint
        int loreN = 0;
        for (boolean b : world.loreUnlocked) if (b) loreN++;
        pText.setColor(Color.rgb(148, 212, 165));
        c.drawText(Lang.f("hud_files", loreN, LoreDatabase.ENTRIES.length)
                + (world.vaultMapRevealed ? Lang.t("hud_vaults_marked") : ""), x + 8f * dp, y + 105f * dp, pText);

        // Randomized procedural map profile badge (size / floors / resources)
        pText.setColor(Color.rgb(172, 198, 214));
        pText.setTextSize(8.6f * dp);
        c.drawText(world.map.getProfileSummary(), x + 8f * dp, y + 120f * dp, pText);
    }

    private void drawMiniBar(Canvas c, float x, float y, float w, float h, float frac, int col, String label) {
        pFill.setColor(Color.argb(120, 42, 46, 44));
        c.drawRect(x, y, x + w, y + h, pFill);
        pFill.setColor(col);
        c.drawRect(x, y, x + w * Math3D.clamp(frac, 0f, 1f), y + h, pFill);
        pText.setColor(Color.WHITE);
        pText.setTextSize(9.2f * dp);
        c.drawText(label, x, y + h + 10f * dp, pText);
    }

    private void drawBanner(Canvas c, String text) {
        pTextBold.setTextSize(12.5f * dp);
        float tw = pTextBold.measureText(text) + 28f * dp;
        float bx = (vw - tw) * 0.5f;
        float by = 12f * dp;
        pFill.setColor(Color.argb(195, 22, 18, 14));
        c.drawRoundRect(bx, by, bx + tw, by + 30f * dp, 6f * dp, 6f * dp, pFill);
        pStroke.setColor(Color.rgb(218, 168, 48));
        pStroke.setStrokeWidth(1.5f * dp);
        c.drawRoundRect(bx, by, bx + tw, by + 30f * dp, 6f * dp, 6f * dp, pStroke);
        pTextBold.setColor(Color.rgb(252, 232, 175));
        pTextBold.setTextAlign(Paint.Align.CENTER);
        c.drawText(text, vw * 0.5f, by + 19.5f * dp, pTextBold);
        pTextBold.setTextAlign(Paint.Align.LEFT);
    }

    private void drawSpectatorCctvHud(Canvas c, GameWorld.PlayerState lp) {
        // Vintage green/grey CRT scanlines
        pFill.setColor(Color.argb(38, 16, 42, 22));
        c.drawRect(0, 0, vw, vh, pFill);
        pFill.setColor(Color.argb(28, 0, 0, 0));
        for (float sy = 0; sy < vh; sy += 4f * dp) {
            c.drawRect(0, sy, vw, sy + 1.5f * dp, pFill);
        }

        FactoryMap.SecurityCamera cam = world.map.cctvCameras.get(lp.spectatorCamIndex % world.map.cctvCameras.size());
        pFill.setColor(Color.argb(170, 10, 18, 12));
        c.drawRect(14f * dp, 12f * dp, 410f * dp, 68f * dp, pFill);
        pTextBold.setColor(Color.rgb(120, 245, 138));
        pTextBold.setTextSize(13f * dp);
        c.drawText(Lang.f("hud_cctv_prefix", Lang.t(cam.label)), 22f * dp, 32f * dp, pTextBold);
        pText.setColor(Color.rgb(225, 195, 125));
        pText.setTextSize(11f * dp);
        String reason = lp.status == GameWorld.STATUS_ARRESTED ? Lang.t("hud_spectator_arrested") : Lang.t("hud_spectator_eliminated");
        c.drawText(Lang.f("hud_spectator_sub", reason), 22f * dp, 54f * dp, pText);

        drawButton(c, btnPause, "II", false, Color.argb(165, 22, 32, 24));
        drawButton(c, btnCamPrev, Lang.t("hud_cam_prev"), false, Color.argb(175, 22, 42, 26));
        drawButton(c, btnCamNext, Lang.t("hud_cam_next"), false, Color.argb(175, 22, 42, 26));
        drawButton(c, btnRadioPtt, lp.radioPtt ? Lang.t("hud_radio_on") : Lang.t("hud_radio_static"), lp.radioPtt, Color.argb(175, 42, 56, 72));
    }

    private void drawButton(Canvas c, RectF r, String label, boolean active, int bgColor) {
        pFill.setColor(active ? Color.argb(205, 198, 152, 40) : bgColor);
        c.drawRoundRect(r, 10f * dp, 10f * dp, pFill);
        pStroke.setColor(active ? Color.rgb(255, 232, 130) : Color.argb(165, 195, 200, 190));
        pStroke.setStrokeWidth((active ? 2.2f : 1.3f) * dp);
        c.drawRoundRect(r, 10f * dp, 10f * dp, pStroke);

        pTextBold.setColor(active ? Color.rgb(18, 16, 12) : Color.WHITE);
        pTextBold.setTextAlign(Paint.Align.CENTER);
        String[] lines = label.split("\n");
        float textSz = (lines.length > 1 ? 10.0f : (label.length() > 14 ? 11.2f : 11.8f)) * dp;
        pTextBold.setTextSize(textSz);
        if (lines.length == 1) {
            c.drawText(lines[0], r.centerX(), r.centerY() + textSz * 0.35f, pTextBold);
        } else {
            c.drawText(lines[0], r.centerX(), r.centerY() - 2f * dp, pTextBold);
            c.drawText(lines[1], r.centerX(), r.centerY() + textSz * 1.05f, pTextBold);
        }
        pTextBold.setTextAlign(Paint.Align.LEFT);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (!world.matchActive) return false;
        GameWorld.PlayerState lp = world.localPlayer();
        int action = ev.getActionMasked();
        int idx = ev.getActionIndex();
        int pid = ev.getPointerId(idx);
        float tx = ev.getX(idx);
        float ty = ev.getY(idx);

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            if (btnPause.contains(tx, ty)) {
                if (listener != null) listener.onPausePressed();
                return true;
            }
            if (btnRadioPtt.contains(tx, ty)) {
                pttPointerId = pid;
                world.actionSetRadioPtt(true);
                invalidate();
                return true;
            }

            if (lp.status != GameWorld.STATUS_ALIVE) {
                if (btnCamPrev.contains(tx, ty)) world.actionCycleSpectatorCamera(-1);
                else if (btnCamNext.contains(tx, ty)) world.actionCycleSpectatorCamera(1);
                invalidate();
                return true;
            }

            // Contextual interact button
            if (world.contextKind > 0 && btnInteract.contains(tx, ty)) {
                world.actionInteract();
                invalidate();
                return true;
            }
            if (btnStealth.contains(tx, ty)) {
                world.inputStealthLock = !world.inputStealthLock;
                if (world.inputStealthLock) world.inputSprintLock = false;
                invalidate();
                return true;
            }
            if (btnSprint.contains(tx, ty)) {
                world.inputSprintLock = !world.inputSprintLock;
                if (world.inputSprintLock) world.inputStealthLock = false;
                invalidate();
                return true;
            }
            if (btnJump.contains(tx, ty)) {
                world.actionJump();
                return true;
            }
            if (btnCrouch.contains(tx, ty)) {
                world.actionToggleCrouch();
                invalidate();
                return true;
            }
            if (btnFlashlight.contains(tx, ty)) {
                world.actionToggleFlashlight();
                invalidate();
                return true;
            }
            if (lp.hasGeiger && btnGeiger.contains(tx, ty)) {
                world.actionToggleGeiger();
                invalidate();
                return true;
            }
            if (btnDrop.contains(tx, ty)) {
                dropPointerId = pid;
                dropDownTimeMs = System.currentTimeMillis();
                invalidate();
                return true;
            }

            // Left half -> Floating Virtual Joystick
            if (tx < vw * 0.45f && joyPointerId == -1) {
                joyPointerId = pid;
                joyOriginX = tx;
                joyOriginY = ty;
                joyCurX = tx;
                joyCurY = ty;
                invalidate();
                return true;
            }

            // Right half -> Camera drag look
            if (tx >= vw * 0.45f && lookPointerId == -1) {
                lookPointerId = pid;
                lookLastX = tx;
                lookLastY = ty;
                return true;
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < ev.getPointerCount(); i++) {
                int id = ev.getPointerId(i);
                float x = ev.getX(i);
                float y = ev.getY(i);
                if (id == joyPointerId) {
                    joyCurX = x;
                    joyCurY = y;
                    float maxR = 54f * dp;
                    float dx = (joyCurX - joyOriginX) / maxR;
                    float dy = (joyOriginY - joyCurY) / maxR; // screen up = forward (+Y)
                    world.inputMoveX = Math3D.clamp(dx, -1f, 1f);
                    world.inputMoveY = Math3D.clamp(dy, -1f, 1f);
                } else if (id == lookPointerId && lp.status == GameWorld.STATUS_ALIVE) {
                    float dx = x - lookLastX;
                    float dy = y - lookLastY;
                    lookLastX = x;
                    lookLastY = y;
                    float sens = 0.20f * settings.touchSensitivity;
                    lp.yawDeg -= dx * sens;
                    lp.pitchDeg = Math3D.clamp(lp.pitchDeg - dy * sens, -78f, 78f);
                }
            }
            invalidate();
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL) {
            if (pid == joyPointerId) {
                joyPointerId = -1;
                world.inputMoveX = 0f;
                world.inputMoveY = 0f;
            }
            if (pid == lookPointerId) {
                lookPointerId = -1;
            }
            if (pid == pttPointerId) {
                pttPointerId = -1;
                world.actionSetRadioPtt(false);
            }
            if (pid == dropPointerId) {
                long heldMs = System.currentTimeMillis() - dropDownTimeMs;
                dropPointerId = -1;
                // Quick tap = drop; Hold >= 300ms = THROW item forward (great for fragile slabs!)
                world.actionDropOrThrow(heldMs >= 300L);
            }
            invalidate();
            return true;
        }
        return true;
    }
}
