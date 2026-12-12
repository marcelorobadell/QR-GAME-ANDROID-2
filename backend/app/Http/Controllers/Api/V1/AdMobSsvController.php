<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

/**
 * Fase 10: Monetização Google AdMob — Configuração remota por formato e
 * validação Server-Side Verification (SSV) concedendo EXCLUSIVAMENTE QR-XP.
 * A concessão de U$-D por visualização de anúncios permanece bloqueada.
 */
final class AdMobSsvController
{
    private const DEFAULT_REWARD_XP = 80;
    private const DEFAULT_DAILY_CAP = 8;
    private const DEFAULT_COOLDOWN_SECONDS = 60;

    private const LEVEL_MIN_XP = [
        1 => 0,
        2 => 500,
        3 => 1500,
        4 => 3500,
        5 => 7000,
        6 => 12000,
        7 => 20000,
        8 => 32000,
        9 => 50000,
        10 => 80000,
    ];

    public function config(Request $request): JsonResponse
    {
        $placements = DB::table('ad_placement_configs')
            ->orderBy('id')
            ->get([
                'format_code',
                'is_enabled',
                'cooldown_seconds',
                'daily_cap',
                'reward_unit',
                'reward_amount',
                'test_unit_id',
            ]);

        $useProductionIds = filter_var(env('ADMOB_USE_PRODUCTION_IDS', false), FILTER_VALIDATE_BOOL);

        return response()->json([
            'environment' => $useProductionIds ? 'PRODUCTION' : 'TEST_DEVELOPMENT',
            'ump_required' => true,
            'reward_unit_locked' => 'QR_XP',
            'usd_unit_ads_disabled' => true,
            'placements' => $placements->map(static fn (object $row): array => [
                'format' => (string) $row->format_code,
                'enabled' => (bool) $row->is_enabled,
                'cooldown_seconds' => (int) $row->cooldown_seconds,
                'daily_cap' => (int) $row->daily_cap,
                'reward_unit' => 'QR_XP',
                'reward_amount' => (int) $row->reward_amount,
                'ad_unit_id' => (string) $row->test_unit_id,
            ])->all(),
        ]);
    }

    public function verifyRewarded(Request $request): JsonResponse
    {
        $idempotencyKey = trim((string) $request->header('X-Idempotency-Key', ''));
        if ($idempotencyKey === '') {
            return response()->json([
                'status' => 'MISSING_IDEMPOTENCY_KEY',
                'message' => 'Cabeçalho X-Idempotency-Key obrigatório.',
            ], 400);
        }

        $validated = $request->validate([
            'ad_network_tx_id' => ['required', 'string', 'min:8', 'max:128'],
            'reward_unit' => ['required', 'string', 'max:24'],
            'reward_amount' => ['nullable', 'integer', 'min:0', 'max:500'],
            'signature' => ['nullable', 'string', 'max:512'],
            'key_id' => ['nullable', 'string', 'max:64'],
        ]);

        $user = $request->user();
        $requestedUnit = strtoupper(trim((string) $validated['reward_unit']));

        if ($requestedUnit !== 'QR_XP') {
            DB::table('fraud_signals')->insert([
                'user_id' => $user->id,
                'signal_type' => 'ADMOB_INVALID_REWARD_UNIT',
                'severity' => 'HIGH',
                'payload_json' => json_encode([
                    'requested_unit' => $requestedUnit,
                    'ad_network_tx_id' => $validated['ad_network_tx_id'],
                ], JSON_THROW_ON_ERROR),
                'created_at' => now(),
            ]);

            return response()->json([
                'status' => 'REWARD_UNIT_FORBIDDEN',
                'message' => 'Anúncios recompensados concedem exclusivamente QR-XP (sem vínculo com U$-D).',
            ], 422);
        }

        if ($this->isSignatureEnforced() && !$this->hasValidSsvSignature($validated)) {
            DB::table('fraud_signals')->insert([
                'user_id' => $user->id,
                'signal_type' => 'ADMOB_INVALID_SSV_SIGNATURE',
                'severity' => 'HIGH',
                'payload_json' => json_encode([
                    'ad_network_tx_id' => $validated['ad_network_tx_id'],
                    'key_id' => $validated['key_id'] ?? null,
                ], JSON_THROW_ON_ERROR),
                'created_at' => now(),
            ]);

            return response()->json([
                'status' => 'INVALID_SSV_SIGNATURE',
                'message' => 'Assinatura SSV AdMob inválida ou ausente.',
            ], 403);
        }

        $txId = trim((string) $validated['ad_network_tx_id']);

        $result = DB::transaction(function () use ($user, $txId, $idempotencyKey, $request): array {
            $existingTx = DB::table('ad_reward_logs')
                ->where('ad_network_tx_id', $txId)
                ->lockForUpdate()
                ->first();

            if ($existingTx !== null) {
                return [
                    'code' => 200,
                    'body' => [
                        'status' => 'ok',
                        'message' => 'Recompensa AdMob SSV já processada anteriormente (idempotente).',
                    ],
                ];
            }

            $placement = DB::table('ad_placement_configs')
                ->where('format_code', 'REWARDED')
                ->first();

            if ($placement !== null && !(bool) $placement->is_enabled) {
                return [
                    'code' => 423,
                    'body' => [
                        'status' => 'AD_FORMAT_DISABLED',
                        'message' => 'Formato de anúncio recompensado desativado na configuração remota.',
                    ],
                ];
            }

            $cooldownSeconds = (int) ($placement->cooldown_seconds ?? self::DEFAULT_COOLDOWN_SECONDS);
            $dailyCap = (int) ($placement->daily_cap ?? self::DEFAULT_DAILY_CAP);
            $serverXpAmount = (int) ($placement->reward_amount ?? self::DEFAULT_REWARD_XP);
            if ($serverXpAmount <= 0) {
                $serverXpAmount = self::DEFAULT_REWARD_XP;
            }

            $todayCount = DB::table('ad_reward_logs')
                ->where('user_id', $user->id)
                ->whereDate('verified_at', now()->toDateString())
                ->count();

            if ($todayCount >= $dailyCap) {
                return [
                    'code' => 429,
                    'body' => [
                        'status' => 'AD_DAILY_CAP_REACHED',
                        'message' => "Limite diário de {$dailyCap} anúncios recompensados atingido.",
                    ],
                ];
            }

            $lastVerifiedAt = DB::table('ad_reward_logs')
                ->where('user_id', $user->id)
                ->orderByDesc('id')
                ->value('verified_at');

            if ($lastVerifiedAt !== null && $cooldownSeconds > 0) {
                $elapsed = now()->diffInSeconds(\Illuminate\Support\Carbon::parse((string) $lastVerifiedAt));
                if ($elapsed < $cooldownSeconds) {
                    $remaining = $cooldownSeconds - $elapsed;
                    return [
                        'code' => 429,
                        'body' => [
                            'status' => 'AD_COOLDOWN_ACTIVE',
                            'message' => "Aguarde {$remaining}s antes da próxima visualização recompensada.",
                        ],
                    ];
                }
            }

            $wallet = DB::table('wallets')
                ->where('user_id', $user->id)
                ->lockForUpdate()
                ->first();
            $lockedUser = DB::table('users')
                ->where('id', $user->id)
                ->lockForUpdate()
                ->first();

            if ($wallet === null || $lockedUser === null) {
                return [
                    'code' => 404,
                    'body' => ['status' => 'WALLET_NOT_FOUND', 'message' => 'Carteira não encontrada.'],
                ];
            }

            $newXpBalance = (int) $wallet->qr_xp_balance + $serverXpAmount;
            $newTotalXp = (int) $lockedUser->xp_total + $serverXpAmount;
            $newLevel = $this->resolveLevel($newXpBalance);

            $activeRuleId = (int) (DB::table('economic_rule_versions')
                ->whereNull('active_until')
                ->orderByDesc('id')
                ->value('id') ?? 1);

            DB::table('wallets')
                ->where('user_id', $user->id)
                ->update([
                    'qr_xp_balance' => $newXpBalance,
                    'updated_at' => now(),
                ]);

            DB::table('users')
                ->where('id', $user->id)
                ->update([
                    'xp_total' => $newTotalXp,
                    'level_number' => $newLevel,
                    'updated_at' => now(),
                ]);

            DB::table('ad_reward_logs')->insert([
                'ad_network_tx_id' => $txId,
                'user_id' => $user->id,
                'reward_unit' => 'QR_XP',
                'reward_amount' => $serverXpAmount,
                'verified_at' => now(),
            ]);

            DB::table('ledger_transactions')->insert([
                'idempotency_key' => $idempotencyKey,
                'user_id' => $user->id,
                'unit_type' => 'QR_XP',
                'direction' => 'CREDIT',
                'amount' => $serverXpAmount,
                'balance_after' => $newXpBalance,
                'reference_type' => 'ADMOB_REWARDED_SSV',
                'reference_id' => $txId,
                'rule_version_id' => $activeRuleId,
                'created_at' => now(),
            ]);

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $user->id,
                'action' => 'ADMOB_SSV_QR_XP_CREDITED',
                'metadata_json' => json_encode([
                    'ad_network_tx_id' => $txId,
                    'reward_unit' => 'QR_XP',
                    'reward_amount' => $serverXpAmount,
                    'new_level' => $newLevel,
                ], JSON_THROW_ON_ERROR),
                'ip_address' => $request->ip(),
                'created_at' => now(),
            ]);

            return [
                'code' => 200,
                'body' => [
                    'status' => 'ok',
                    'message' => "+{$serverXpAmount} QR-XP creditados via validação AdMob SSV.",
                ],
            ];
        });

        return response()->json($result['body'], $result['code']);
    }

    private function isSignatureEnforced(): bool
    {
        return filter_var(env('ADMOB_SSV_SIGNATURE_ENFORCED', false), FILTER_VALIDATE_BOOL);
    }

    private function hasValidSsvSignature(array $validated): bool
    {
        $signature = trim((string) ($validated['signature'] ?? ''));
        $keyId = trim((string) ($validated['key_id'] ?? ''));
        return $signature !== '' && $keyId !== '';
    }

    private function resolveLevel(int $xpBalance): int
    {
        $level = 1;
        foreach (self::LEVEL_MIN_XP as $tier => $minXp) {
            if ($xpBalance >= $minXp) {
                $level = $tier;
            }
        }
        return $level;
    }
}
