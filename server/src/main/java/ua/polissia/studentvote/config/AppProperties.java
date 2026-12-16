package ua.polissia.studentvote.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Налаштування застосунку (application.yml, префікс app).
 *
 * @param allowedEmailDomain домен університетської пошти, з якого дозволено вхід
 * @param otpTtlMinutes      строк дії коду підтвердження
 * @param otpMaxAttempts     кількість спроб введення коду
 * @param sessionTtlHours    строк дії сесії
 * @param demoMode           демонстраційний режим: імітатори Дії/BankID, код OTP у відповіді, тестові дані
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String allowedEmailDomain,
        int otpTtlMinutes,
        int otpMaxAttempts,
        int sessionTtlHours,
        boolean demoMode) {
}
