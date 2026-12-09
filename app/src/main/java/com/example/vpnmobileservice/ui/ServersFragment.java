package com.example.vpnmobileservice.ui;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
import com.example.vpnmobileservice.vpn.WireGuardConfigBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.wireguard.config.BadConfigException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Вкладка списка серверов, проверки подписки и добавления/импорта пользовательского WireGuard-сервера.
 */
public class ServersFragment extends Fragment implements ServerAdapter.OnServerActionListener {

    private static final int MAX_CONF_FILE_BYTES = 64 * 1024;

    private AuthManager authManager;
    private ServerRepository serverRepository;
    private SubscriptionManager subscriptionManager;
    private VpnBackendClient backendClient;
    private ServerAdapter adapter;

    @Nullable
    private AddServerDialogRefs activeDialogRefs;

    private final ActivityResultLauncher<String[]> confFilePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::handleConfFilePicked);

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

        AddServerDialogRefs refs = new AddServerDialogRefs(dialogView);
        refs.etDns.setText(WireGuardConfigData.DEFAULT_DNS);
        this.activeDialogRefs = refs;

        dialogView.findViewById(R.id.btnImportConfFile).setOnClickListener(v ->
                confFilePickerLauncher.launch(new String[]{"*/*"}));

        dialogView.findViewById(R.id.btnParseConf).setOnClickListener(v -> {
            String rawConf = textOf(refs.etRawConf);
            if (rawConf.trim().isEmpty()) {
                Toast.makeText(requireContext(), R.string.msg_conf_parse_empty, Toast.LENGTH_SHORT).show();
                return;
            }
            applyParsedConfToFields(refs, WireGuardConfigData.fromWireGuardConf(rawConf));
            Toast.makeText(requireContext(), R.string.msg_conf_parsed, Toast.LENGTH_SHORT).show();
        });

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.dialog_add_server_title)
                .setView(dialogView)
                .setPositiveButton(R.string.btn_save, null)
                .setNegativeButton(R.string.btn_cancel, null)
                .create();

        dialog.setOnDismissListener(d -> activeDialogRefs = null);

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            WireGuardConfigData config = buildConfigFromFields(refs);

            // Если пользователь вставил текст .conf и сразу нажал «Добавить», разбираем текст автоматически.
            if (!config.isComplete() && !textOf(refs.etRawConf).trim().isEmpty()) {
                WireGuardConfigData parsed = WireGuardConfigData.fromWireGuardConf(textOf(refs.etRawConf));
                applyParsedConfToFields(refs, parsed);
                config = buildConfigFromFields(refs);
            }

            if (!config.isComplete()) {
                Toast.makeText(requireContext(), R.string.err_custom_server_fields, Toast.LENGTH_SHORT).show();
                return;
            }

            String name = textOf(refs.etServerName).trim();
            if (name.isEmpty()) {
                name = defaultNameFromEndpoint(config.getEndpoint());
            }

            // Проверяем корректность ключей, CIDR-адреса и IP:порт через парсер библиотеки WireGuard до сохранения.
            try {
                WireGuardConfigBuilder.build(config);
            } catch (BadConfigException | IOException | IllegalArgumentException e) {
                Toast.makeText(requireContext(), R.string.err_vpn_bad_config, Toast.LENGTH_LONG).show();
                return;
            }

            if (VpnApp.getVpnTunnelManager(requireContext()).isTunnelActiveOrConnecting()) {
                VpnApp.getVpnTunnelManager(requireContext()).disconnect();
            }

            VpnServer created = serverRepository.addCustomServer(name, config);
            new ConnectionLogRepository(requireContext())
                    .addLog(getString(R.string.log_custom_server_added, created.getName()));
            reloadServers();
            Toast.makeText(requireContext(), R.string.msg_custom_server_added, Toast.LENGTH_SHORT).show();
            dialog.dismiss();

            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_home);
            }
        }));

        dialog.show();
    }

    private void handleConfFilePicked(@Nullable Uri uri) {
        if (uri == null || !isAdded() || activeDialogRefs == null) {
            return;
        }
        try {
            String content = readTextFromUri(uri);
            WireGuardConfigData parsed = WireGuardConfigData.fromWireGuardConf(content);
            activeDialogRefs.etRawConf.setText(content);
            applyParsedConfToFields(activeDialogRefs, parsed);

            if (textOf(activeDialogRefs.etServerName).trim().isEmpty()) {
                String suggestedName = extractServerNameFromUri(uri);
                if (!suggestedName.isEmpty()) {
                    activeDialogRefs.etServerName.setText(suggestedName);
                }
            }
            Toast.makeText(requireContext(), R.string.msg_conf_file_loaded, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(requireContext(), R.string.err_conf_file_read, Toast.LENGTH_SHORT).show();
        }
    }

    private String readTextFromUri(Uri uri) throws IOException {
        try (InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            if (in == null) {
                throw new IOException("Null stream");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_CONF_FILE_BYTES) {
                    throw new IOException("File too large");
                }
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private String extractServerNameFromUri(Uri uri) {
        try (Cursor cursor = requireContext().getContentResolver()
                .query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameIdx >= 0) {
                    String fileName = cursor.getString(nameIdx);
                    if (fileName != null) {
                        String trimmed = fileName.trim();
                        if (trimmed.toLowerCase().endsWith(".conf")) {
                            trimmed = trimmed.substring(0, trimmed.length() - 5);
                        }
                        return trimmed.trim();
                    }
                }
            }
        } catch (RuntimeException ignored) {
        }
        return "";
    }

    private static void applyParsedConfToFields(AddServerDialogRefs refs, WireGuardConfigData parsed) {
        refs.etEndpoint.setText(parsed.getEndpoint());
        refs.etClientAddress.setText(parsed.getClientAddress());
        refs.etServerPublicKey.setText(parsed.getServerPublicKey());
        refs.etClientPrivateKey.setText(parsed.getClientPrivateKey());
        refs.etPresharedKey.setText(parsed.getPresharedKey());
        refs.etDns.setText(parsed.getDns());
        refs.parsedAllowedIps = parsed.getAllowedIps();
    }

    private static WireGuardConfigData buildConfigFromFields(AddServerDialogRefs refs) {
        return new WireGuardConfigData(
                textOf(refs.etEndpoint),
                textOf(refs.etServerPublicKey),
                textOf(refs.etClientPrivateKey),
                textOf(refs.etClientAddress),
                textOf(refs.etDns),
                refs.parsedAllowedIps,
                textOf(refs.etPresharedKey)
        );
    }

    private String defaultNameFromEndpoint(String endpoint) {
        int colon = endpoint.indexOf(':');
        String host = colon > 0 ? endpoint.substring(0, colon).trim() : endpoint.trim();
        return host.isEmpty() ? getString(R.string.server_custom_fallback) : "WG " + host;
    }

    private static String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    private static class AddServerDialogRefs {
        final TextInputEditText etServerName;
        final TextInputEditText etRawConf;
        final TextInputEditText etEndpoint;
        final TextInputEditText etClientAddress;
        final TextInputEditText etServerPublicKey;
        final TextInputEditText etClientPrivateKey;
        final TextInputEditText etPresharedKey;
        final TextInputEditText etDns;
        String parsedAllowedIps = WireGuardConfigData.DEFAULT_ALLOWED_IPS;

        AddServerDialogRefs(View dialogView) {
            etServerName = dialogView.findViewById(R.id.etServerName);
            etRawConf = dialogView.findViewById(R.id.etRawConf);
            etEndpoint = dialogView.findViewById(R.id.etEndpoint);
            etClientAddress = dialogView.findViewById(R.id.etClientAddress);
            etServerPublicKey = dialogView.findViewById(R.id.etServerPublicKey);
            etClientPrivateKey = dialogView.findViewById(R.id.etClientPrivateKey);
            etPresharedKey = dialogView.findViewById(R.id.etPresharedKey);
            etDns = dialogView.findViewById(R.id.etDns);
        }
    }
}
