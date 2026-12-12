<?php

declare(strict_types=1);

namespace App\Services;

use Illuminate\Support\Facades\DB;
use InvalidArgumentException;

/**
 * Fase 05 & 08: Atomic server-side receipt settlement (SEFAZ worker / admin confirmation)
 * and first-receipt referral qualification.
 */
final class ReceiptSettlementService
{
    public const RECEIPT_BONUS_QR_XP = 45;

    public function __construct(private readonly EconomyPrecisionService $precision)
    {
    }

    /**
     * Atomically validates a PENDING fiscal receipt, credits QR-COIN + QR-XP,
     * appends immutable ledger rows, and qualifies any pending referral on 1st valid receipt.
     */
    public function settleValidatedReceipt(
        int $receiptId,
        int $purchaseAmountCents,
        ?int $merchantCashbackBps = null,
    ): array {
        if ($purchaseAmountCents <= 0) {
            throw new InvalidArgumentException('Valor da compra fiscal deve ser positivo.');
        }

        return DB::transaction(function () use ($receiptId, $purchaseAmountCents, $merchantCashbackBps): array {
            $receipt = DB::table('fiscal_receipts')
                ->where('id', $receiptId)
                ->lockForUpdate()
                ->first();

            if ($receipt === null) {
                throw new InvalidArgumentException('Nota fiscal não encontrada.');
            }

            if ($receipt->status !== 'PENDING') {
                return [
                    'receipt_id' => $receiptId,
                    'status' => (string) $receipt->status,
                    'qr_coin_awarded' => (int) $receipt->qr_coin_awarded,
                    'idempotent_replay' => true,
                ];
            }

            $rule = DB::table('economic_rule_versions')
                ->where('id', $receipt->rule_version_id)
                ->first();

            $bps = $merchantCashbackBps ?? (int) ($rule->cashback_bps ?? EconomyPrecisionService::DEFAULT_CASHBACK_BPS);
            $qrCoinAwarded = $this->precision->calculateCashbackQrCoins($purchaseAmountCents, $bps);
            $xpAwarded = self::RECEIPT_BONUS_QR_XP;

            $wallet = DB::table('wallets')
                ->where('user_id', $receipt->user_id)
                ->lockForUpdate()
                ->first();

            if ($wallet === null) {
                throw new InvalidArgumentException('Carteira do usuário não encontrada.');
            }

            $newQrCoin = (int) $wallet->qr_coin_balance + $qrCoinAwarded;
            $newQrXp = (int) $wallet->qr_xp_balance + $xpAwarded;

            DB::table('wallets')
                ->where('user_id', $receipt->user_id)
                ->update([
                    'qr_coin_balance' => $newQrCoin,
                    'qr_xp_balance' => $newQrXp,
                    'updated_at' => now(),
                ]);

            DB::table('users')
                ->where('id', $receipt->user_id)
                ->update([
                    'xp_total' => $newQrXp,
                    'updated_at' => now(),
                ]);

            DB::table('fiscal_receipts')
                ->where('id', $receiptId)
                ->update([
                    'purchase_amount_cents' => $purchaseAmountCents,
                    'status' => 'VALIDATED',
                    'qr_coin_awarded' => $qrCoinAwarded,
                ]);

            DB::table('ledger_transactions')->insert([
                [
                    'idempotency_key' => "rcp-settle:{$receiptId}:coin",
                    'user_id' => $receipt->user_id,
                    'unit_type' => 'QR_COIN',
                    'direction' => 'CREDIT',
                    'amount' => $qrCoinAwarded,
                    'balance_after' => $newQrCoin,
                    'reference_type' => 'RECEIPT_CASHBACK',
                    'reference_id' => (string) $receiptId,
                    'rule_version_id' => $receipt->rule_version_id,
                    'created_at' => now(),
                ],
                [
                    'idempotency_key' => "rcp-settle:{$receiptId}:xp",
                    'user_id' => $receipt->user_id,
                    'unit_type' => 'QR_XP',
                    'direction' => 'CREDIT',
                    'amount' => $xpAwarded,
                    'balance_after' => $newQrXp,
                    'reference_type' => 'RECEIPT_MICROINTERACTION',
                    'reference_id' => (string) $receiptId,
                    'rule_version_id' => $receipt->rule_version_id,
                    'created_at' => now(),
                ],
            ]);

            $referralQualified = $this->tryQualifyReferral((int) $receipt->user_id, $rule);

            DB::table('audit_logs')->insert([
                'actor_type' => 'SYSTEM',
                'actor_id' => null,
                'action' => 'RECEIPT_VALIDATED_SETTLED',
                'metadata_json' => json_encode([
                    'receipt_id' => $receiptId,
                    'user_id' => $receipt->user_id,
                    'purchase_amount_cents' => $purchaseAmountCents,
                    'qr_coin_awarded' => $qrCoinAwarded,
                    'referral_qualified' => $referralQualified,
                ], JSON_THROW_ON_ERROR),
                'ip_address' => null,
                'created_at' => now(),
            ]);

            return [
                'receipt_id' => $receiptId,
                'status' => 'VALIDATED',
                'qr_coin_awarded' => $qrCoinAwarded,
                'qr_xp_awarded' => $xpAwarded,
                'referral_qualified' => $referralQualified,
            ];
        });
    }

    public function rejectReceipt(int $receiptId, string $reason): void
    {
        DB::transaction(function () use ($receiptId, $reason): void {
            $receipt = DB::table('fiscal_receipts')
                ->where('id', $receiptId)
                ->lockForUpdate()
                ->first();

            if ($receipt === null || $receipt->status !== 'PENDING') {
                return;
            }

            DB::table('fiscal_receipts')
                ->where('id', $receiptId)
                ->update([
                    'status' => 'REJECTED',
                    'rejection_reason' => mb_substr($reason, 0, 255),
                ]);

            DB::table('audit_logs')->insert([
                'actor_type' => 'SYSTEM',
                'actor_id' => null,
                'action' => 'RECEIPT_REJECTED',
                'metadata_json' => json_encode([
                    'receipt_id' => $receiptId,
                    'reason' => $reason,
                ], JSON_THROW_ON_ERROR),
                'ip_address' => null,
                'created_at' => now(),
            ]);
        });
    }

    private function tryQualifyReferral(int $referredUserId, ?object $rule): bool
    {
        $referral = DB::table('referrals')
            ->where('referred_user_id', $referredUserId)
            ->where('status', 'PENDING')
            ->lockForUpdate()
            ->first();

        if ($referral === null) {
            return false;
        }

        $referredUser = DB::table('users')
            ->where('id', $referredUserId)
            ->first(['status']);
        if ($referredUser === null || $referredUser->status !== 'ACTIVE') {
            return false;
        }

        $rewardMicros = (int) ($rule->referral_usd_unit_micros ?? EconomyPrecisionService::REFERRAL_REWARD_USD_MICROS);
        $ruleId = (int) ($rule->id ?? 1);

        $referrerWallet = DB::table('wallets')
            ->where('user_id', $referral->referrer_user_id)
            ->lockForUpdate()
            ->first();

        if ($referrerWallet === null) {
            return false;
        }

        $newUsdMicros = (int) $referrerWallet->usd_unit_micros + $rewardMicros;

        DB::table('wallets')
            ->where('user_id', $referral->referrer_user_id)
            ->update([
                'usd_unit_micros' => $newUsdMicros,
                'updated_at' => now(),
            ]);

        DB::table('referrals')
            ->where('id', $referral->id)
            ->update([
                'status' => 'QUALIFIED',
                'reward_micros' => $rewardMicros,
                'qualified_at' => now(),
            ]);

        DB::table('ledger_transactions')->insert([
            'idempotency_key' => "ref-qualify:{$referral->id}",
            'user_id' => $referral->referrer_user_id,
            'unit_type' => 'USD_UNIT',
            'direction' => 'CREDIT',
            'amount' => $rewardMicros,
            'balance_after' => $newUsdMicros,
            'reference_type' => 'REFERRAL_QUALIFIED',
            'reference_id' => (string) $referral->id,
            'rule_version_id' => $ruleId,
            'created_at' => now(),
        ]);

        return true;
    }
}
