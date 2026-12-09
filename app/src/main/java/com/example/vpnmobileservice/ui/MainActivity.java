package com.example.vpnmobileservice.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.example.vpnmobileservice.R;
import com.example.vpnmobileservice.VpnApp;
import com.example.vpnmobileservice.auth.AuthManager;
import com.example.vpnmobileservice.data.ConnectionLogRepository;
import com.example.vpnmobileservice.network.IpCheckClient;
import com.example.vpnmobileservice.notification.VpnNotificationHelper;
import com.example.vpnmobileservice.settings.AppPreferences;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.navigation.NavigationView;

import java.util.List;

/**
 * Главный контейнер приложения: верхняя панель, боковой сайдбар с настройками и нижняя навигация.
 */
public class MainActivity extends AppCompatActivity {

    private AuthManager authManager;
    private AppPreferences appPreferences;
    private ConnectionLogRepository logRepository;
    private IpCheckClient ipCheckClient;

    private DrawerLayout drawerLayout;
    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNav;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted && !VpnApp.getNetworkMonitor(this).isOnline()) {
                    new VpnNotificationHelper(this).notifyNetworkLost();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        authManager = new AuthManager(this);
        appPreferences = new AppPreferences(this);
        logRepository = new ConnectionLogRepository(this);
        ipCheckClient = new IpCheckClient();

        if (!authManager.isLoggedIn()) {
            redirectToAuth();
            return;
        }

        setContentView(R.layout.activity_main);

        drawerLayout = findViewById(R.id.drawerLayout);
        toolbar = findViewById(R.id.toolbar);
        bottomNav = findViewById(R.id.bottomNav);
        NavigationView navigationView = findViewById(R.id.navigationView);

        setSupportActionBar(toolbar);
        toolbar.setSubtitle(authManager.getCurrentLogin());
        toolbar.setNavigationOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));

        setupDrawerHeader(navigationView);
        setupDrawerMenu(navigationView);
        setupBackHandler();
        setupBottomNavigation(savedInstanceState);
        requestNotificationPermissionIfNeeded();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.top_bar_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            drawerLayout.openDrawer(GravityCompat.START);
            return true;
        }
        if (item.getItemId() == R.id.action_logout) {
            confirmLogout();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /**
     * Переключает активную вкладку нижней навигации.
     */
    public void navigateToTab(int menuItemId) {
        bottomNav.setSelectedItemId(menuItemId);
    }

    /**
     * Сбрасывает локальную авторизацию и возвращает на стартовый экран.
     */
    public void performLogout() {
        VpnApp.getVpnTunnelManager(this).disconnect();
        logRepository.addLog(getString(R.string.log_signed_out));
        authManager.logout();
        redirectToAuth();
    }

    private void setupDrawerHeader(NavigationView navigationView) {
        View headerView = navigationView.getHeaderView(0);
        if (headerView != null) {
            TextView tvDrawerUser = headerView.findViewById(R.id.tvDrawerUser);
            tvDrawerUser.setText(getString(R.string.drawer_header_subtitle, authManager.getCurrentLogin()));
        }
    }

    private void setupDrawerMenu(NavigationView navigationView) {
        navigationView.setNavigationItemSelectedListener(item -> {
            drawerLayout.closeDrawer(GravityCompat.START);
            int id = item.getItemId();
            if (id == R.id.drawer_theme) {
                showThemeDialog();
                return true;
            } else if (id == R.id.drawer_language) {
                showLanguageDialog();
                return true;
            } else if (id == R.id.drawer_dns) {
                showDnsDialog();
                return true;
            } else if (id == R.id.drawer_ip_check) {
                showIpCheckDialog();
                return true;
            } else if (id == R.id.drawer_logs) {
                showLogsDialog();
                return true;
            } else if (id == R.id.drawer_about) {
                showAboutDialog();
                return true;
            } else if (id == R.id.drawer_logout) {
                confirmLogout();
                return true;
            }
            return false;
        });
    }

    private void setupBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });
    }

    private void setupBottomNavigation(Bundle savedInstanceState) {
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                showTab(new HomeFragment(), getString(R.string.title_vpn));
                return true;
            } else if (id == R.id.nav_servers) {
                showTab(new ServersFragment(), getString(R.string.title_servers));
                return true;
            } else if (id == R.id.nav_premium) {
                showTab(new SubscriptionFragment(), getString(R.string.title_premium));
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
        } else {
            updateToolbarTitleForSelectedTab(bottomNav.getSelectedItemId());
        }
    }

    private void updateToolbarTitleForSelectedTab(int tabId) {
        if (tabId == R.id.nav_servers) {
            toolbar.setTitle(R.string.title_servers);
        } else if (tabId == R.id.nav_premium) {
            toolbar.setTitle(R.string.title_premium);
        } else {
            toolbar.setTitle(R.string.title_vpn);
        }
    }

    private void showThemeDialog() {
        String[] options = new String[]{
                getString(R.string.theme_dark),
                getString(R.string.theme_light)
        };
        int checked = appPreferences.isDarkTheme() ? 0 : 1;

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_theme_title)
                .setSingleChoiceItems(options, checked, (dialog, which) -> {
                    dialog.dismiss();
                    appPreferences.setDarkTheme(which == 0);
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showLanguageDialog() {
        String[] options = new String[]{
                getString(R.string.lang_ru),
                getString(R.string.lang_en)
        };
        int checked = AppPreferences.LANG_EN.equals(appPreferences.getLanguage()) ? 1 : 0;

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_language_title)
                .setSingleChoiceItems(options, checked, (dialog, which) -> {
                    dialog.dismiss();
                    String targetLang = (which == 1) ? AppPreferences.LANG_EN : AppPreferences.LANG_RU;
                    appPreferences.setLanguage(targetLang);
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showDnsDialog() {
        String[] labels = new String[]{
                getString(R.string.dns_option_default),
                getString(R.string.dns_option_cloudflare),
                getString(R.string.dns_option_google),
                getString(R.string.dns_option_adguard)
        };
        String[] values = new String[]{
                AppPreferences.DNS_DEFAULT,
                AppPreferences.DNS_CLOUDFLARE,
                AppPreferences.DNS_GOOGLE,
                AppPreferences.DNS_ADGUARD
        };

        String current = appPreferences.getDnsMode();
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current)) {
                checked = i;
                break;
            }
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_dns_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    appPreferences.setDnsMode(values[which]);
                    logRepository.addLog(getString(R.string.log_dns_changed, labels[which]));
                    Toast.makeText(
                            this,
                            getString(R.string.msg_dns_updated, labels[which]),
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showIpCheckDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_ip_check, null);
        TextView tvIpTransport = view.findViewById(R.id.tvIpTransport);
        TextView tvIpResult = view.findViewById(R.id.tvIpResult);
        MaterialButton btnRunIpCheck = view.findViewById(R.id.btnRunIpCheck);

        IpCheckClient.TransportType transport = ipCheckClient.detectTransport(this);
        tvIpTransport.setText(getString(R.string.ip_network_type_label, formatTransport(transport)));

        btnRunIpCheck.setOnClickListener(v -> {
            IpCheckClient.TransportType nowTransport = ipCheckClient.detectTransport(this);
            tvIpTransport.setText(getString(R.string.ip_network_type_label, formatTransport(nowTransport)));
            tvIpResult.setText(R.string.ip_checking);
            btnRunIpCheck.setEnabled(false);

            ipCheckClient.fetchPublicIp(new IpCheckClient.IpCheckCallback() {
                @Override
                public void onSuccess(IpCheckClient.IpInfo info) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    btnRunIpCheck.setEnabled(true);
                    String unknown = getString(R.string.ip_unknown_value);
                    String loc = info.getLocation().isEmpty() ? unknown : info.getLocation();
                    String org = info.getOrg().isEmpty() ? unknown : info.getOrg();
                    tvIpResult.setText(getString(R.string.ip_result_format, info.getIp(), loc, org));
                }

                @Override
                public void onError(String errorMessage) {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    btnRunIpCheck.setEnabled(true);
                    tvIpResult.setText(getString(R.string.ip_error_format, errorMessage));
                }
            });
        });

        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_ip_title)
                .setView(view)
                .setPositiveButton(R.string.btn_close, null)
                .show();
    }

    private String formatTransport(IpCheckClient.TransportType type) {
        switch (type) {
            case VPN:
                return getString(R.string.transport_vpn);
            case WIFI:
                return getString(R.string.transport_wifi);
            case CELLULAR:
                return getString(R.string.transport_cellular);
            case OTHER:
                return getString(R.string.transport_other);
            case NONE:
            default:
                return getString(R.string.transport_none);
        }
    }

    private void showLogsDialog() {
        List<String> logs = logRepository.getLogs();
        String content;
        if (logs.isEmpty()) {
            content = getString(R.string.logs_empty);
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < logs.size(); i++) {
                if (i > 0) {
                    sb.append("\n\n");
                }
                sb.append(logs.get(i));
            }
            content = sb.toString();
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_logs_title)
                .setMessage(content)
                .setPositiveButton(R.string.btn_close, null);

        if (!logs.isEmpty()) {
            builder.setNeutralButton(R.string.btn_clear_logs, (d, w) -> {
                logRepository.clearLogs();
                Toast.makeText(this, R.string.msg_logs_cleared, Toast.LENGTH_SHORT).show();
            });
        }
        builder.show();
    }

    private void showAboutDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.about_title)
                .setMessage(R.string.about_message)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_msg)
                .setPositiveButton(R.string.action_logout, (d, w) -> performLogout())
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void redirectToAuth() {
        Intent intent = new Intent(this, RegisterActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showTab(@NonNull Fragment fragment, @NonNull String title) {
        toolbar.setTitle(title);
        toolbar.setSubtitle(authManager.getCurrentLogin());
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }
}
