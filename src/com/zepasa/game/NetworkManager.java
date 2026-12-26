package com.zepasa.game;

import android.util.Log;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/**
 * Host-Authoritative 1-4 Player Multiplayer over Wi-Fi / LAN / Direct IP / Room Code.
 * Syncs player transforms, flashlights, fragile slabs, collapses, vacuum chambers,
 * computers, loot items, AI enemies, noise, and u-law proximity/radio voice packets!
 */
public final class NetworkManager implements VoiceManager.VoicePacketListener {
    private static final String TAG = "ZepasaNet";
    public static final int GAME_PORT = 27046;

    // Packet opcodes
    private static final byte PKT_JOIN_REQ = 1;
    private static final byte PKT_JOIN_ACK = 2;
    private static final byte PKT_CLIENT_STATE = 3;
    private static final byte PKT_HOST_SNAPSHOT = 4;
    private static final byte PKT_CLIENT_ACTION = 5;
    private static final byte PKT_VOICE = 6;

    // Action codes
    public static final int ACT_INTERACT = 1;
    public static final int ACT_DROP = 2;
    public static final int ACT_THROW = 3;

    public interface LobbyListener {
        void onConnectedAsClient(int assignedPlayerId, long mapSeed);
        void onPeerCountChanged(int playerCount);
        void onNetworkError(String msg);
    }

    private final GameWorld world;
    private final AudioEngine audio;
    private LobbyListener lobbyListener;

    private DatagramSocket socket;
    private volatile boolean running = false;
    private volatile boolean isHost = false;
    private InetAddress hostAddr;

    // Connected remote client endpoints (Host only, indices 1..3)
    private final InetAddress[] clientAddrs = new InetAddress[GameWorld.MAX_PLAYERS];
    private final int[] clientPorts = new int[GameWorld.MAX_PLAYERS];
    private final long[] clientLastSeen = new long[GameWorld.MAX_PLAYERS];

    private Thread recvThread;
    private Thread tickThread;
    private final java.util.concurrent.ExecutorService sendExec = java.util.concurrent.Executors.newSingleThreadExecutor();

    public NetworkManager(GameWorld world, AudioEngine audio) {
        this.world = world;
        this.audio = audio;
    }

    public void setLobbyListener(LobbyListener listener) {
        this.lobbyListener = listener;
    }

    public static String getLocalIpv4() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    /** Encodes IPv4 into a short uppercase hex room code like ZEP-C0A8010A. */
    public static String encodeRoomCode(String ipv4) {
        try {
            String[] p = ipv4.split("\\.");
            if (p.length != 4) return "ZEP-LOCAL";
            int b0 = Integer.parseInt(p[0]) & 0xFF;
            int b1 = Integer.parseInt(p[1]) & 0xFF;
            int b2 = Integer.parseInt(p[2]) & 0xFF;
            int b3 = Integer.parseInt(p[3]) & 0xFF;
            return String.format("ZEP-%02X%02X%02X%02X", b0, b1, b2, b3);
        } catch (Exception e) {
            return ipv4;
        }
    }

    /** Accepts either direct IPv4 (192.168.1.5) or Room Code (ZEP-C0A80105). */
    public static String decodeAddressOrCode(String input) {
        String s = input == null ? "" : input.trim().toUpperCase();
        if (s.startsWith("ZEP-") && s.length() == 12) {
            try {
                String hex = s.substring(4);
                int b0 = Integer.parseInt(hex.substring(0, 2), 16);
                int b1 = Integer.parseInt(hex.substring(2, 4), 16);
                int b2 = Integer.parseInt(hex.substring(4, 6), 16);
                int b3 = Integer.parseInt(hex.substring(6, 8), 16);
                return b0 + "." + b1 + "." + b2 + "." + b3;
            } catch (Exception ignored) {}
        }
        return s;
    }

    public boolean startHost() {
        stop();
        try {
            socket = new DatagramSocket(GAME_PORT);
            socket.setSoTimeout(250);
            isHost = true;
            running = true;
            startThreads();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Host start failed", e);
            if (lobbyListener != null) lobbyListener.onNetworkError(Lang.f("net_host_err", e.getMessage()));
            return false;
        }
    }

    public boolean connectToHost(String ipOrCode, String playerName) {
        stop();
        sendExec.execute(() -> {
            try {
                String ip = decodeAddressOrCode(ipOrCode);
                hostAddr = InetAddress.getByName(ip);
                socket = new DatagramSocket();
                socket.setSoTimeout(250);
                isHost = false;
                running = true;
                startThreads();

                // Send Join Request
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                DataOutputStream dos = new DataOutputStream(bos);
                dos.writeByte(PKT_JOIN_REQ);
                dos.writeUTF(playerName == null ? Lang.t("default_thief") : playerName);
                byte[] pkt = bos.toByteArray();
                DatagramPacket dp = new DatagramPacket(pkt, pkt.length, hostAddr, GAME_PORT);
                socket.send(dp);
            } catch (Exception e) {
                Log.e(TAG, "Client connect failed", e);
                if (lobbyListener != null) lobbyListener.onNetworkError(Lang.f("net_connect_err", e.getMessage()));
            }
        });
        return true;
    }

    public void stop() {
        running = false;
        if (socket != null) {
            try { socket.close(); } catch (Exception ignored) {}
            socket = null;
        }
        if (recvThread != null) {
            try { recvThread.join(300); } catch (InterruptedException ignored) {}
            recvThread = null;
        }
        if (tickThread != null) {
            try { tickThread.join(300); } catch (InterruptedException ignored) {}
            tickThread = null;
        }
        for (int i = 0; i < GameWorld.MAX_PLAYERS; i++) {
            clientAddrs[i] = null;
            clientPorts[i] = 0;
        }
    }

    private void startThreads() {
        recvThread = new Thread(this::recvLoop, "ZepasaNetRecv");
        recvThread.start();
        tickThread = new Thread(this::tickLoop, "ZepasaNetTick");
        tickThread.start();
    }

    private void sendBytes(byte[] data, InetAddress addr, int port) {
        if (!running || socket == null || addr == null) return;
        sendExec.execute(() -> {
            if (!running || socket == null) return;
            try {
                DatagramPacket p = new DatagramPacket(data, data.length, addr, port);
                socket.send(p);
            } catch (Exception ignored) {}
        });
    }

    public void sendClientAction(int actionType, int arg1, int arg2) {
        if (!running || isHost || hostAddr == null) return;
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            DataOutputStream dos = new DataOutputStream(bos);
            dos.writeByte(PKT_CLIENT_ACTION);
            dos.writeByte(world.localPlayerId);
            dos.writeByte(actionType);
            dos.writeInt(arg1);
            dos.writeInt(arg2);
            sendBytes(bos.toByteArray(), hostAddr, GAME_PORT);
        } catch (Exception ignored) {}
    }

    @Override
    public void onVoiceFrame(byte[] ulawFrame, float loudness, boolean isRadio) {
        if (!running || !world.isMultiplayer) return;
        GameWorld.PlayerState lp = world.localPlayer();
        // Abrupt voice cutoff when falling through floor or sinking in Água-Cimento!
        if (lp.abruptVoiceCutoff > 0f && !isRadio) return;
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream(230);
            DataOutputStream dos = new DataOutputStream(bos);
            dos.writeByte(PKT_VOICE);
            dos.writeByte(lp.id);
            dos.writeBoolean(isRadio);
            dos.writeFloat(loudness);
            dos.writeFloat(lp.x);
            dos.writeFloat(lp.y);
            dos.writeFloat(lp.z);
            dos.writeShort(ulawFrame.length);
            dos.write(ulawFrame);
            byte[] pkt = bos.toByteArray();
            if (isHost) {
                for (int i = 1; i < GameWorld.MAX_PLAYERS; i++) {
                    if (clientAddrs[i] != null) sendBytes(pkt, clientAddrs[i], clientPorts[i]);
                }
            } else {
                sendBytes(pkt, hostAddr, GAME_PORT);
            }
        } catch (Exception ignored) {}
    }

    private void tickLoop() {
        while (running) {
            try {
                Thread.sleep(50); // 20 Hz state sync
                if (!world.matchActive) continue;
                if (isHost) {
                    broadcastHostSnapshot();
                } else {
                    sendClientState();
                }
            } catch (InterruptedException ignored) {
                break;
            } catch (Exception ignored) {}
        }
    }

    private void sendClientState() throws Exception {
        GameWorld.PlayerState lp = world.localPlayer();
        ByteArrayOutputStream bos = new ByteArrayOutputStream(64);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeByte(PKT_CLIENT_STATE);
        dos.writeByte(lp.id);
        dos.writeFloat(lp.x);
        dos.writeFloat(lp.y);
        dos.writeFloat(lp.z);
        dos.writeFloat(lp.yawDeg);
        dos.writeFloat(lp.pitchDeg);
        dos.writeBoolean(lp.crouching);
        dos.writeBoolean(lp.flashlightOn);
        dos.writeBoolean(lp.geigerOn);
        dos.writeBoolean(lp.radioPtt);
        dos.writeFloat(lp.noiseLevel);
        sendBytes(bos.toByteArray(), hostAddr, GAME_PORT);
    }

    private void broadcastHostSnapshot() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(1024);
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeByte(PKT_HOST_SNAPSHOT);
        dos.writeFloat(world.worldTime);
        dos.writeBoolean(world.matchEnded);
        dos.writeFloat(world.floorPowerFlicker);

        // Players
        for (int i = 0; i < GameWorld.MAX_PLAYERS; i++) {
            GameWorld.PlayerState p = world.players[i];
            dos.writeBoolean(p.active);
            if (!p.active) continue;
            dos.writeByte(p.status);
            dos.writeFloat(p.x);
            dos.writeFloat(p.y);
            dos.writeFloat(p.z);
            dos.writeFloat(p.yawDeg);
            dos.writeBoolean(p.crouching);
            dos.writeBoolean(p.flashlightOn);
            dos.writeFloat(p.health);
            dos.writeFloat(p.radiation);
            dos.writeFloat(p.co2Level);
            dos.writeFloat(p.totalWeightKg);
            dos.writeInt(p.heldItemId);
        }

        // Fragile Slabs (8)
        dos.writeByte(world.map.fragileSlabs.size());
        for (FactoryMap.FragileSlab s : world.map.fragileSlabs) {
            dos.writeByte(s.warningStage);
            dos.writeBoolean(s.collapsed);
        }

        // Subsoil Collapses & Vacuum Chambers & Computers
        dos.writeByte(world.map.collapseZones.size());
        for (FactoryMap.CollapseZone cz : world.map.collapseZones) {
            dos.writeByte(cz.warningStage);
            dos.writeBoolean(cz.collapsed);
        }
        dos.writeByte(world.map.vacuumChambers.size());
        for (FactoryMap.VacuumChamber vc : world.map.vacuumChambers) {
            dos.writeBoolean(vc.sealed);
        }
        dos.writeByte(world.map.terminals.size());
        for (FactoryMap.ComputerTerminal ct : world.map.terminals) {
            dos.writeBoolean(ct.poweredOn);
            dos.writeBoolean(ct.damagedByWater);
        }

        // Enemies
        dos.writeByte(world.enemies.size());
        for (GameWorld.EnemyState e : world.enemies) {
            dos.writeFloat(e.x);
            dos.writeFloat(e.y);
            dos.writeFloat(e.z);
            dos.writeFloat(e.yawDeg);
            dos.writeByte(e.aiState);
        }

        // Loot items
        dos.writeByte(world.lootItems.size());
        for (LootItem it : world.lootItems) {
            dos.writeFloat(it.x);
            dos.writeFloat(it.y);
            dos.writeFloat(it.z);
            dos.writeBoolean(it.pickedUp);
            dos.writeByte(it.carrierId);
            dos.writeByte(it.helperId);
            dos.writeBoolean(it.extracted);
            dos.writeBoolean(it.sunk);
            dos.writeBoolean(it.sealedInChamber);
            dos.writeInt(it.currentValue);
        }

        byte[] data = bos.toByteArray();
        for (int i = 1; i < GameWorld.MAX_PLAYERS; i++) {
            if (clientAddrs[i] != null) sendBytes(data, clientAddrs[i], clientPorts[i]);
        }
    }

    private void recvLoop() {
        byte[] buf = new byte[2048];
        DatagramPacket pkt = new DatagramPacket(buf, buf.length);
        while (running) {
            try {
                socket.receive(pkt);
                handlePacket(pkt.getData(), pkt.getLength(), pkt.getAddress(), pkt.getPort());
            } catch (Exception ignored) {}
        }
    }

    private void handlePacket(byte[] data, int len, InetAddress fromAddr, int fromPort) throws Exception {
        if (len < 1) return;
        DataInputStream dis = new DataInputStream(new ByteArrayInputStream(data, 0, len));
        byte op = dis.readByte();

        if (op == PKT_JOIN_REQ && isHost) {
            String name = dis.readUTF();
            int slot = -1;
            for (int i = 1; i < GameWorld.MAX_PLAYERS; i++) {
                if (clientAddrs[i] == null || (clientAddrs[i].equals(fromAddr) && clientPorts[i] == fromPort)) {
                    slot = i;
                    break;
                }
            }
            if (slot > 0) {
                clientAddrs[slot] = fromAddr;
                clientPorts[slot] = fromPort;
                clientLastSeen[slot] = System.currentTimeMillis();
                GameWorld.PlayerState ps = world.players[slot];
                ps.active = true;
                ps.name = name;
                ps.status = GameWorld.STATUS_ALIVE;
                ps.x = -3.0f + slot * 2.0f;
                ps.y = FactoryMap.Y_GROUND + 0.05f;
                ps.z = 21.5f;

                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                DataOutputStream dos = new DataOutputStream(bos);
                dos.writeByte(PKT_JOIN_ACK);
                dos.writeByte(slot);
                dos.writeLong(world.map.mapSeed);
                sendBytes(bos.toByteArray(), fromAddr, fromPort);

                int count = 1;
                for (int i = 1; i < GameWorld.MAX_PLAYERS; i++) if (clientAddrs[i] != null) count++;
                if (lobbyListener != null) lobbyListener.onPeerCountChanged(count);
            }
        } else if (op == PKT_JOIN_ACK && !isHost) {
            int assigned = dis.readByte();
            long seed = dis.readLong();
            world.localPlayerId = assigned;
            if (lobbyListener != null) lobbyListener.onConnectedAsClient(assigned, seed);
        } else if (op == PKT_CLIENT_STATE && isHost) {
            int pid = dis.readByte();
            if (pid > 0 && pid < GameWorld.MAX_PLAYERS) {
                GameWorld.PlayerState p = world.players[pid];
                if (p.status == GameWorld.STATUS_ALIVE) {
                    p.x = dis.readFloat();
                    p.y = dis.readFloat();
                    p.z = dis.readFloat();
                    p.yawDeg = dis.readFloat();
                    p.pitchDeg = dis.readFloat();
                    p.crouching = dis.readBoolean();
                    p.flashlightOn = dis.readBoolean();
                    p.geigerOn = dis.readBoolean();
                    p.radioPtt = dis.readBoolean();
                    p.noiseLevel = dis.readFloat();
                    if (p.noiseLevel > 0.35f) {
                        world.emitAcousticEvent(p.x, p.y, p.z, 8f + p.noiseLevel * 12f, pid, "REMOTE_NOISE");
                    }
                }
            }
        } else if (op == PKT_CLIENT_ACTION && isHost) {
            int pid = dis.readByte();
            int act = dis.readByte();
            int a1 = dis.readInt();
            int a2 = dis.readInt();
            if (pid > 0 && pid < GameWorld.MAX_PLAYERS) {
                GameWorld.PlayerState p = world.players[pid];
                if (act == ACT_INTERACT) world.executeInteract(p, a1, a2);
                else if (act == ACT_DROP) world.executeDropOrThrow(p, a1, false);
                else if (act == ACT_THROW) world.executeDropOrThrow(p, a1, true);
            }
        } else if (op == PKT_HOST_SNAPSHOT && !isHost) {
            world.worldTime = dis.readFloat();
            boolean ended = dis.readBoolean();
            world.floorPowerFlicker = dis.readFloat();
            for (int i = 0; i < GameWorld.MAX_PLAYERS; i++) {
                boolean act = dis.readBoolean();
                GameWorld.PlayerState p = world.players[i];
                p.active = act;
                if (!act) continue;
                int st = dis.readByte();
                float px = dis.readFloat(), py = dis.readFloat(), pz = dis.readFloat();
                float pyaw = dis.readFloat();
                boolean cr = dis.readBoolean();
                boolean fl = dis.readBoolean();
                float hp = dis.readFloat();
                float rad = dis.readFloat();
                float co2 = dis.readFloat();
                float wt = dis.readFloat();
                int held = dis.readInt();
                p.status = st;
                p.health = hp;
                p.radiation = rad;
                p.co2Level = co2;
                p.totalWeightKg = wt;
                p.heldItemId = held;
                if (i != world.localPlayerId) {
                    p.x = Math3D.lerp(p.x, px, 0.55f);
                    p.y = Math3D.lerp(p.y, py, 0.55f);
                    p.z = Math3D.lerp(p.z, pz, 0.55f);
                    p.yawDeg = pyaw;
                    p.crouching = cr;
                    p.flashlightOn = fl;
                }
            }
            int ns = dis.readByte();
            for (int i = 0; i < ns && i < world.map.fragileSlabs.size(); i++) {
                FactoryMap.FragileSlab s = world.map.fragileSlabs.get(i);
                s.warningStage = dis.readByte();
                s.collapsed = dis.readBoolean();
                if (s.floorCollider != null) s.floorCollider.active = !s.collapsed;
            }
            int nc = dis.readByte();
            for (int i = 0; i < nc && i < world.map.collapseZones.size(); i++) {
                FactoryMap.CollapseZone cz = world.map.collapseZones.get(i);
                cz.warningStage = dis.readByte();
                cz.collapsed = dis.readBoolean();
                if (cz.blockerCollider != null) cz.blockerCollider.active = cz.collapsed;
            }
            int nv = dis.readByte();
            for (int i = 0; i < nv && i < world.map.vacuumChambers.size(); i++) {
                world.map.vacuumChambers.get(i).sealed = dis.readBoolean();
            }
            int nt = dis.readByte();
            for (int i = 0; i < nt && i < world.map.terminals.size(); i++) {
                FactoryMap.ComputerTerminal ct = world.map.terminals.get(i);
                ct.poweredOn = dis.readBoolean();
                ct.damagedByWater = dis.readBoolean();
            }
            int ne = dis.readByte();
            for (int i = 0; i < ne && i < world.enemies.size(); i++) {
                GameWorld.EnemyState e = world.enemies.get(i);
                e.x = dis.readFloat();
                e.y = dis.readFloat();
                e.z = dis.readFloat();
                e.yawDeg = dis.readFloat();
                e.aiState = dis.readByte();
            }
            int nl = dis.readByte();
            for (int i = 0; i < nl && i < world.lootItems.size(); i++) {
                LootItem it = world.lootItems.get(i);
                it.x = dis.readFloat();
                it.y = dis.readFloat();
                it.z = dis.readFloat();
                it.pickedUp = dis.readBoolean();
                it.carrierId = dis.readByte();
                it.helperId = dis.readByte();
                it.extracted = dis.readBoolean();
                it.sunk = dis.readBoolean();
                it.sealedInChamber = dis.readBoolean();
                it.currentValue = dis.readInt();
            }
            if (ended && !world.matchEnded) {
                world.extractTeam();
            }
        } else if (op == PKT_VOICE) {
            int senderId = dis.readByte();
            boolean isRadio = dis.readBoolean();
            float loudness = dis.readFloat();
            float sx = dis.readFloat(), sy = dis.readFloat(), sz = dis.readFloat();
            int flen = dis.readUnsignedShort();
            byte[] ulaw = new byte[flen];
            dis.readFully(ulaw);

            // Relay from host to other clients
            if (isHost) {
                for (int i = 1; i < GameWorld.MAX_PLAYERS; i++) {
                    if (i != senderId && clientAddrs[i] != null) {
                        sendBytes(data, clientAddrs[i], clientPorts[i]);
                    }
                }
                if (loudness > 0.25f) {
                    world.emitAcousticEvent(sx, sy, sz, 8f + loudness * 16f, senderId, "VOZ_REMOTE");
                }
            }

            if (senderId != world.localPlayerId) {
                GameWorld.PlayerState lp = world.localPlayer();
                short[] pcm = VoiceManager.decodeUlaw(ulaw, flen);
                if (isRadio) {
                    audio.pushRemoteVoice(pcm, 0.85f, false, true, audio.radioStaticIntensity);
                } else {
                    float d = Math3D.dist(lp.x, lp.y, lp.z, sx, sy, sz);
                    if (d < 22f) {
                        float gain = (1f - d / 22f);
                        gain = gain * gain;
                        boolean muffled = (FactoryMap.sectorFromY(sy) != lp.getSector())
                                || world.map.isOccluded(lp.x, lp.y + 1.5f, lp.z, sx, sy + 1.5f, sz);
                        if (muffled) gain *= 0.45f;
                        audio.pushRemoteVoice(pcm, gain, muffled, false, 0f);
                    }
                }
            }
        }
    }
}
