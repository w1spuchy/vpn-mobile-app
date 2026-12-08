package com.example.vpnmobileservice;

import com.example.vpnmobileservice.model.VpnServer;
import com.example.vpnmobileservice.model.WireGuardConfigData;
import com.example.vpnmobileservice.network.VpnBackendClient;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

/**
 * Модульные тесты проверки авторизации, подписки и выдачи параметров VPN.
 */
public class VpnBackendClientTest {

    private final VpnBackendClient client = new VpnBackendClient();
    private final WireGuardConfigData validConfig = new WireGuardConfigData(
            "203.0.113.10:51820",
            "SERVER_PUB_KEY",
            "CLIENT_PRIV_KEY",
            "10.8.0.2/32",
            "1.1.1.1",
            "0.0.0.0/0"
    );

    @Test
    public void requestVpnConfiguration_requiresAuthWhenTokenMissing() {
        VpnServer freeServer = new VpnServer("default_wg", "Нидерланды", "Основной", false, true, false);
        VpnBackendClient.ProvisionResult result =
                client.requestVpnConfiguration("", false, freeServer, validConfig);

        assertEquals(VpnBackendClient.Status.AUTH_REQUIRED, result.getStatus());
        assertNull(result.getConfig());
    }

    @Test
    public void requestVpnConfiguration_requiresSubscriptionForPaidServer() {
        VpnServer paidServer = new VpnServer("pro_de", "Германия", "Франкфурт", true, false, false);
        VpnBackendClient.ProvisionResult result =
                client.requestVpnConfiguration("local_token_123", false, paidServer, validConfig);

        assertEquals(VpnBackendClient.Status.SUBSCRIPTION_REQUIRED, result.getStatus());
        assertNull(result.getConfig());
    }

    @Test
    public void requestVpnConfiguration_returnsConfigMissingWhenEnvIncomplete() {
        VpnServer freeServer = new VpnServer("default_wg", "Нидерланды", "Основной", false, true, false);
        WireGuardConfigData emptyConfig = new WireGuardConfigData("", "", "", "", "");

        VpnBackendClient.ProvisionResult result =
                client.requestVpnConfiguration("local_token_123", false, freeServer, emptyConfig);

        assertEquals(VpnBackendClient.Status.CONFIG_MISSING, result.getStatus());
    }

    @Test
    public void requestVpnConfiguration_grantsFreeServerWithValidConfig() {
        VpnServer freeServer = new VpnServer("default_wg", "Нидерланды", "Основной", false, true, false);

        VpnBackendClient.ProvisionResult result =
                client.requestVpnConfiguration("local_token_123", false, freeServer, validConfig);

        assertEquals(VpnBackendClient.Status.GRANTED, result.getStatus());
        assertNotNull(result.getConfig());
        assertEquals("203.0.113.10:51820", result.getConfig().getEndpoint());
    }
}
