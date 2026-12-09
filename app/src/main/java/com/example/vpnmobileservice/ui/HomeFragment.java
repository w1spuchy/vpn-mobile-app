package com.example.vpnmobileservice.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.VpnApp;
import com.example.vpnmobileservice.auth.AuthManager;
import com.example.vpnmobileservice.billing.DemoSubscriptionManager;
import com.example.vpnmobileservice.billing.SubscriptionManager;
import com.example.vpnmobileservice.data.ConnectionLogRepository;
import com.example.vpnmobileservice.data.ServerRepository;
import com.example.vpnmobileservice.model.VpnServer;
import com.example.vpnmobileservice.model.WireGuardConfigData;
import com.example.vpnmobileservice.network.NetworkMonitor;
import com.example.vpnmobileservice.network.VpnBackendClient;
import com.example.vpnmobileservice.notification.VpnNotificationHelper;
import com.example.vpnmobileservice.vpn.VpnTunnelManager;
import com.google.android.material.card.MaterialCardView;

/**
 * Главная вкладка VPN: управление реальным WireGuard-туннелем, отображение статуса и ошибок.
 */
public class HomeFragment extends Fragment implements NetworkMonitor.Listener, VpnTunnelManager.Listener {

    private AuthManager authManager;
    private ServerRepository serverRepository;
    private SubscriptionManager subscriptionManager;
    private VpnBackendClient backendClient;
    private NetworkMonitor networkMonitor;
    private VpnNotificationHelper notificationHelper;
    private VpnTunnelManager vpnTunnelManager;

    private TextView tvStatusTitle;
    private View viewStatusDot;
    private FrameLayout btnPowerOuter;
    private LinearLayout btnPowerInner;
    private ImageView ivPowerIcon;
    private TextView tvPowerLabel;
    private TextView tvPowerHint;
    private MaterialCardView cardError;
    private TextView tvErrorMessage;
    private TextView tvServerName;
    private TextView tvServerBadge;
    private TextView tvServerCountry;

    private VpnServer pendingServer;
    private WireGuardConfigData pendingConfig;

    private final ActivityResultLauncher<Intent> vpnPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (!isAdded()) {
                    return;
                }
                if (result.getResultCode() == Activity.RESULT_OK
                        && pendingServer != null
                        && pendingConfig != null) {
                    cardError.setVisibility(View.GONE);
                    vpnTunnelManager.connect(pendingServer, pendingConfig);
                } else {
                    showError(getString(R.string.err_vpn_permission_denied));
                }
                pendingServer = null;
                pendingConfig = null;
            });

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        authManager = new AuthManager(requireContext());
        serverRepository = new ServerRepository(requireContext());
        subscriptionManager = new DemoSubscriptionManager();
        backendClient = new VpnBackendClient();
        networkMonitor = VpnApp.getNetworkMonitor(requireContext());
        notificationHelper = new VpnNotificationHelper(requireContext());
        vpnTunnelManager = VpnApp.getVpnTunnelManager(requireContext());

        tvStatusTitle = view.findViewById(R.id.tvStatusTitle);
        viewStatusDot = view.findViewById(R.id.viewStatusDot);
        btnPowerOuter = view.findViewById(R.id.btnPowerOuter);
        btnPowerInner = view.findViewById(R.id.btnPowerInner);
        ivPowerIcon = view.findViewById(R.id.ivPowerIcon);
        tvPowerLabel = view.findViewById(R.id.tvPowerLabel);
        tvPowerHint = view.findViewById(R.id.tvPowerHint);
        cardError = view.findViewById(R.id.cardError);
        tvErrorMessage = view.findViewById(R.id.tvErrorMessage);
        tvServerName = view.findViewById(R.id.tvServerName);
        tvServerBadge = view.findViewById(R.id.tvServerBadge);
        tvServerCountry = view.findViewById(R.id.tvServerCountry);

        btnPowerOuter.setOnClickListener(v -> handlePowerClick());
        view.findViewById(R.id.cardSelectedServer).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_servers);
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        networkMonitor.addListener(this);
        vpnTunnelManager.addListener(this);
    }

    @Override
    public void onStop() {
        vpnTunnelManager.removeListener(this);
        networkMonitor.removeListener(this);
        super.onStop();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshServerCard();
        renderConnectionState(vpnTunnelManager.getCurrentState(), null);
    }

    @Override
    public void onNetworkAvailabilityChanged(boolean isOnline) {
        if (!isAdded()) {
            return;
        }
        if (isOnline && cardError.getVisibility() == View.VISIBLE
                && getString(R.string.err_no_network).contentEquals(tvErrorMessage.getText())) {
            cardError.setVisibility(View.GONE);
        }
        renderConnectionState(vpnTunnelManager.getCurrentState(), null);
    }

    @Override
    public void onVpnStateChanged(
            @NonNull VpnTunnelManager.State state,
            @Nullable String activeServerName,
            @Nullable String errorMessage
    ) {
        if (!isAdded()) {
            return;
        }
        renderConnectionState(state, errorMessage);
    }

    private void refreshServerCard() {
        VpnServer server = serverRepository.getSelectedServer();
        tvServerName.setText(server.getName());
        tvServerCountry.setText(server.getSubtitle());

        if (server.isCustom()) {
            tvServerBadge.setText(R.string.badge_custom);
            tvServerBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_custom_text));
            tvServerBadge.getBackground().setTint(
                    ContextCompat.getColor(requireContext(), R.color.badge_custom_bg));
        } else {
            tvServerBadge.setText(R.string.badge_free);
            tvServerBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.badge_free_text));
            tvServerBadge.getBackground().setTint(
                    ContextCompat.getColor(requireContext(), R.color.badge_free_bg));
        }
    }

    private void renderConnectionState(VpnTunnelManager.State state, @Nullable String errorMessage) {
        boolean isOnline = networkMonitor.isOnline();

        switch (state) {
            case CONNECTING:
                btnPowerOuter.setEnabled(false);
                tvStatusTitle.setText(R.string.status_connecting);
                setDotColor(R.color.vpn_connecting);
                applyPowerButtonStyle(false);
                tvPowerLabel.setText("…");
                tvPowerHint.setText(R.string.status_connecting);
                break;

            case DISCONNECTING:
                btnPowerOuter.setEnabled(false);
                tvStatusTitle.setText(R.string.status_disconnecting);
                setDotColor(R.color.vpn_connecting);
                applyPowerButtonStyle(false);
                tvPowerLabel.setText("…");
                tvPowerHint.setText(R.string.status_disconnecting);
                break;

            case CONNECTED:
                btnPowerOuter.setEnabled(true);
                cardError.setVisibility(View.GONE);
                if (!isOnline) {
                    tvStatusTitle.setText(R.string.status_no_network);
                    setDotColor(R.color.vpn_error);
                } else {
                    tvStatusTitle.setText(R.string.status_connected);
                    setDotColor(R.color.vpn_connected);
                }
                applyPowerButtonStyle(true);
                tvPowerLabel.setText("STOP");
                tvPowerHint.setText(R.string.hint_tap_to_disconnect);
                break;

            case ERROR:
                btnPowerOuter.setEnabled(true);
                tvStatusTitle.setText(R.string.status_error);
                setDotColor(R.color.vpn_error);
                applyPowerButtonStyle(false);
                tvPowerLabel.setText("START");
                tvPowerHint.setText(R.string.hint_tap_to_connect);
                if (errorMessage != null && !errorMessage.isEmpty()) {
                    showError(errorMessage);
                }
                break;

            case DISCONNECTED:
            default:
                btnPowerOuter.setEnabled(true);
                if (!isOnline) {
                    tvStatusTitle.setText(R.string.status_no_network);
                    setDotColor(R.color.vpn_error);
                } else {
                    tvStatusTitle.setText(R.string.status_disconnected);
                    setDotColor(R.color.vpn_text_secondary);
                }
                applyPowerButtonStyle(false);
                tvPowerLabel.setText("START");
                tvPowerHint.setText(R.string.hint_tap_to_connect);
                break;
        }
    }

    private void applyPowerButtonStyle(boolean connected) {
        btnPowerOuter.setBackgroundResource(connected
                ? R.drawable.bg_power_ring_connected
                : R.drawable.bg_power_ring_disconnected);
        btnPowerInner.setBackgroundResource(connected
                ? R.drawable.bg_power_button_connected
                : R.drawable.bg_power_button_disconnected);

        int contentColor = ContextCompat.getColor(
                requireContext(),
                connected ? R.color.white : R.color.vpn_text_primary
        );
        ivPowerIcon.setImageTintList(ColorStateList.valueOf(contentColor));
        tvPowerLabel.setTextColor(contentColor);
    }

    private void setDotColor(int colorRes) {
        viewStatusDot.getBackground().setTint(ContextCompat.getColor(requireContext(), colorRes));
    }

    private void handlePowerClick() {
        VpnTunnelManager.State state = vpnTunnelManager.getCurrentState();
        if (state == VpnTunnelManager.State.CONNECTED || state == VpnTunnelManager.State.CONNECTING) {
            vpnTunnelManager.disconnect();
            return;
        }

        if (!networkMonitor.isOnline()) {
            notificationHelper.notifyNetworkLost();
            showError(getString(R.string.err_no_network));
            return;
        }

        ConnectionLogRepository logRepo = new ConnectionLogRepository(requireContext());
        VpnServer server = serverRepository.getSelectedServer();
        VpnBackendClient.ProvisionResult result = backendClient.requestVpnConfiguration(
                authManager.getAccessToken(),
                subscriptionManager.hasActiveSubscription(),
                server,
                serverRepository.getConfigForServer(server.getId())
        );

        switch (result.getStatus()) {
            case AUTH_REQUIRED:
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).performLogout();
                }
                return;

            case SUBSCRIPTION_REQUIRED:
                logRepo.addLog(getString(R.string.log_connect_sub_denied, server.getName()));
                Toast.makeText(
                        requireContext(),
                        getString(R.string.err_subscription_required, server.getName()),
                        Toast.LENGTH_LONG
                ).show();
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).navigateToTab(R.id.nav_premium);
                }
                return;

            case CONFIG_MISSING:
                logRepo.addLog(getString(R.string.log_connect_cfg_missing, server.getName()));
                showError(getString(R.string.err_default_config_missing));
                return;

            case GRANTED:
                cardError.setVisibility(View.GONE);
                WireGuardConfigData wgConfig = result.getConfig();
                logRepo.addLog(getString(R.string.log_connect_check_ok, server.getName()));

                Intent prepareIntent = vpnTunnelManager.prepareVpnPermission(requireContext());
                if (prepareIntent != null) {
                    pendingServer = server;
                    pendingConfig = wgConfig;
                    vpnPermissionLauncher.launch(prepareIntent);
                } else {
                    vpnTunnelManager.connect(server, wgConfig);
                }
                break;
        }
    }

    private void showError(String message) {
        tvErrorMessage.setText(message);
        cardError.setVisibility(View.VISIBLE);
    }
}
