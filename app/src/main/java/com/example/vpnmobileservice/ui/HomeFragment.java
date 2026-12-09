package com.example.vpnmobileservice.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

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
import com.example.vpnmobileservice.network.NetworkMonitor;
import com.example.vpnmobileservice.network.VpnBackendClient;
import com.example.vpnmobileservice.notification.VpnNotificationHelper;
import com.google.android.material.card.MaterialCardView;

/**
 * Главная вкладка VPN: статус подключения и сети, круглая кнопка питания и выбранный сервер.
 */
public class HomeFragment extends Fragment implements NetworkMonitor.Listener {

    private AuthManager authManager;
    private ServerRepository serverRepository;
    private SubscriptionManager subscriptionManager;
    private VpnBackendClient backendClient;
    private NetworkMonitor networkMonitor;
    private VpnNotificationHelper notificationHelper;

    private TextView tvStatusTitle;
    private View viewStatusDot;
    private TextView tvPowerLabel;
    private TextView tvPowerHint;
    private MaterialCardView cardError;
    private TextView tvErrorMessage;
    private TextView tvServerName;
    private TextView tvServerBadge;
    private TextView tvServerCountry;
    private FrameLayout btnPowerOuter;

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

        tvStatusTitle = view.findViewById(R.id.tvStatusTitle);
        viewStatusDot = view.findViewById(R.id.viewStatusDot);
        tvPowerLabel = view.findViewById(R.id.tvPowerLabel);
        tvPowerHint = view.findViewById(R.id.tvPowerHint);
        cardError = view.findViewById(R.id.cardError);
        tvErrorMessage = view.findViewById(R.id.tvErrorMessage);
        tvServerName = view.findViewById(R.id.tvServerName);
        tvServerBadge = view.findViewById(R.id.tvServerBadge);
        tvServerCountry = view.findViewById(R.id.tvServerCountry);
        btnPowerOuter = view.findViewById(R.id.btnPowerOuter);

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
    }

    @Override
    public void onStop() {
        networkMonitor.removeListener(this);
        super.onStop();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshUi();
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
        updateStatusIndicator(isOnline);
    }

    private void refreshUi() {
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

        updateStatusIndicator(networkMonitor.isOnline());
        tvPowerLabel.setText("START");
        tvPowerHint.setText(R.string.hint_tap_to_connect);
    }

    private void updateStatusIndicator(boolean isOnline) {
        if (!isOnline) {
            tvStatusTitle.setText(R.string.status_no_network);
            viewStatusDot.getBackground().setTint(
                    ContextCompat.getColor(requireContext(), R.color.vpn_error));
        } else {
            tvStatusTitle.setText(R.string.status_disconnected);
            viewStatusDot.getBackground().setTint(
                    ContextCompat.getColor(requireContext(), R.color.vpn_text_secondary));
        }
    }

    private void handlePowerClick() {
        if (!networkMonitor.isOnline()) {
            notificationHelper.notifyNetworkLost();
            tvErrorMessage.setText(R.string.err_no_network);
            cardError.setVisibility(View.VISIBLE);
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
                tvErrorMessage.setText(R.string.err_default_config_missing);
                cardError.setVisibility(View.VISIBLE);
                return;

            case GRANTED:
                cardError.setVisibility(View.GONE);
                String activeDns = result.getConfig().getDns();
                logRepo.addLog(getString(R.string.log_connect_check_ok, server.getName()));
                Toast.makeText(
                        requireContext(),
                        getString(R.string.msg_vpn_ready_for_tunnel, activeDns),
                        Toast.LENGTH_SHORT
                ).show();
                break;
        }
    }
}
