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
                Toast.makeText(this, "Jogando sem microfone (você pode ativar depois nas Configurações).", Toast.LENGTH_LONG).show();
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
        LinearLayout card = makeModalCard(430);

        TextView title = new TextView(this);
        title.setText("PROJETO ZEPASA");
        title.setTextColor(Color.rgb(240, 212, 128));
        title.setTextSize(26f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        TextView sub = new TextView(this);
        sub.setText("\"Dinheiro. Fama. História.\"");
        sub.setTextColor(Color.rgb(168, 210, 150));
        sub.setTextSize(13.5f);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, dp(2), 0, dp(10));
        card.addView(sub);

        card.addView(makeMenuBtn("JOGAR SOLO (1 Jogador)", Color.rgb(42, 86, 48), v -> {
            closeModal();
            world.resetMatch(false, true, 0);
        }));

        card.addView(makeMenuBtn("CRIAR SALA (Host Wi-Fi / Rede — 1 a 4 Jogadores)", Color.rgb(46, 68, 96), v -> {
            showHostLobby();
        }));

        card.addView(makeMenuBtn("ENTRAR POR IP / CÓDIGO", Color.rgb(74, 58, 42), v -> {
            showJoinDialog();
        }));

        card.addView(makeMenuBtn("VÍDEO, GRÁFICOS E CONTROLES MOBILE", Color.rgb(48, 52, 50), v -> {
            showSettingsMenu(false);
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
        h.setText("SALA CRIADA (HOST AUTORITATIVO)");
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(17f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(h);

        TextView info = new TextView(this);
        info.setText("\nIP Wi-Fi Local: " + ip + "\nCódigo da Sala: " + code + "\nPorta UDP: " + NetworkManager.GAME_PORT
                + "\nComplexo Gerado: " + world.map.getProfileSummary()
                + "\n\nOutros jogadores na mesma rede Wi-Fi entram no mesmo mapa procedural usando o IP ou Código acima.");
        info.setTextColor(Color.rgb(215, 225, 215));
        info.setTextSize(13f);
        card.addView(info);

        lobbyStatusTv = new TextView(this);
        lobbyStatusTv.setText("\nJogadores conectados: 1 / 4 (" + settings.playerName + ")");
        lobbyStatusTv.setTextColor(Color.rgb(125, 232, 140));
        lobbyStatusTv.setTextSize(14f);
        lobbyStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(lobbyStatusTv);

        card.addView(makeMenuBtn("INICIAR INVASÃO AGORA", Color.rgb(42, 92, 48), v -> {
            world.matchActive = true;
            closeModal();
        }));

        card.addView(makeMenuBtn("CANCELAR E VOLTAR", Color.rgb(88, 38, 36), v -> showMainMenu()));
    }

    private void showJoinDialog() {
        LinearLayout card = makeModalCard(420);
        TextView h = new TextView(this);
        h.setText("ENTRAR EM SALA (IP OU CÓDIGO)");
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(17f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(h);

        EditText et = new EditText(this);
        et.setHint("Ex.: 192.168.1.15 ou ZEP-C0A8010F");
        et.setHintTextColor(Color.GRAY);
        et.setTextColor(Color.WHITE);
        et.setBackground(boxBg(Color.rgb(30, 36, 34), Color.rgb(130, 140, 130)));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        elp.topMargin = dp(10);
        card.addView(et, elp);

        lobbyStatusTv = new TextView(this);
        lobbyStatusTv.setText("Digite o IP Wi-Fi ou Código do Host.");
        lobbyStatusTv.setTextColor(Color.rgb(190, 200, 190));
        lobbyStatusTv.setPadding(0, dp(8), 0, dp(4));
        card.addView(lobbyStatusTv);

        card.addView(makeMenuBtn("CONECTAR À SALA", Color.rgb(42, 86, 98), v -> {
            String raw = et.getText().toString().trim();
            if (raw.isEmpty()) {
                lobbyStatusTv.setText("Informe um IP ou Código válido!");
                return;
            }
            lobbyStatusTv.setText("Conectando a " + NetworkManager.decodeAddressOrCode(raw) + "...");
            world.resetMatch(true, false, 1);
            world.matchActive = false;
            network.connectToHost(raw, settings.playerName);
        }));

        card.addView(makeMenuBtn("VOLTAR", Color.rgb(65, 55, 50), v -> showMainMenu()));
    }

    private void showSettingsMenu(boolean fromPause) {
        LinearLayout card = makeModalCard(450);

        TextView h = new TextView(this);
        h.setText("VÍDEO & CONTROLES MOBILE (OpenGL ES 3.0)");
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(16f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(h);

        // Player name
        TextView nmLbl = new TextView(this);
        nmLbl.setText("\nNome do Ladrão:");
        nmLbl.setTextColor(Color.LTGRAY);
        card.addView(nmLbl);
        EditText etName = new EditText(this);
        etName.setText(settings.playerName);
        etName.setTextColor(Color.WHITE);
        etName.setBackground(boxBg(Color.rgb(30, 36, 34), Color.GRAY));
        etName.setPadding(dp(10), dp(6), dp(10), dp(6));
        card.addView(etName);

        // Resolution Scale 50% / 75% / 100%
        Button btnRes = makeMenuBtn("Escala de Resolução: " + Math.round(settings.resolutionScale * 100) + "%",
                Color.rgb(44, 56, 66), null);
        btnRes.setOnClickListener(v -> {
            if (settings.resolutionScale < 0.6f) settings.resolutionScale = 0.75f;
            else if (settings.resolutionScale < 0.9f) settings.resolutionScale = 1.0f;
            else settings.resolutionScale = 0.50f;
            btnRes.setText("Escala de Resolução: " + Math.round(settings.resolutionScale * 100) + "%");
        });
        card.addView(btnRes);

        // Quality: Muito Baixo / Baixo / Médio
        Button btnQual = makeMenuBtn("Qualidade Gráfica: " + settings.getQualityLabel(),
                Color.rgb(44, 56, 66), null);
        btnQual.setOnClickListener(v -> {
            settings.qualityPreset = (settings.qualityPreset + 1) % 3;
            btnQual.setText("Qualidade Gráfica: " + settings.getQualityLabel());
        });
        card.addView(btnQual);

        // FPS Lock: 30 / 60 FPS
        Button btnFps = makeMenuBtn("Trava de FPS: " + settings.targetFps + " FPS",
                Color.rgb(44, 56, 66), null);
        btnFps.setOnClickListener(v -> {
            settings.targetFps = (settings.targetFps == 60) ? 30 : 60;
            btnFps.setText("Trava de FPS: " + settings.targetFps + " FPS");
        });
        card.addView(btnFps);

        // Microphone Voice Proximity toggle
        Button btnMic = makeMenuBtn("Microfone (Voz / Detecção Sonora): " + (settings.micEnabled ? "ATIVADO" : "DESATIVADO"),
                Color.rgb(52, 62, 48), null);
        btnMic.setOnClickListener(v -> {
            settings.micEnabled = !settings.micEnabled;
            voice.setMicEnabled(settings.micEnabled);
            if (settings.micEnabled) checkMicPermission();
            else voice.stop();
            btnMic.setText("Microfone (Voz / Detecção Sonora): " + (settings.micEnabled ? "ATIVADO" : "DESATIVADO"));
        });
        card.addView(btnMic);

        // Touch Camera Sensitivity Slider
        TextView sensLbl = new TextView(this);
        sensLbl.setText(String.format("\nSensibilidade da Câmera Touch: %.1fx", settings.touchSensitivity));
        sensLbl.setTextColor(Color.WHITE);
        card.addView(sensLbl);

        SeekBar sb = new SeekBar(this);
        sb.setMax(20);
        sb.setProgress(Math.round((settings.touchSensitivity - 0.4f) * 10f));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                settings.touchSensitivity = 0.4f + p * 0.1f;
                sensLbl.setText(String.format("\nSensibilidade da Câmera Touch: %.1fx", settings.touchSensitivity));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        card.addView(sb);

        card.addView(makeMenuBtn("SALVAR E VOLTAR", Color.rgb(42, 88, 48), v -> {
            String nm = etName.getText().toString().trim();
            if (!nm.isEmpty()) settings.playerName = nm;
            world.localPlayer().name = settings.playerName;
            settings.save(this);
            if (fromPause) showPauseMenu();
            else showMainMenu();
        }));
    }

    private void showPauseMenu() {
        LinearLayout card = makeModalCard(360);
        TextView h = new TextView(this);
        h.setText("PAUSA — PROJETO ZEPASA");
        h.setTextColor(Color.rgb(240, 212, 128));
        h.setTextSize(18f);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setGravity(Gravity.CENTER);
        card.addView(h);

        card.addView(makeMenuBtn("CONTINUAR INVASÃO", Color.rgb(42, 88, 48), v -> closeModal()));
        card.addView(makeMenuBtn("VÍDEO E CONTROLES", Color.rgb(48, 56, 66), v -> showSettingsMenu(true)));
        card.addView(makeMenuBtn("EXTRAIR / ENCERRAR PARTIDA", Color.rgb(122, 84, 28), v -> {
            closeModal();
            world.extractTeam();
        }));
        card.addView(makeMenuBtn("SAIR PARA O MENU PRINCIPAL", Color.rgb(92, 36, 36), v -> showMainMenu()));
    }

    @Override
    public void onPausePressed() {
        runOnUiThread(this::showPauseMenu);
    }

    @Override
    public void onOpenComputerTerminal(LoreDatabase.LoreEntry lore, boolean waterDamaged) {
        runOnUiThread(() -> {
            LinearLayout card = makeModalCard(490);
            card.setBackground(boxBg(Color.argb(248, 8, 22, 12), Color.rgb(68, 224, 112)));

            TextView hdr = new TextView(this);
            hdr.setText("TERMINAL ZEPASA OS // " + lore.code + " — " + lore.division);
            hdr.setTextColor(Color.rgb(88, 245, 132));
            hdr.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            hdr.setTextSize(13f);
            card.addView(hdr);

            TextView ttl = new TextView(this);
            ttl.setText("\n" + lore.title);
            ttl.setTextColor(Color.rgb(235, 245, 165));
            ttl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            ttl.setTextSize(15f);
            card.addView(ttl);

            TextView body = new TextView(this);
            String txt = lore.body + "\n\n[RADAR DE COFRES ATUALIZADO]\n" + lore.vaultHint;
            if (waterDamaged) {
                txt = "⚠ ALERTA: INFILTRAÇÃO DANIFICOU OS CIRCUITOS DESTE COMPUTADOR!\n\n" + txt;
            }
            body.setText("\n" + txt);
            body.setTextColor(Color.rgb(148, 232, 165));
            body.setTypeface(Typeface.MONOSPACE);
            body.setTextSize(12.2f);
            card.addView(body);

            card.addView(makeMenuBtn("FECHAR TERMINAL (LUZES PISCANDO!)", Color.rgb(24, 78, 40), v -> closeModal()));
        });
    }

    @Override
    public void onMatchEnded() {
        runOnUiThread(() -> {
            LinearLayout card = makeModalCard(500);

            TextView h = new TextView(this);
            h.setText("RELATÓRIO DA INVASÃO — ZEPASA");
            h.setTextColor(Color.rgb(245, 212, 118));
            h.setTextSize(19f);
            h.setTypeface(Typeface.DEFAULT_BOLD);
            h.setGravity(Gravity.CENTER);
            card.addView(h);

            int netProfit = Math.max(0, world.totalExtractedValue);
            StringBuilder sb = new StringBuilder();
            sb.append("\nComplexo: ").append(world.map.getProfileSummary()).append("\n");
            sb.append("\n━━━ 1. DINHEIRO ━━━\n");
            sb.append("Lucro Líquido Extraído: R$ ").append(netProfit).append("\n");
            sb.append("Prejuízo (Itens Rachados / Afundados): -R$ ").append(world.totalLostValue).append("\n");

            sb.append("\n━━━ 2. FAMA ━━━\n");
            sb.append(world.fameHighlight).append("\n");
            for (GameWorld.PlayerState p : world.players) {
                if (!p.active) continue;
                String st = (p.status == GameWorld.STATUS_EXTRACTED) ? "EXTRAÍDO"
                        : (p.status == GameWorld.STATUS_ARRESTED ? "PRESO" : "ELIMINADO");
                sb.append("• ").append(p.name).append(": ").append(st);
                if (!p.causeOfLoss.isEmpty()) sb.append(" (").append(p.causeOfLoss).append(")");
                sb.append("\n");
            }

            sb.append("\n━━━ 3. HISTÓRIA ━━━\n");
            sb.append("Arquivos da Zepasa Recuperados: ")
                    .append(world.totalLoreRecovered).append(" / ").append(LoreDatabase.ENTRIES.length).append("\n");

            sb.append("\n★ MAIOR DESASTRE DA RODADA ★\n");
            sb.append(world.disasterAwardTitle).append("\n");
            sb.append(world.disasterAwardDesc);

            TextView summary = new TextView(this);
            summary.setText(sb.toString());
            summary.setTextColor(Color.rgb(228, 232, 222));
            summary.setTextSize(12.8f);
            card.addView(summary);

            card.addView(makeMenuBtn("NOVA INVASÃO (NOVO MAPA)", Color.rgb(42, 88, 48), v -> {
                closeModal();
                world.resetMatch(world.isMultiplayer, world.isHost, world.localPlayerId);
            }));
            card.addView(makeMenuBtn("MENU PRINCIPAL", Color.rgb(66, 52, 46), v -> showMainMenu()));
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
            Toast.makeText(this, "Conectado como Ladrão #" + (assignedPlayerId + 1) + " — " + world.map.getProfileSummary(), Toast.LENGTH_LONG).show();
        });
    }

    @Override
    public void onPeerCountChanged(int playerCount) {
        runOnUiThread(() -> {
            if (lobbyStatusTv != null) {
                lobbyStatusTv.setText("\nJogadores conectados: " + playerCount + " / 4");
            }
        });
    }

    @Override
    public void onNetworkError(String msg) {
        runOnUiThread(() -> {
            if (lobbyStatusTv != null) lobbyStatusTv.setText("ERRO: " + msg);
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        });
    }
}
