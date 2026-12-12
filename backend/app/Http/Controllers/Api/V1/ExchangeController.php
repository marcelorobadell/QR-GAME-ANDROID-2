<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use App\Services\EconomyPrecisionService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use InvalidArgumentException;

final class ExchangeController
{
    public function __construct(private readonly EconomyPrecisionService $precision)
    {
    }

    public function simulate(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'qr_coin_amount' => ['required', 'integer', 'min:1'],
        ]);

        $activeRule = DB::table('economic_rule_versions')
            ->whereNull('active_until')
            ->orderByDesc('id')
            ->first();

        $ratePerUsd = (int) ($activeRule->qr_coin_per_usd_unit ?? EconomyPrecisionService::QR_COIN_PER_USD_UNIT);
        $ruleTag = (string) ($activeRule->version_tag ?? EconomyPrecisionService::RULE_VERSION);
        $qrCoinAmount = (int) $validated['qr_coin_amount'];

        try {
            $usdMicros = $this->precision->convertQrCoinToUsdMicros($qrCoinAmount, $ratePerUsd);
        } catch (InvalidArgumentException $e) {
            return response()->json(['status' => 'INVALID_AMOUNT', 'message' => $e->getMessage()], 422);
        }

        return response()->json([
            'qr_coin_amount' => $qrCoinAmount,
            'usd_micros_estimated' => $usdMicros,
            'qr_coin_per_usd_unit' => $ratePerUsd,
            'rule_version' => $ruleTag,
        ]);
    }

    public function convert(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'qr_coin_amount' => ['required', 'integer', 'min:1'],
            'expected_rule_version' => ['required', 'string', 'max:24'],
        ]);

        $idempotencyKey = trim((string) $request->header('X-Idempotency-Key', ''));
        if ($idempotencyKey === '') {
            return response()->json([
                'status' => 'MISSING_IDEMPOTENCY_KEY',
                'message' => 'Cabeçalho X-Idempotency-Key obrigatório.',
            ], 400);
        }

        $user = $request->user();
        $qrCoinAmount = (int) $validated['qr_coin_amount'];

        $result = DB::transaction(function () use ($user, $qrCoinAmount, $validated, $idempotencyKey, $request): array {
            $existingConversion = DB::table('conversions')
                ->where('idempotency_key', $idempotencyKey)
                ->first();

            if ($existingConversion !== null) {
                if ((int) $existingConversion->user_id !== (int) $user->id) {
                    return ['code' => 409, 'body' => ['status' => 'IDEMPOTENCY_CONFLICT', 'message' => 'Chave de idempotência em uso.']];
                }
                $wallet = DB::table('wallets')->where('user_id', $user->id)->first();
                return ['code' => 200, 'body' => $this->formatConversionResponse($existingConversion, $wallet, $validated['expected_rule_version'])];
            }

            $activeRule = DB::table('economic_rule_versions')
                ->whereNull('active_until')
                ->orderByDesc('id')
                ->first();

            if ($activeRule === null || $activeRule->version_tag !== $validated['expected_rule_version']) {
                return ['code' => 409, 'body' => ['status' => 'RULE_VERSION_MISMATCH', 'message' => 'Versão econômica desatualizada; recarregue os parâmetros.']];
            }

            $ratePerUsd = (int) $activeRule->qr_coin_per_usd_unit;
            $usdMicrosCredited = $this->precision->convertQrCoinToUsdMicros($qrCoinAmount, $ratePerUsd);
            if ($usdMicrosCredited <= 0) {
                return ['code' => 422, 'body' => ['status' => 'CONVERSION_TOO_SMALL', 'message' => 'Quantidade insuficiente para gerar créditos U$-D inteiros.']];
            }

            $wallet = DB::table('wallets')
                ->where('user_id', $user->id)
                ->lockForUpdate()
                ->first();

            if ($wallet === null || (int) $wallet->qr_coin_balance < $qrCoinAmount) {
                return ['code' => 422, 'body' => ['status' => 'INSUFFICIENT_QR_COIN', 'message' => 'Saldo de QR-COIN insuficiente.']];
            }

            $newQrCoin = (int) $wallet->qr_coin_balance - $qrCoinAmount;
            $newUsdMicros = (int) $wallet->usd_unit_micros + $usdMicrosCredited;

            DB::table('wallets')
                ->where('user_id', $user->id)
                ->update([
                    'qr_coin_balance' => $newQrCoin,
                    'usd_unit_micros' => $newUsdMicros,
                    'updated_at' => now(),
                ]);

            $conversionId = DB::table('conversions')->insertGetId([
                'idempotency_key' => $idempotencyKey,
                'user_id' => $user->id,
                'qr_coin_spent' => $qrCoinAmount,
                'usd_unit_credited_micros' => $usdMicrosCredited,
                'rate_snapshot' => "{$ratePerUsd} QR-COIN = 1 U\$-D",
                'rule_version_id' => $activeRule->id,
                'created_at' => now(),
            ]);

            DB::table('ledger_transactions')->insert([
                [
                    'idempotency_key' => "{$idempotencyKey}:debit",
                    'user_id' => $user->id,
                    'unit_type' => 'QR_COIN',
                    'direction' => 'DEBIT',
                    'amount' => $qrCoinAmount,
                    'balance_after' => $newQrCoin,
                    'reference_type' => 'EXCHANGE_CONVERSION',
                    'reference_id' => (string) $conversionId,
                    'rule_version_id' => $activeRule->id,
                    'created_at' => now(),
                ],
                [
                    'idempotency_key' => "{$idempotencyKey}:credit",
                    'user_id' => $user->id,
                    'unit_type' => 'USD_UNIT',
                    'direction' => 'CREDIT',
                    'amount' => $usdMicrosCredited,
                    'balance_after' => $newUsdMicros,
                    'reference_type' => 'EXCHANGE_CONVERSION',
                    'reference_id' => (string) $conversionId,
                    'rule_version_id' => $activeRule->id,
                    'created_at' => now(),
                ],
            ]);

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $user->id,
                'action' => 'QR_COIN_CONVERTED',
                'metadata_json' => json_encode([
                    'conversion_id' => $conversionId,
                    'qr_coin_spent' => $qrCoinAmount,
                    'usd_unit_credited_micros' => $usdMicrosCredited,
                    'rule_version' => $activeRule->version_tag,
                ], JSON_THROW_ON_ERROR),
                'ip_address' => $request->ip(),
                'created_at' => now(),
            ]);

            $updatedWallet = (object) [
                'qr_coin_balance' => $newQrCoin,
                'usd_unit_micros' => $newUsdMicros,
                'qr_xp_balance' => (int) $wallet->qr_xp_balance,
            ];

            $conversionRecord = (object) [
                'id' => $conversionId,
                'qr_coin_spent' => $qrCoinAmount,
                'usd_unit_credited_micros' => $usdMicrosCredited,
            ];

            return [
                'code' => 200,
                'body' => $this->formatConversionResponse(
                    $conversionRecord,
                    $updatedWallet,
                    (string) $activeRule->version_tag,
                    (int) $activeRule->redemption_goal_micros,
                    (bool) $activeRule->redemptions_enabled,
                ),
            ];
        });

        return response()->json($result['body'], $result['code']);
    }

    private function formatConversionResponse(
        object $conversion,
        ?object $wallet,
        string $ruleTag,
        int $goalMicros = EconomyPrecisionService::REDEMPTION_GOAL_USD_MICROS,
        bool $redemptionsEnabled = false,
    ): array {
        $usdMicros = (int) ($wallet->usd_unit_micros ?? 0);

        return [
            'conversion_id' => (string) $conversion->id,
            'qr_coin_spent' => (int) $conversion->qr_coin_spent,
            'usd_micros_credited' => (int) $conversion->usd_unit_credited_micros,
            'wallet' => [
                'qr_coin_balance' => (int) ($wallet->qr_coin_balance ?? 0),
                'usd_unit_micros' => $usdMicros,
                'qr_xp_balance' => (int) ($wallet->qr_xp_balance ?? 0),
                'pending_qr_coin' => 0,
                'rule_version' => $ruleTag,
                'redemption_unlocked' => $redemptionsEnabled && $usdMicros >= $goalMicros,
            ],
        ];
    }
}
