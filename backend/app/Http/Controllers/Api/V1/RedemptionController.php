<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use App\Services\EconomyPrecisionService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

/**
 * Fase 07 / Prep Fase 14: Solicitação de resgate bloqueada enquanto redemptions_enabled = 0,
 * com validação rigorosa de meta 500 U$-D, lockForUpdate() e idempotência.
 */
final class RedemptionController
{
    public function request(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'usd_unit_micros' => ['required', 'integer', 'min:1'],
            'payout_channel' => ['required', 'string', 'in:PIX_ARCH_PREP'],
        ]);

        $idempotencyKey = trim((string) $request->header('X-Idempotency-Key', ''));
        if ($idempotencyKey === '') {
            return response()->json([
                'status' => 'MISSING_IDEMPOTENCY_KEY',
                'message' => 'Cabeçalho X-Idempotency-Key obrigatório.',
            ], 400);
        }

        $user = $request->user();
        $requestedMicros = (int) $validated['usd_unit_micros'];
        $channel = (string) $validated['payout_channel'];

        $result = DB::transaction(function () use ($user, $requestedMicros, $channel, $idempotencyKey, $request): array {
            $existing = DB::table('redemption_requests')
                ->where('idempotency_key', $idempotencyKey)
                ->first();

            if ($existing !== null) {
                if ((int) $existing->user_id !== (int) $user->id) {
                    return ['code' => 409, 'body' => ['status' => 'IDEMPOTENCY_CONFLICT', 'message' => 'Chave de idempotência em uso.']];
                }
                return ['code' => 200, 'body' => ['status' => (string) $existing->status, 'message' => 'Solicitação de resgate já registrada.']];
            }

            $activeRule = DB::table('economic_rule_versions')
                ->whereNull('active_until')
                ->orderByDesc('id')
                ->first();

            $redemptionsEnabled = (bool) ($activeRule->redemptions_enabled ?? false);
            $goalMicros = (int) ($activeRule->redemption_goal_micros ?? EconomyPrecisionService::REDEMPTION_GOAL_USD_MICROS);
            $ruleId = (int) ($activeRule->id ?? 1);

            if (!$redemptionsEnabled) {
                return [
                    'code' => 403,
                    'body' => [
                        'status' => 'REDEMPTIONS_DISABLED',
                        'message' => 'Central de resgates ainda não habilitada operacionalmente nesta fase.',
                    ],
                ];
            }

            $lockedUser = DB::table('users')
                ->where('id', $user->id)
                ->lockForUpdate()
                ->first(['status']);
            if ($lockedUser === null || $lockedUser->status !== 'ACTIVE') {
                return ['code' => 403, 'body' => ['status' => 'ACCOUNT_NOT_ELIGIBLE', 'message' => 'Conta não elegível para resgate.']];
            }

            $wallet = DB::table('wallets')
                ->where('user_id', $user->id)
                ->lockForUpdate()
                ->first();

            if ($wallet === null || (int) $wallet->usd_unit_micros < $goalMicros || (int) $wallet->usd_unit_micros < $requestedMicros) {
                return [
                    'code' => 422,
                    'body' => [
                        'status' => 'REDEMPTION_GOAL_NOT_REACHED',
                        'message' => 'Saldo em U$-D insuficiente ou abaixo da meta de 500 U$-D.',
                    ],
                ];
            }

            $newUsdMicros = (int) $wallet->usd_unit_micros - $requestedMicros;

            DB::table('wallets')
                ->where('user_id', $user->id)
                ->update([
                    'usd_unit_micros' => $newUsdMicros,
                    'updated_at' => now(),
                ]);

            $redemptionId = DB::table('redemption_requests')->insertGetId([
                'idempotency_key' => $idempotencyKey,
                'user_id' => $user->id,
                'usd_unit_micros' => $requestedMicros,
                'payout_channel' => $channel,
                'status' => 'PENDING_REVIEW',
                'created_at' => now(),
            ]);

            DB::table('ledger_transactions')->insert([
                'idempotency_key' => "{$idempotencyKey}:debit",
                'user_id' => $user->id,
                'unit_type' => 'USD_UNIT',
                'direction' => 'DEBIT',
                'amount' => $requestedMicros,
                'balance_after' => $newUsdMicros,
                'reference_type' => 'REDEMPTION_REQUEST',
                'reference_id' => (string) $redemptionId,
                'rule_version_id' => $ruleId,
                'created_at' => now(),
            ]);

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $user->id,
                'action' => 'REDEMPTION_REQUESTED',
                'metadata_json' => json_encode([
                    'redemption_id' => $redemptionId,
                    'usd_unit_micros' => $requestedMicros,
                    'payout_channel' => $channel,
                ], JSON_THROW_ON_ERROR),
                'ip_address' => $request->ip(),
                'created_at' => now(),
            ]);

            return [
                'code' => 202,
                'body' => [
                    'status' => 'PENDING_REVIEW',
                    'message' => 'Solicitação de resgate encaminhada para revisão.',
                ],
            ];
        });

        return response()->json($result['body'], $result['code']);
    }
}
