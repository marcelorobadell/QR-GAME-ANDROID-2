<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

/**
 * Fase 09: Missões, Níveis (01–10) e Conquistas orientados por eventos reais.
 * Valores de QR-XP vêm exclusivamente do banco no servidor (jamais do cliente).
 */
final class GamificationController
{
    private const LEVEL_THRESHOLDS = [
        1 => ['name' => 'Bronze', 'min_xp' => 0, 'perk' => 'Acesso ao ecossistema básico'],
        2 => ['name' => 'Prata', 'min_xp' => 500, 'perk' => 'Desbloqueia molduras Prata'],
        3 => ['name' => 'Ouro', 'min_xp' => 1500, 'perk' => 'Bônus de QR-XP em missões'],
        4 => ['name' => 'Platina', 'min_xp' => 3500, 'perk' => 'Prioridade em campanhas sazonais'],
        5 => ['name' => 'Diamante', 'min_xp' => 7000, 'perk' => 'Emblema cristalino animado'],
        6 => ['name' => 'Elite', 'min_xp' => 12000, 'perk' => 'Personalização Cyber Elite'],
        7 => ['name' => 'Lendário', 'min_xp' => 20000, 'perk' => 'Aura holográfica de perfil'],
        8 => ['name' => 'Mestre', 'min_xp' => 32000, 'perk' => 'Estatísticas avançadas de consumo'],
        9 => ['name' => 'Imperial', 'min_xp' => 50000, 'perk' => 'Distintivo Imperial exclusivo'],
        10 => ['name' => 'Supreme', 'min_xp' => 80000, 'perk' => 'Status máximo da plataforma'],
    ];

    public function missions(Request $request): JsonResponse
    {
        $user = $request->user();

        $items = DB::table('missions as m')
            ->leftJoin('user_missions as um', function ($join) use ($user) {
                $join->on('um.mission_id', '=', 'm.id')
                    ->where('um.user_id', '=', $user->id);
            })
            ->where('m.is_active', 1)
            ->orderBy('m.id')
            ->get([
                'm.code as id',
                'm.title',
                'm.description',
                'm.category',
                'm.progress_target',
                'm.reward_xp',
                DB::raw('COALESCE(um.progress_current, 0) as progress_current'),
                DB::raw('COALESCE(um.is_claimed, 0) as is_claimed'),
            ]);

        return response()->json(['items' => $items]);
    }

    public function claimMission(Request $request, string $id): JsonResponse
    {
        $idempotencyKey = trim((string) $request->header('X-Idempotency-Key', ''));
        if ($idempotencyKey === '') {
            return response()->json([
                'status' => 'MISSING_IDEMPOTENCY_KEY',
                'message' => 'Cabeçalho X-Idempotency-Key obrigatório.',
            ], 400);
        }

        $user = $request->user();

        $result = DB::transaction(function () use ($user, $id, $idempotencyKey, $request): array {
            $mission = DB::table('missions')
                ->where('is_active', 1)
                ->where(function ($query) use ($id) {
                    $query->where('code', $id);
                    if (ctype_digit($id)) {
                        $query->orWhere('id', (int) $id);
                    }
                })
                ->first();

            if ($mission === null) {
                return ['code' => 404, 'body' => ['status' => 'MISSION_NOT_FOUND', 'message' => 'Missão não encontrada.']];
            }

            $userMission = DB::table('user_missions')
                ->where('user_id', $user->id)
                ->where('mission_id', $mission->id)
                ->lockForUpdate()
                ->first();

            if ($userMission !== null && (int) $userMission->is_claimed === 1) {
                if ($userMission->idempotency_key === $idempotencyKey) {
                    return [
                        'code' => 200,
                        'body' => [
                            'status' => 'ok',
                            'message' => 'Missão já resgatada para esta chave.',
                        ],
                    ];
                }
                return ['code' => 409, 'body' => ['status' => 'MISSION_ALREADY_CLAIMED', 'message' => 'Missão já resgatada.']];
            }

            if ($userMission === null || (int) $userMission->progress_current < (int) $mission->progress_target) {
                return ['code' => 422, 'body' => ['status' => 'MISSION_NOT_COMPLETED', 'message' => 'Requisitos da missão ainda não atingidos.']];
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
                return ['code' => 404, 'body' => ['status' => 'WALLET_NOT_FOUND', 'message' => 'Carteira não encontrada.']];
            }

            $rewardXp = (int) $mission->reward_xp;
            $newXpBalance = (int) $wallet->qr_xp_balance + $rewardXp;
            $newTotalXp = (int) $lockedUser->xp_total + $rewardXp;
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

            DB::table('user_missions')
                ->where('id', $userMission->id)
                ->update([
                    'is_claimed' => 1,
                    'idempotency_key' => $idempotencyKey,
                    'claimed_at' => now(),
                ]);

            DB::table('ledger_transactions')->insert([
                'idempotency_key' => $idempotencyKey,
                'user_id' => $user->id,
                'unit_type' => 'QR_XP',
                'direction' => 'CREDIT',
                'amount' => $rewardXp,
                'balance_after' => $newXpBalance,
                'reference_type' => 'MISSION_CLAIM',
                'reference_id' => (string) $mission->code,
                'rule_version_id' => $activeRuleId,
                'created_at' => now(),
            ]);

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $user->id,
                'action' => 'MISSION_CLAIMED',
                'metadata_json' => json_encode([
                    'mission_code' => $mission->code,
                    'reward_xp' => $rewardXp,
                    'new_level' => $newLevel,
                ], JSON_THROW_ON_ERROR),
                'ip_address' => $request->ip(),
                'created_at' => now(),
            ]);

            return [
                'code' => 200,
                'body' => [
                    'status' => 'ok',
                    'message' => "Missão {$mission->title} concluída (+{$rewardXp} QR-XP).",
                ],
            ];
        });

        return response()->json($result['body'], $result['code']);
    }

    public function levels(Request $request): JsonResponse
    {
        $user = $request->user();
        $walletXp = (int) (DB::table('wallets')->where('user_id', $user->id)->value('qr_xp_balance') ?? 0);

        $tiers = [];
        foreach (self::LEVEL_THRESHOLDS as $level => $meta) {
            $tiers[] = [
                'level' => $level,
                'name' => $meta['name'],
                'min_xp' => $meta['min_xp'],
                'perk_summary' => $meta['perk'],
                'unlocked' => $walletXp >= $meta['min_xp'],
            ];
        }

        return response()->json([
            'current_level' => $this->resolveLevel($walletXp),
            'qr_xp_balance' => $walletXp,
            'items' => $tiers,
        ]);
    }

    public function achievements(Request $request): JsonResponse
    {
        $user = $request->user();

        $items = DB::table('achievements as a')
            ->leftJoin('user_achievements as ua', function ($join) use ($user) {
                $join->on('ua.achievement_id', '=', 'a.id')
                    ->where('ua.user_id', '=', $user->id);
            })
            ->where('a.is_active', 1)
            ->orderBy('a.id')
            ->get([
                'a.code as id',
                'a.title',
                'a.description',
                'a.category',
                'a.reward_xp',
                DB::raw("COALESCE(ua.state, 'LOCKED') as state"),
                DB::raw('COALESCE(ua.progress_percent, 0) as progress_percent'),
            ]);

        return response()->json(['items' => $items]);
    }

    private function resolveLevel(int $xpBalance): int
    {
        $level = 1;
        foreach (self::LEVEL_THRESHOLDS as $tier => $meta) {
            if ($xpBalance >= $meta['min_xp']) {
                $level = $tier;
            }
        }
        return $level;
    }
}
