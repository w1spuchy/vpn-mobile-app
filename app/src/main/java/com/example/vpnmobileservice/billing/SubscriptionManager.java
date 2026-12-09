package com.example.vpnmobileservice.billing;

/**
 * Интерфейс проверки статуса подписки и попытки оформления тарифа.
 */
public interface SubscriptionManager {

    boolean hasActiveSubscription();

    boolean attemptPurchase(String planName);
}
