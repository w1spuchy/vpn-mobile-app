package com.example.vpnmobileservice;

import com.example.vpnmobileservice.model.WireGuardConfigData;
import com.example.vpnmobileservice.vpn.WireGuardConfigBuilder;
import com.wireguard.config.BadConfigException;
import com.wireguard.config.Config;
import com.wireguard.crypto.KeyPair;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

/**
 * Модульные тесты сборки реального объекта {@link Config} библиотеки WireGuard.
 */
public class WireGuardConfigBuilderTest {

    @Test
    public void build_createsValidWireGuardConfigFromKeyPairs() throws Exception {
        KeyPair clientKeys = new KeyPair();
        KeyPair serverKeys = new KeyPair();
        KeyPair pskPair = new KeyPair();

        WireGuardConfigData data = new WireGuardConfigData(
                "203.0.113.10:51820",
                serverKeys.getPublicKey().toBase64(),
                clientKeys.getPrivateKey().toBase64(),
                "10.8.0.2/32",
                "1.1.1.1",
                "0.0.0.0/0",
                pskPair.getPrivateKey().toBase64()
        );

        Config config = WireGuardConfigBuilder.build(data);

        assertNotNull(config);
        assertEquals(clientKeys.getPublicKey(), config.getInterface().getKeyPair().getPublicKey());
        assertFalse(config.getPeers().isEmpty());
        assertEquals(serverKeys.getPublicKey(), config.getPeers().get(0).getPublicKey());
        assertEquals(pskPair.getPrivateKey(), config.getPeers().get(0).getPreSharedKey().orElse(null));
        assertEquals(Integer.valueOf(25), config.getPeers().get(0).getPersistentKeepalive().orElse(0));
    }

    @Test(expected = BadConfigException.class)
    public void build_throwsBadConfigExceptionOnInvalidKeys() throws Exception {
        WireGuardConfigData broken = new WireGuardConfigData(
                "203.0.113.10:51820",
                "NOT_A_VALID_BASE64_KEY",
                "ALSO_INVALID_KEY",
                "10.8.0.2/32",
                "1.1.1.1",
                "0.0.0.0/0"
        );
        WireGuardConfigBuilder.build(broken);
    }
}
