<?php

declare(strict_types=1);

namespace App\Services;

use InvalidArgumentException;

/**
 * Exact integer / BCMath virtual economy calculator.
 * Floating-point math is strictly forbidden for balances, rates, and conversions.
 */
final class EconomyPrecisionService
{
    public const RULE_VERSION = 'v1.0';
    public const DEFAULT_CASHBACK_BPS = 200; // 2.00%
    public const QR_COIN_PER_USD_UNIT = 100_000;
    public const MICROS_PER_USD_UNIT = 1_000_000;
    public const REFERRAL_REWARD_USD_MICROS = 5_000_000;
    public const REDEMPTION_GOAL_USD_MICROS = 500_000_000;

    public function calculateCashbackQrCoins(int $purchaseAmountCents, int $cashbackBps = self::DEFAULT_CASHBACK_BPS): int
    {
        if ($purchaseAmountCents <= 0 || $cashbackBps <= 0) {
            return 0;
        }

        // Exact integer/BCMath truncation equivalent to RoundingMode.DOWN:
        // floor((purchaseAmountCents * cashbackBps) / 10_000) * 10
        $numerator = bcmul((string) $purchaseAmountCents, (string) $cashbackBps, 0);
        $base = bcdiv($numerator, '10000', 0);
        $qrCoins = (int) bcmul($base, '10', 0);

        return max(10, $qrCoins);
    }

    public function convertQrCoinToUsdMicros(int $qrCoinsToConvert, int $qrCoinPerUsdUnit = self::QR_COIN_PER_USD_UNIT): int
    {
        if ($qrCoinsToConvert <= 0 || $qrCoinPerUsdUnit <= 0) {
            throw new InvalidArgumentException('Valores de conversão devem ser positivos.');
        }

        $numerator = bcmul((string) $qrCoinsToConvert, (string) self::MICROS_PER_USD_UNIT, 0);
        return (int) bcdiv($numerator, (string) $qrCoinPerUsdUnit, 0);
    }
}
