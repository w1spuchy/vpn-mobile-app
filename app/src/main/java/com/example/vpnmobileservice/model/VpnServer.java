package com.example.vpnmobileservice.model;

/**
 * Описание VPN-сервера в списке выбора.
 */
public class VpnServer {

    private final String id;
    private final String name;
    private final String subtitle;
    private final boolean paid;
    private final boolean realServer;
    private final boolean custom;

    public VpnServer(
            String id,
            String name,
            String subtitle,
            boolean paid,
            boolean realServer,
            boolean custom
    ) {
        this.id = id;
        this.name = name;
        this.subtitle = subtitle;
        this.paid = paid;
        this.realServer = realServer;
        this.custom = custom;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public boolean isPaid() {
        return paid;
    }

    public boolean isRealServer() {
        return realServer;
    }

    public boolean isCustom() {
        return custom;
    }
}
