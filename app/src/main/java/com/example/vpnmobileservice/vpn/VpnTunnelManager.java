package com.example.vpnmobileservice.vpn;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.data.ConnectionLogRepository;
import com.example.vpnmobileservice.model.VpnServer;
import com.example.vpnmobileservice.model.WireGuardConfigData;
import com.example.vpnmobileservice.notification.VpnNotificationHelper;
import com.wireguard.android.backend.Backend;
import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.BadConfigException;
import com.wireguard.config.Config;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Управляет жизненным циклом реального WireGuard-туннеля (GoBackend),
 * сервисом переднего плана (VpnKeepAliveService) и уведомлениями о состоянии подключения.
 */
public class VpnTunnelManager {

    public enum State {
        DISCONNECTED,
        CONNECTING,
        CONNECTED,
        DISCONNECTING,
        ERROR
    }

    public interface Listener {
        void onVpnStateChanged(
                @NonNull State state,
                @Nullable String activeServerName,
                @Nullable String errorMessage
        );
    }

    private static final String TUNNEL_NAME = "pulsevpn0";

    private final Context appContext;
    private final VpnNotificationHelper notificationHelper;
    private final ConnectionLogRepository logRepository;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Set<Listener> listeners = new CopyOnWriteArraySet<>();

    private Backend backend;
    private final Tunnel tunnel = new Tunnel() {
        @NonNull
        @Override
        public String getName() {
            return TUNNEL_NAME;
        }

        @Override
        public void onStateChange(@NonNull State newTunnelState) {
            if (newTunnelState == State.DOWN && currentState == VpnTunnelManager.State.CONNECTED) {
                VpnKeepAliveService.stopService(appContext);
                notificationHelper.cancelConnectedNotification();
                activeServerId = null;
                activeServerName = null;
                updateState(VpnTunnelManager.State.DISCONNECTED, null);
            }
        }
    };

    private volatile State currentState = State.DISCONNECTED;
    private volatile String activeServerId;
    private volatile String activeServerName;
    private volatile String lastErrorMessage;

    public VpnTunnelManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.notificationHelper = new VpnNotificationHelper(appContext);
        this.logRepository = new ConnectionLogRepository(appContext);
    }

    /**
     * Проверяет, требуется ли запросить у пользователя системное разрешение Android на VPN.
     * Возвращает {@code null}, если разрешение уже выдано.
     */
    @Nullable
    public Intent prepareVpnPermission(Context activityContext) {
        return GoBackend.VpnService.prepare(activityContext);
    }

    public State getCurrentState() {
        return currentState;
    }

    public boolean isTunnelActiveOrConnecting() {
        return currentState == State.CONNECTED || currentState == State.CONNECTING;
    }

    @Nullable
    public String getActiveServerId() {
        return activeServerId;
    }

    public void addListener(Listener listener) {
        if (listener != null) {
            listeners.add(listener);
            State snapState = currentState;
            String snapServer = activeServerName;
            String snapError = lastErrorMessage;
            mainHandler.post(() -> listener.onVpnStateChanged(snapState, snapServer, snapError));
        }
    }

    public void removeListener(Listener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    /**
     * Асинхронно поднимает WireGuard-туннель и запускает Foreground Service для работы в фоне.
     */
    public void connect(VpnServer server, WireGuardConfigData configData) {
        if (currentState == State.CONNECTING || currentState == State.DISCONNECTING) {
            return;
        }

        activeServerId = server.getId();
        activeServerName = server.getName();
        updateState(State.CONNECTING, null);

        executor.execute(() -> {
            try {
                Config wgConfig = WireGuardConfigBuilder.build(configData);
                Backend wgBackend = getOrCreateBackend();

                // Переводим приложение в режим Foreground Service, чтобы Android не останавливал VPN в фоне.
                VpnKeepAliveService.startForServer(appContext, server.getName());

                // Устанавливаем реальное UDP-соединение WireGuard с сервером (VPS).
                wgBackend.setState(tunnel, Tunnel.State.UP, wgConfig);

                notificationHelper.notifyVpnConnected(server.getName());
                logRepository.addLog(appContext.getString(R.string.log_vpn_connected, server.getName()));
                updateState(State.CONNECTED, null);
            } catch (BadConfigException e) {
                VpnKeepAliveService.stopService(appContext);
                activeServerId = null;
                activeServerName = null;
                String msg = appContext.getString(R.string.err_vpn_bad_config);
                logRepository.addLog(appContext.getString(R.string.log_vpn_error, msg));
                updateState(State.ERROR, msg);
            } catch (Exception e) {
                VpnKeepAliveService.stopService(appContext);
                activeServerId = null;
                activeServerName = null;
                String detail = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                String msg = appContext.getString(R.string.err_vpn_start_failed, detail);
                logRepository.addLog(appContext.getString(R.string.log_vpn_error, msg));
                updateState(State.ERROR, msg);
            }
        });
    }

    /**
     * Асинхронно останавливает активный WireGuard-туннель и завершает Foreground Service.
     */
    public void disconnect() {
        if (currentState == State.DISCONNECTED || currentState == State.DISCONNECTING) {
            VpnKeepAliveService.stopService(appContext);
            return;
        }

        updateState(State.DISCONNECTING, null);
        executor.execute(() -> {
            try {
                if (backend != null) {
                    backend.setState(tunnel, Tunnel.State.DOWN, null);
                }
            } catch (Exception ignored) {
            } finally {
                VpnKeepAliveService.stopService(appContext);
                notificationHelper.cancelConnectedNotification();
                activeServerId = null;
                activeServerName = null;
                logRepository.addLog(appContext.getString(R.string.log_vpn_disconnected));
                updateState(State.DISCONNECTED, null);
            }
        });
    }

    private synchronized Backend getOrCreateBackend() {
        if (backend == null) {
            backend = new GoBackend(appContext);
        }
        return backend;
    }

    private void updateState(State newState, @Nullable String errorMessage) {
        this.currentState = newState;
        this.lastErrorMessage = errorMessage;
        String serverSnapshot = this.activeServerName;
        mainHandler.post(() -> {
            for (Listener listener : listeners) {
                listener.onVpnStateChanged(newState, serverSnapshot, errorMessage);
            }
        });
    }
}
