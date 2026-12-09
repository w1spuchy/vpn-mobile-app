package com.example.vpnmobileservice.network;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.data.ConnectionLogRepository;
import com.example.vpnmobileservice.notification.VpnNotificationHelper;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Отслеживает наличие реального сетевого подключения (Wi-Fi / Мобильная сеть / Ethernet, не считая сам VPN-интерфейс)
 * и отправляет локальное уведомление при потере интернета.
 */
public class NetworkMonitor {

    public interface Listener {
        void onNetworkAvailabilityChanged(boolean isOnline);
    }

    private final Context appContext;
    private final ConnectivityManager connectivityManager;
    private final VpnNotificationHelper notificationHelper;
    private final ConnectionLogRepository logRepository;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Set<Listener> listeners = new CopyOnWriteArraySet<>();
    private final Set<Network> activeUnderlyingNetworks = new CopyOnWriteArraySet<>();

    private volatile boolean isOnline = true;
    private boolean registered = false;

    private final ConnectivityManager.NetworkCallback networkCallback =
            new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(@NonNull Network network) {
                    NetworkCapabilities caps = connectivityManager != null
                            ? connectivityManager.getNetworkCapabilities(network)
                            : null;
                    if (isValidUnderlying(caps)) {
                        activeUnderlyingNetworks.add(network);
                    }
                    evaluateNetworkState(true);
                }

                @Override
                public void onLost(@NonNull Network network) {
                    activeUnderlyingNetworks.remove(network);
                    evaluateNetworkState(true);
                }

                @Override
                public void onCapabilitiesChanged(
                        @NonNull Network network,
                        @NonNull NetworkCapabilities networkCapabilities
                ) {
                    if (isValidUnderlying(networkCapabilities)) {
                        activeUnderlyingNetworks.add(network);
                    } else {
                        activeUnderlyingNetworks.remove(network);
                    }
                    evaluateNetworkState(true);
                }
            };

    public NetworkMonitor(Context context) {
        this.appContext = context.getApplicationContext();
        this.connectivityManager =
                (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        this.notificationHelper = new VpnNotificationHelper(appContext);
        this.logRepository = new ConnectionLogRepository(appContext);
    }

    /**
     * Запускает системный мониторинг состояния сети.
     */
    public synchronized void start() {
        if (registered || connectivityManager == null) {
            return;
        }
        seedInitialNetwork();
        isOnline = !activeUnderlyingNetworks.isEmpty();
        if (!isOnline) {
            notificationHelper.notifyNetworkLost();
        }
        NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build();
        try {
            connectivityManager.registerNetworkCallback(request, networkCallback);
            registered = true;
        } catch (RuntimeException ignored) {
            registered = false;
        }
    }

    public boolean isOnline() {
        if (!registered) {
            seedInitialNetwork();
        }
        return !activeUnderlyingNetworks.isEmpty() || checkActiveNetworkFallback();
    }

    public void addListener(Listener listener) {
        if (listener != null) {
            listeners.add(listener);
            boolean current = isOnline();
            isOnline = current;
            mainHandler.post(() -> listener.onNetworkAvailabilityChanged(current));
        }
    }

    public void removeListener(Listener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void seedInitialNetwork() {
        if (connectivityManager == null) {
            return;
        }
        Network active = connectivityManager.getActiveNetwork();
        if (active != null) {
            NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
            if (isValidUnderlying(caps)) {
                activeUnderlyingNetworks.add(active);
            }
        }
    }

    private boolean checkActiveNetworkFallback() {
        if (connectivityManager == null) {
            return false;
        }
        Network active = connectivityManager.getActiveNetwork();
        if (active == null) {
            return false;
        }
        return isValidUnderlying(connectivityManager.getNetworkCapabilities(active));
    }

    private static boolean isValidUnderlying(NetworkCapabilities caps) {
        return caps != null
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN);
    }

    private void evaluateNetworkState(boolean notifyTransition) {
        boolean nowOnline = !activeUnderlyingNetworks.isEmpty();
        boolean previous = this.isOnline;
        this.isOnline = nowOnline;

        if (notifyTransition && nowOnline != previous) {
            if (!nowOnline) {
                notificationHelper.notifyNetworkLost();
                logRepository.addLog(appContext.getString(R.string.log_network_lost));
            } else {
                notificationHelper.cancelNetworkLostNotification();
                logRepository.addLog(appContext.getString(R.string.log_network_restored));
            }
        }

        if (nowOnline != previous) {
            mainHandler.post(() -> {
                for (Listener listener : listeners) {
                    listener.onNetworkAvailabilityChanged(nowOnline);
                }
            });
        }
    }
}
