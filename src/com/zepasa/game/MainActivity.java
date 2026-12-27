package com.zepasa.game;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Main Activity hosting OpenGL ES 3.0 GLSurfaceView, HudOverlayView, and all PT-BR menus:
 * - Main Menu ("Jogar Solo", "Criar Sala (Host Wi-Fi/Rede)", "Entrar por IP/Código", "Vídeo e Controles")
 * - Video & Mobile Controls Settings (50%/75%/100% scale, Muito Baixo/Baixo/Médio, 30/60 FPS, Sensitivity, Mic)
 * - Retro CRT Computer Terminal Lore Reader
 * - Pause Menu
 * - Post-Match 3-Pillar Summary (DINHEIRO, FAMA, HISTÓRIA + Maior Desastre da Rodada)
 */
public final class MainActivity extends Activity
        implements GameWorld.WorldEventCallback, HudOverlayView.HudActionListener, NetworkManager.LobbyListener {

    private static final int REQ_RECORD_AUDIO = 101;

    private GameSettings settings;
    private FactoryMap map;
    private AudioEngine audio;
    private VoiceManager voice;
    private GameWorld world;
    private NetworkManager network;

    private GLSurfaceView glView;
    private GameRenderer renderer;
    private HudOverlayView hudView;
    private FrameLayout rootLayout;
    private FrameLayout modalContainer;

    private TextView lobbyStatusTv;
    private long lastHudRefreshMs = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUi();

        settings = new GameSettings();
        settings.load(this);
        Lang.init(this, settings.languageCode);
        settings.languageCode = Lang.getCode();

        map = new FactoryMap();
        audio = new AudioEngine();
        audio.loadAll(getAssets());

        voice = new VoiceManager();
        voice.setMicEnabled(settings.micEnabled);

        world = new GameWorld(map, audio, voice, settings);
        world.setCallback(this);

        network = new NetworkManager(world, audio);
        network.setLobbyListener(this);
        world.setNetwork(network);
        voice.setListener(network);

        // OpenGL ES 3.0 Surface
        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(3);
        glView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        renderer = new GameRenderer(this, world, settings);
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        hudView = new HudOverlayView(this, world, settings, renderer, this);
        renderer.setOnFrameCallback(() -> {
            long now = System.currentTimeMillis();
            if (now - lastHudRefreshMs >= 45L) { // ~22 Hz HUD repaint keeps CPU super light
                lastHudRefreshMs = now;
                hudView.postInvalidate();
            }
        });

        rootLayout = new FrameLayout(this);
        rootLayout.addView(glView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        rootLayout.addView(hudView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        modalContainer = new FrameLayout(this);
        rootLayout.addView(modalContainer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(rootLayout);

        checkMicPermission();
        showMainMenu();
    }

    private void checkMicPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            voice.setMicPermitted(true);
        } else {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_RECORD_AUDIO) {
            boolean ok = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            voice.setMicPermitted(ok);
            if (ok && settings.micEnabled) {
                voice.start();
            } else {
                Toast.makeText(this, Lang.t("toast_no_mic"), Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        glView.onResume();
        audio.start();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            voice.setMicPermitted(true);
            if (settings.micEnabled) voice.start();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        glView.onPause();
        voice.stop();
        audio.stop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        network.stop();
        voice.stop();
        audio.stop();
    }

    private void hideSystemUi() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable boxBg(int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(10));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private Button makeMenuBtn(String text, int fillColor, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setTextSize(14f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(boxBg(fillColor, Color.rgb(185, 162, 96)));
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        b.setOnClickListener(onClick);
        return b;
    }

    private LinearLayout makeModalCard(int maxWidthDp) {
        modalContainer.removeAllViews();
        modalContainer.setVisibility(View.VISIBLE);
        modalContainer.setBackgroundColor(Color.argb(175, 8, 10, 9));

        ScrollView sv = new ScrollView(this);
        FrameLayout.LayoutParams svp = new FrameLayout.LayoutParams(
                dp(maxWidthDp), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        svp.topMargin = dp(12);
        svp.bottomMargin = dp(12);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        card.setBackground(boxBg(Color.argb(242, 18, 22, 20), Color.rgb(198, 152, 42)));
        sv.addView(card);
        modalContainer.addView(sv, svp);
        return card;
    }

    private void closeModal() {
        modalContainer.removeAllViews();
        modalContainer.setVisibility(View.GONE);
        hideSystemUi();
    }

    private void showMainMenu() {
        network.stop();
        world.matchActive = false;
        LinearLayout card = makeModalCard(440);

        TextView title = new TextView(this);
        title.setText(Lang.t("app_title"));
        title.setTextColor(Color.rgb(240, 212, 128));
        title.setTextSize(26f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText(Lang.t("motto"));
        sub.setTextColor(Color.rgb(168, 210, 150));
        sub.setTextSize(13.5f);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(2), 0, dp(10));
        card.addView(sub);

        card.addView(makeMenuBtn(Lang.t("btn_play_solo"), Color.rgb(42, 86, 48), v -> {
            closeModal();
            world.resetMatch(false, true, 0);
        }));

        card.addView(makeMenuBtn(Lang.t("btn_host_room"), Color.rgb(46, 68, 96), v -> {
            showHostLobby();
        }));

        card.addView(makeMenuBtn(Lang.t("btn_join_room"), Color.rgb(74, 58, 42), v -> {
            showJoinDialog();
        }));

        card.addView(makeMenuBtn(Lang.f("btn_dossier", settings.getUnlockedLoreCount(), LoreDatabase.ENTRIES.length),
                Color.rgb(34, 72, 54), v -> {
            showDossierMenu(false);
        }));

        card.addView(makeMenuBtn(Lang.t("btn_settings"), Color.rgb(48, 52, 50), v -> {
            showSettingsMenu(false);
        }));

        card.addView(makeMenuBtn(Lang.f("btn_language", Lang.getCurrentLabel()), Color.rgb(58, 48, 76), v -> {
            showLanguageMenu(false, false);
        }));
    }

    private void showDossierMenu(boolean fromPause) {
        LinearLayout card = makeModalCard(500);
        card.setBackground(boxBg(Color.argb(248, 10, 18, 14), Color.rgb(198, 158, 56)));

        TextView h = new TextView(this);
        h.setText(Lang.t("dossier_title"));
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(17.5f);
        h.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        h.setGravity(Gravity.CENTER);
        card.addView(h);

        TextView ph = new TextView(this);
        ph.setText("\n" + Lang.t("dossier_prologue_hdr"));
        ph.setTextColor(Color.rgb(112, 232, 145));
        ph.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        ph.setTextSize(12.5f);
        card.addView(ph);

        TextView pb = new TextView(this);
        pb.setText("\n" + Lang.t("dossier_prologue_body"));
        pb.setTextColor(Color.rgb(218, 228, 218));
        pb.setTextSize(12.4f);
        card.addView(pb);

        int unlockedCount = settings.getUnlockedLoreCount();
        TextView fh = new TextView(this);
        fh.setText(Lang.f("dossier_files_hdr", unlockedCount, LoreDatabase.ENTRIES.length));
        fh.setTextColor(Color.rgb(235, 205, 118));
        fh.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        fh.setTextSize(12.5f);
        fh.setPadding(0, dp(4), 0, dp(4));
        card.addView(fh);

        for (LoreDatabase.LoreEntry entry : LoreDatabase.ENTRIES) {
            boolean unlocked = settings.isLoreUnlocked(entry.id) || world.loreUnlocked[entry.id];
            if (unlocked) {
                card.addView(makeMenuBtn(Lang.f("dossier_read_btn", entry.code, entry.getTitle()),
                        Color.rgb(24, 68, 44), v -> openLoreReaderModal(entry, false, true, fromPause)));
            } else {
                TextView lockedTv = new TextView(this);
                lockedTv.setText(Lang.f("dossier_locked", entry.code));
                lockedTv.setTextColor(Color.rgb(142, 148, 140));
                lockedTv.setTypeface(Typeface.MONOSPACE);
                lockedTv.setTextSize(11.5f);
                lockedTv.setPadding(dp(8), dp(6), dp(8), dp(6));
                card.addView(lockedTv);
            }
        }

        card.addView(makeMenuBtn(Lang.t("dossier_close"), Color.rgb(74, 46, 40), v -> {
            if (fromPause) showPauseMenu();
            else showMainMenu();
        }));
    }

    private void showLanguageMenu(boolean returnToSettings, boolean fromPause) {
        LinearLayout card = makeModalCard(430);
        TextView h = new TextView(this);
        h.setText(Lang.t("choose_lang_title"));
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(17f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setGravity(Gravity.CENTER);
        card.addView(h);

        for (int i = 0; i < Lang.SUPPORTED_CODES.length; i++) {
            final String code = Lang.SUPPORTED_CODES[i];
            final String label = Lang.SUPPORTED_LABELS[i];
            boolean selected = code.equals(Lang.getCode());
            int bg = selected ? Color.rgb(42, 96, 52) : Color.rgb(44, 50, 56);
            card.addView(makeMenuBtn(selected ? ("✓ " + label) : label, bg, v -> {
                Lang.setLanguage(code);
                settings.languageCode = code;
                settings.save(this);
                hudView.postInvalidate();
                if (returnToSettings) showSettingsMenu(fromPause);
                else showMainMenu();
            }));
        }

        card.addView(makeMenuBtn(Lang.t("btn_back"), Color.rgb(76, 44, 40), v -> {
            if (returnToSettings) showSettingsMenu(fromPause);
            else showMainMenu();
        }));
    }

    private void showHostLobby() {
        world.resetMatch(true, true, 0);
        world.matchActive = false; // Wait in lobby until host taps start
        boolean ok = network.startHost();
        if (!ok) {
            showMainMenu();
            return;
        }
        String ip = NetworkManager.getLocalIpv4();
        String code = NetworkManager.encodeRoomCode(ip);

        LinearLayout card = makeModalCard(440);
        TextView h = new TextView(this);
        h.setText(Lang.t("host_title"));
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(17f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(h);

        TextView info = new TextView(this);
        info.setText(Lang.f("host_info", ip, code, NetworkManager.GAME_PORT, world.map.getProfileSummary()));
        info.setTextColor(Color.rgb(215, 225, 215));
        info.setTextSize(13f);
        card.addView(info);

        lobbyStatusTv = new TextView(this);
        lobbyStatusTv.setText(Lang.f("host_players", 1, settings.playerName));
        lobbyStatusTv.setTextColor(Color.rgb(125, 232, 140));
        lobbyStatusTv.setTextSize(14f);
        lobbyStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(lobbyStatusTv);

        card.addView(makeMenuBtn(Lang.t("btn_start_raid"), Color.rgb(42, 92, 48), v -> {
            world.matchActive = true;
            closeModal();
        }));

        card.addView(makeMenuBtn(Lang.t("btn_cancel_back"), Color.rgb(88, 38, 36), v -> showMainMenu()));
    }

    private void showJoinDialog() {
        LinearLayout card = makeModalCard(420);
        TextView h = new TextView(this);
        h.setText(Lang.t("join_title"));
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(17f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(h);

        EditText et = new EditText(this);
        et.setHint(Lang.t("join_hint"));
        et.setHintTextColor(Color.GRAY);
        et.setTextColor(Color.WHITE);
        et.setBackground(boxBg(Color.rgb(30, 36, 34), Color.rgb(130, 140, 130)));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.topMargin = dp(10);
        card.addView(et, elp);

        lobbyStatusTv = new TextView(this);
        lobbyStatusTv.setText(Lang.t("join_prompt"));
        lobbyStatusTv.setTextColor(Color.rgb(190, 200, 190));
        lobbyStatusTv.setPadding(0, dp(8), 0, dp(4));
        card.addView(lobbyStatusTv);

        card.addView(makeMenuBtn(Lang.t("btn_connect"), Color.rgb(42, 86, 98), v -> {
            String raw = et.getText().toString().trim();
            if (raw.isEmpty()) {
                lobbyStatusTv.setText(Lang.t("join_invalid"));
                return;
            }
            lobbyStatusTv.setText(Lang.f("join_connecting", NetworkManager.decodeAddressOrCode(raw)));
            world.resetMatch(true, false, 1);
            world.matchActive = false;
            network.connectToHost(raw, settings.playerName);
        }));

        card.addView(makeMenuBtn(Lang.t("btn_back"), Color.rgb(65, 55, 50), v -> showMainMenu()));
    }

    private void showSettingsMenu(boolean fromPause) {
        LinearLayout card = makeModalCard(450);

        TextView h = new TextView(this);
        h.setText(Lang.t("settings_title"));
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(16f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(h);

        // Language Selector right inside Settings (works mid-match too!)
        card.addView(makeMenuBtn(Lang.f("btn_language", Lang.getCurrentLabel()),
                Color.rgb(58, 48, 76), v -> showLanguageMenu(true, fromPause)));

        // Player name
        TextView nmLbl = new TextView(this);
        nmLbl.setText(Lang.t("settings_player_name"));
        nmLbl.setTextColor(Color.LTGRAY);
        card.addView(nmLbl);
        EditText etName = new EditText(this);
        etName.setText(settings.playerName);
        etName.setTextColor(Color.WHITE);
        etName.setBackground(boxBg(Color.rgb(30, 36, 34), Color.GRAY));
        etName.setPadding(dp(10), dp(6), dp(10), dp(6));
        card.addView(etName);

        // Resolution Scale 50% / 75% / 100%
        Button btnRes = makeMenuBtn(Lang.f("settings_res_scale", Math.round(settings.resolutionScale * 100)),
                Color.rgb(44, 56, 66), null);
        btnRes.setOnClickListener(v -> {
            if (settings.resolutionScale < 0.6f) settings.resolutionScale = 0.75f;
            else if (settings.resolutionScale < 0.9f) settings.resolutionScale = 1.0f;
            else settings.resolutionScale = 0.50f;
            btnRes.setText(Lang.f("settings_res_scale", Math.round(settings.resolutionScale * 100)));
        });
        card.addView(btnRes);

        // Quality: Very Low / Low / Medium
        Button btnQual = makeMenuBtn(Lang.f("settings_quality", settings.getQualityLabel()),
                Color.rgb(44, 56, 66), null);
        btnQual.setOnClickListener(v -> {
            settings.qualityPreset = (settings.qualityPreset + 1) % 3;
            btnQual.setText(Lang.f("settings_quality", settings.getQualityLabel()));
        });
        card.addView(btnQual);

        // FPS Lock: 30 / 60 FPS
        Button btnFps = makeMenuBtn(Lang.f("settings_fps", settings.targetFps),
                Color.rgb(44, 56, 66), null);
        btnFps.setOnClickListener(v -> {
            settings.targetFps = (settings.targetFps == 60) ? 30 : 60;
            btnFps.setText(Lang.f("settings_fps", settings.targetFps));
        });
        card.addView(btnFps);

        // Microphone Voice Proximity toggle
        Button btnMic = makeMenuBtn(Lang.f("settings_mic", Lang.t(settings.micEnabled ? "state_on" : "state_off")),
                Color.rgb(52, 62, 48), null);
        btnMic.setOnClickListener(v -> {
            settings.micEnabled = !settings.micEnabled;
            voice.setMicEnabled(settings.micEnabled);
            if (settings.micEnabled) checkMicPermission();
            else voice.stop();
            btnMic.setText(Lang.f("settings_mic", Lang.t(settings.micEnabled ? "state_on" : "state_off")));
        });
        card.addView(btnMic);

        // Touch Camera Sensitivity Slider
        TextView sensLbl = new TextView(this);
        sensLbl.setText(Lang.f("settings_sens", settings.touchSensitivity));
        sensLbl.setTextColor(Color.WHITE);
        card.addView(sensLbl);

        SeekBar sb = new SeekBar(this);
        sb.setMax(20);
        sb.setProgress(Math.round((settings.touchSensitivity - 0.4f) * 10f));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                settings.touchSensitivity = 0.4f + p * 0.1f;
                sensLbl.setText(Lang.f("settings_sens", settings.touchSensitivity));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        card.addView(sb);

        card.addView(makeMenuBtn(Lang.t("btn_save_back"), Color.rgb(42, 88, 48), v -> {
            String nm = etName.getText().toString().trim();
            if (!nm.isEmpty()) settings.playerName = nm;
            world.localPlayer().name = settings.playerName;
            settings.save(this);
            if (fromPause) showPauseMenu();
            else showMainMenu();
        }));
    }

    private void showPauseMenu() {
        LinearLayout card = makeModalCard(370);
        TextView h = new TextView(this);
        h.setText(Lang.t("pause_title"));
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(18f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setGravity(Gravity.CENTER);
        card.addView(h);

        card.addView(makeMenuBtn(Lang.t("btn_resume"), Color.rgb(42, 88, 48), v -> closeModal()));
        card.addView(makeMenuBtn(Lang.f("btn_dossier", settings.getUnlockedLoreCount(), LoreDatabase.ENTRIES.length),
                Color.rgb(34, 72, 54), v -> showDossierMenu(true)));
        card.addView(makeMenuBtn(Lang.t("btn_video_ctrl"), Color.rgb(48, 56, 66), v -> showSettingsMenu(true)));
        card.addView(makeMenuBtn(Lang.t("btn_extract_end"), Color.rgb(122, 84, 28), v -> {
            closeModal();
            world.extractTeam();
        }));
        card.addView(makeMenuBtn(Lang.t("btn_exit_menu"), Color.rgb(92, 36, 36), v -> showMainMenu()));
    }

    @Override
    public void onPausePressed() {
        runOnUiThread(this::showPauseMenu);
    }

    @Override
    public void onOpenComputerTerminal(LoreDatabase.LoreEntry lore, boolean waterDamaged) {
        runOnUiThread(() -> {
            settings.unlockLore(lore.id);
            settings.save(this);
            openLoreReaderModal(lore, waterDamaged, false, false);
        });
    }

    private void openLoreReaderModal(LoreDatabase.LoreEntry lore, boolean waterDamaged,
                                     boolean returnToDossier, boolean dossierFromPause) {
        LinearLayout card = makeModalCard(510);
        card.setBackground(boxBg(Color.argb(250, 7, 20, 11), Color.rgb(68, 224, 112)));

        TextView hdr = new TextView(this);
        hdr.setText(Lang.f("terminal_header", lore.code, lore.getDivision()));
        hdr.setTextColor(Color.rgb(88, 245, 132));
        hdr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hdr.setTextSize(12.5f);
        card.addView(hdr);

        TextView meta = new TextView(this);
        meta.setText(lore.getMeta());
        meta.setTextColor(Color.rgb(138, 198, 152));
        meta.setTypeface(Typeface.MONOSPACE);
        meta.setTextSize(10.8f);
        meta.setPadding(0, dp(3), 0, dp(2));
        card.addView(meta);

        TextView ttl = new TextView(this);
        ttl.setText("\n" + lore.getTitle());
        ttl.setTextColor(Color.rgb(242, 245, 155));
        ttl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        ttl.setTextSize(15f);
        card.addView(ttl);

        TextView body = new TextView(this);
        String txt = lore.getBody() + Lang.f("terminal_radar", lore.getVaultHint());
        if (waterDamaged) {
            txt = Lang.t("terminal_water_warn") + txt;
        }
        body.setText("\n" + txt);
        body.setTextColor(Color.rgb(162, 238, 178));
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextSize(12.0f);
        card.addView(body);

        String closeLabel = returnToDossier ? Lang.t("btn_back") : Lang.t("btn_close_terminal");
        card.addView(makeMenuBtn(closeLabel, Color.rgb(24, 78, 40), v -> {
            if (returnToDossier) showDossierMenu(dossierFromPause);
            else closeModal();
        }));
    }

    @Override
    public void onMatchEnded() {
        runOnUiThread(() -> {
            LinearLayout card = makeModalCard(500);

            TextView h = new TextView(this);
            h.setText(Lang.t("report_title"));
            h.setTextColor(Color.rgb(245, 212, 118));
            h.setTextSize(19f);
            h.setTypeface(Typeface.DEFAULT_BOLD);
            h.setGravity(Gravity.CENTER);
            card.addView(h);

            int netProfit = Math.max(0, world.totalExtractedValue);
            StringBuilder sb = new StringBuilder();
            sb.append(Lang.f("report_complex", world.map.getProfileSummary()));
            sb.append(Lang.t("report_money_hdr"));
            sb.append(Lang.f("report_net_profit", netProfit));
            sb.append(Lang.f("report_lost_val", world.totalLostValue));

            sb.append(Lang.t("report_fame_hdr"));
            sb.append(world.fameHighlight).append("\n");
            for (GameWorld.PlayerState p : world.players) {
                if (!p.active) continue;
                String st = (p.status == GameWorld.STATUS_EXTRACTED) ? Lang.t("status_extracted")
                        : (p.status == GameWorld.STATUS_ARRESTED ? Lang.t("status_arrested") : Lang.t("status_eliminated"));
                sb.append("• ").append(p.name).append(": ").append(st);
                if (!p.causeOfLoss.isEmpty()) sb.append(" (").append(p.causeOfLoss).append(")");
                sb.append("\n");
            }

            sb.append(Lang.t("report_history_hdr"));
            sb.append(Lang.f("report_lore_count", world.totalLoreRecovered, LoreDatabase.ENTRIES.length));

            sb.append(Lang.t("report_disaster_hdr"));
            sb.append(world.disasterAwardTitle).append("\n");
            sb.append(world.disasterAwardDesc);

            TextView summary = new TextView(this);
            summary.setText(sb.toString());
            summary.setTextColor(Color.rgb(228, 232, 222));
            summary.setTextSize(12.8f);
            card.addView(summary);

            card.addView(makeMenuBtn(Lang.t("btn_new_raid"), Color.rgb(42, 88, 48), v -> {
                closeModal();
                world.resetMatch(world.isMultiplayer, world.isHost, world.localPlayerId);
            }));
            card.addView(makeMenuBtn(Lang.t("btn_main_menu"), Color.rgb(66, 52, 46), v -> showMainMenu()));
        });
    }

    @Override
    public void onAlertToast(String msg) {
        // Rendered inside HudOverlayView top banner; no intrusive Android Toast needed during gameplay
    }

    @Override
    public void onConnectedAsClient(int assignedPlayerId, long mapSeed) {
        runOnUiThread(() -> {
            world.resetMatchWithSeed(true, false, assignedPlayerId, mapSeed);
            closeModal();
            Toast.makeText(this, Lang.f("toast_connected", assignedPlayerId + 1, world.map.getProfileSummary()), Toast.LENGTH_LONG).show();
        });
    }

    @Override
    public void onPeerCountChanged(int playerCount) {
        runOnUiThread(() -> {
            if (lobbyStatusTv != null) {
                lobbyStatusTv.setText(Lang.f("host_players_short", playerCount));
            }
        });
    }

    @Override
    public void onNetworkError(String msg) {
        runOnUiThread(() -> {
            if (lobbyStatusTv != null) lobbyStatusTv.setText(Lang.f("net_err_prefix", msg));
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        });
    }
}
