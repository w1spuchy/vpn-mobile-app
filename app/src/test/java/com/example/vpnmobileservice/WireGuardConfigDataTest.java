package com.example.vpnmobileservice;

import com.example.vpnmobileservice.model.WireGuardConfigData;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Модульные тесты разбора клиентской конфигурации WireGuard.
 */
public class WireGuardConfigDataTest {

    @Test
    public void fromWireGuardConf_parsesStandardConfig() {
        String sampleConf = ""
                + "[Interface]\n"
                + "PrivateKey = TEST_PRIVATE_KEY_PLACEHOLDER\n"
                + "Address = 10.8.0.2/24, fd00::2/64\n"
                + "DNS = 1.1.1.1, 8.8.8.8\n"
                + "\n"
                + "[Peer]\n"
                + "PublicKey = TEST_PUBLIC_KEY_PLACEHOLDER\n"
                + "PresharedKey = TEST_PRESHARED_KEY_PLACEHOLDER\n"
                + "Endpoint = 203.0.113.10:51820\n"
                + "AllowedIPs = 0.0.0.0/0, ::/0\n";

        WireGuardConfigData data = WireGuardConfigData.fromWireGuardConf(sampleConf);

        assertEquals("TEST_PRIVATE_KEY_PLACEHOLDER", data.getClientPrivateKey());
        assertEquals("10.8.0.2/24", data.getClientAddress());
        assertEquals("1.1.1.1", data.getDns());
        assertEquals("TEST_PUBLIC_KEY_PLACEHOLDER", data.getServerPublicKey());
        assertEquals("TEST_PRESHARED_KEY_PLACEHOLDER", data.getPresharedKey());
        assertEquals("203.0.113.10:51820", data.getEndpoint());
        assertEquals("0.0.0.0/0", data.getAllowedIps());
        assertTrue(data.isComplete());
    }

    @Test
    public void isComplete_returnsFalseWhenFieldsMissing() {
        WireGuardConfigData empty = WireGuardConfigData.fromWireGuardConf("");
        assertFalse(empty.isComplete());

        WireGuardConfigData withoutEndpoint = new WireGuardConfigData(
                "",
                "PUB_KEY",
                "PRIV_KEY",
                "10.8.0.2/32",
                ""
        );
        assertFalse(withoutEndpoint.isComplete());
        assertEquals(WireGuardConfigData.DEFAULT_DNS, withoutEndpoint.getDns());
    }

    @Test
    public void withEndpoint_updatesEndpointWithoutLosingKeys() {
        WireGuardConfigData initial = new WireGuardConfigData(
                "192.168.1.50:51820",
                "PUB_KEY",
                "PRIV_KEY",
                "10.8.0.2/32",
                "9.9.9.9"
        );
        WireGuardConfigData updated = initial.withEndpoint("198.51.100.5:51820");

        assertEquals("198.51.100.5:51820", updated.getEndpoint());
        assertEquals("PUB_KEY", updated.getServerPublicKey());
        assertEquals("PRIV_KEY", updated.getClientPrivateKey());
        assertEquals("10.8.0.2/32", updated.getClientAddress());
        assertEquals("9.9.9.9", updated.getDns());
    }

    @Test
    public void withDns_overridesDnsServer() {
        WireGuardConfigData initial = new WireGuardConfigData(
                "203.0.113.10:51820",
                "PUB_KEY",
                "PRIV_KEY",
                "10.8.0.2/32",
                "1.1.1.1"
        );
        WireGuardConfigData updated = initial.withDns("94.140.14.14");

        assertEquals("94.140.14.14", updated.getDns());
        assertEquals("203.0.113.10:51820", updated.getEndpoint());
        assertEquals("0.0.0.0/0", updated.getAllowedIps());
    }
}
