package com.example.vpnmobileservice.billing;

/**
 * Реализация управления подпиской без подключённого платёжного шлюза:
 * статус подписки всегда неактивен, а попытка покупки возвращает ошибку оплаты.
 */
public class DemoSubscriptionManager implements SubscriptionManager {

    @Override
    public boolean hasActiveSubscription() {
        return false;
    }

    @Override
    public boolean attemptPurchase(String planName) {
        // В реальном приложении здесь вызывается платёжный SDK / запрос к серверу биллинга.
        // Поскольку платёжный сервис не подключён, оформление подписки завершается ошибкой.
        return false;
    }
}
