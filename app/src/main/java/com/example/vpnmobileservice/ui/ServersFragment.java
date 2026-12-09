package com.example.vpnmobileservice.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.VpnApp;
import com.example.vpnmobileservice.auth.AuthManager;
import com.example.vpnmobileservice.billing.DemoSubscriptionManager;
import com.example.vpnmobileservice.billing.SubscriptionManager;
import com.example.vpnmobileservice.data.ConnectionLogRepository;
import com.example.vpnmobileservice.data.ServerRepository;
import com.example.vpnmobileservice.model.VpnServer;
import com.example.vpnmobileservice.model.WireGuardConfigData;
import com.example.vpnmobileservice.network.VpnBackendClient;
import com.google.android.material.textfield.TextInputEditText;

/**
 * Вкладка списка серверов, проверки подписки и добавления пользовательского WireGuard-сервера.
 */
public class ServersFragment extends Fragment implements ServerAdapter.OnServerActionListener {

    private AuthManager authManager;
    private ServerRepository serverRepository;
    private SubscriptionManager subscriptionManager;
    private VpnBackendClient backendClient;
    private ServerAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_servers, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        authManager = new AuthManager(requireContext());
        serverRepository = new ServerRepository(requireContext());
        subscriptionManager = new DemoSubscriptionManager();
        backendClient = new VpnBackendClient();

        RecyclerView rvServers = view.findViewById(R.id.rvServers);
        rvServers.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ServerAdapter(
                serverRepository.getServers(),
                serverRepository.getSelectedServer().getId(),
                subscriptionManager.hasActiveSubscription(),
                this
        );
        rvServers.setAdapter(adapter);

        view.findViewById(R.id.btnAddCustomServer).setOnClickListener(v -> showAddServerDialog());
    }

    @Override
    public void onResume() {
        super.onResume();
        reloadServers();
    }

    @Override
    public void onServerClick(VpnServer server) {
        VpnBackendClient.ProvisionResult check = backendClient.requestVpnConfiguration(
                authManager.getAccessToken(),
                subscriptionManager.hasActiveSubscription(),
                server,
                serverRepository.getConfigForServer(server.getId())
        );

        if (check.getStatus() == VpnBackendClient.Status.AUTH_REQUIRED) {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).performLogout();
            }
            return;
        }

        if (check.getStatus() == VpnBackendClient.Status.SUBSCRIPTION_REQUIRED) {
            new ConnectionLogRepository(requireContext())
                    .addLog(getString(R.string.log_connect_sub_denied, server.getName()));
            Toast.makeText(
                    requireContext(),
                    getString(R.string.err_subscription_required, server.getName()),
                    Toast.LENGTH_LONG
            ).show();
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_premium);
            }
            return;
        }

        String previousId = serverRepository.getSelectedServer().getId();
        serverRepository.setSelectedServerId(server.getId());
        if (!server.getId().equals(previousId)
                && VpnApp.getVpnTunnelManager(requireContext()).isTunnelActiveOrConnecting()) {
            VpnApp.getVpnTunnelManager(requireContext()).disconnect();
        }
        new ConnectionLogRepository(requireContext())
                .addLog(getString(R.string.log_server_selected, server.getName()));
        reloadServers();
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navigateToTab(R.id.nav_home);
        }
    }

    @Override
    public void onDeleteCustomServer(VpnServer server) {
        if (server.getId().equals(VpnApp.getVpnTunnelManager(requireContext()).getActiveServerId())) {
            VpnApp.getVpnTunnelManager(requireContext()).disconnect();
        }
        serverRepository.deleteCustomServer(server.getId());
        new ConnectionLogRepository(requireContext())
                .addLog(getString(R.string.log_custom_server_deleted, server.getName()));
        reloadServers();
        Toast.makeText(requireContext(), R.string.msg_custom_server_deleted, Toast.LENGTH_SHORT).show();
    }

    private void reloadServers() {
        adapter.updateData(
                serverRepository.getServers(),
                serverRepository.getSelectedServer().getId(),
                subscriptionManager.hasActiveSubscription()
        );
    }

    private void showAddServerDialog() {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_wg_config, null);

        TextInputEditText etServerName = dialogView.findViewById(R.id.etServerName);
        TextInputEditText etRawConf = dialogView.findViewById(R.id.etRawConf);
        TextInputEditText etEndpoint = dialogView.findViewById(R.id.etEndpoint);
        TextInputEditText etClientAddress = dialogView.findViewById(R.id.etClientAddress);
        TextInputEditText etServerPublicKey = dialogView.findViewById(R.id.etServerPublicKey);
        TextInputEditText etClientPrivateKey = dialogView.findViewById(R.id.etClientPrivateKey);
        TextInputEditText etDns = dialogView.findViewById(R.id.etDns);
        etDns.setText(WireGuardConfigData.DEFAULT_DNS);

        dialogView.findViewById(R.id.btnParseConf).setOnClickListener(v -> {
            String rawConf = textOf(etRawConf);
            if (rawConf.trim().isEmpty()) {
                Toast.makeText(requireContext(), R.string.msg_conf_parse_empty, Toast.LENGTH_SHORT).show();
                return;
            }
            WireGuardConfigData parsed = WireGuardConfigData.fromWireGuardConf(rawConf);
            etEndpoint.setText(parsed.getEndpoint());
            etClientAddress.setText(parsed.getClientAddress());
            etServerPublicKey.setText(parsed.getServerPublicKey());
            etClientPrivateKey.setText(parsed.getClientPrivateKey());
            etDns.setText(parsed.getDns());
            Toast.makeText(requireContext(), R.string.msg_conf_parsed, Toast.LENGTH_SHORT).show();
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_add_server_title)
                .setView(dialogView)
                .setPositiveButton(R.string.btn_save, null)
                .setNegativeButton(R.string.btn_cancel, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = textOf(etServerName).trim();
            WireGuardConfigData config = new WireGuardConfigData(
                    textOf(etEndpoint),
                    textOf(etServerPublicKey),
                    textOf(etClientPrivateKey),
                    textOf(etClientAddress),
                    textOf(etDns)
            );
            if (name.isEmpty() || !config.isComplete()) {
                Toast.makeText(requireContext(), R.string.err_custom_server_fields, Toast.LENGTH_SHORT).show();
                return;
            }
            VpnServer created = serverRepository.addCustomServer(name, config);
            new ConnectionLogRepository(requireContext())
                    .addLog(getString(R.string.log_custom_server_added, created.getName()));
            reloadServers();
            Toast.makeText(requireContext(), R.string.msg_custom_server_added, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        }));

        dialog.show();
    }

    private static String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }
}
