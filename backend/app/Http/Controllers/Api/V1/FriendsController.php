<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

/**
 * Fase 08: Programa QR Friends com prevenção antifraude (sem MLM).
 */
final class FriendsController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $referrals = DB::table('referrals as r')
            ->join('users as u', 'u.id', '=', 'r.referred_user_id')
            ->where('r.referrer_user_id', $user->id)
            ->orderByDesc('r.id')
            ->limit(100)
            ->get([
                'r.id',
                'u.name as full_name',
                'r.status',
                'r.reward_micros',
                'r.qualified_at',
                'r.created_at',
            ]);

        $items = [];
        $qualifiedCount = 0;
        $pendingCount = 0;
        $totalRewardMicros = 0;

        foreach ($referrals as $row) {
            if ($row->status === 'QUALIFIED') {
                $qualifiedCount++;
                $totalRewardMicros += (int) $row->reward_micros;
            } elseif ($row->status === 'PENDING') {
                $pendingCount++;
            }

            $items[] = [
                'id' => (string) $row->id,
                'display_name' => $this->maskDisplayName((string) $row->full_name),
                'status' => (string) $row->status,
                'reward_micros' => (int) $row->reward_micros,
                'joined_at' => (string) ($row->qualified_at ?? $row->created_at),
            ];
        }

        return response()->json([
            'referral_code' => (string) $user->referral_code,
            'qualified_count' => $qualifiedCount,
            'pending_count' => $pendingCount,
            'total_reward_micros' => $totalRewardMicros,
            'items' => $items,
        ]);
    }

    public function link(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'referral_code' => ['required', 'string', 'min:4', 'max:16'],
            'device_fingerprint' => ['nullable', 'string', 'max:128'],
        ]);

        $user = $request->user();
        $code = strtoupper(trim($validated['referral_code']));
        $fingerprintRaw = trim((string) ($validated['device_fingerprint'] ?? $request->header('X-Device-Fingerprint', '')));
        $fingerprintHash = hash('sha256', $fingerprintRaw !== '' ? $fingerprintRaw : "uid:{$user->id}");

        $result = DB::transaction(function () use ($user, $code, $fingerprintHash, $request): array {
            $alreadyLinked = DB::table('referrals')
                ->where('referred_user_id', $user->id)
                ->exists();
            if ($alreadyLinked) {
                return ['code' => 409, 'body' => ['status' => 'REFERRAL_ALREADY_LINKED', 'message' => 'Esta conta já possui vínculo de indicação.']];
            }

            $referrer = DB::table('users')
                ->where('referral_code', $code)
                ->where('status', 'ACTIVE')
                ->first(['id', 'referral_code']);

            if ($referrer === null) {
                return ['code' => 404, 'body' => ['status' => 'REFERRAL_CODE_NOT_FOUND', 'message' => 'Código de convite não encontrado.']];
            }

            if ((int) $referrer->id === (int) $user->id) {
                DB::table('fraud_signals')->insert([
                    'user_id' => $user->id,
                    'signal_type' => 'SELF_REFERRAL_ATTEMPT',
                    'severity' => 'HIGH',
                    'payload_json' => json_encode(['code' => $code], JSON_THROW_ON_ERROR),
                    'created_at' => now(),
                ]);
                return ['code' => 422, 'body' => ['status' => 'SELF_REFERRAL_BLOCKED', 'message' => 'Autoindicação bloqueada pelas regras antifraude.']];
            }

            $duplicateDevice = DB::table('referrals')
                ->where('device_fingerprint_hash', $fingerprintHash)
                ->exists();

            $status = $duplicateDevice ? 'BLOCKED' : 'PENDING';
            $referralId = DB::table('referrals')->insertGetId([
                'referrer_user_id' => $referrer->id,
                'referred_user_id' => $user->id,
                'device_fingerprint_hash' => $fingerprintHash,
                'status' => $status,
                'reward_micros' => 0,
                'created_at' => now(),
            ]);

            if ($duplicateDevice) {
                DB::table('fraud_signals')->insert([
                    'user_id' => $user->id,
                    'signal_type' => 'DUPLICATE_REFERRAL_DEVICE',
                    'severity' => 'HIGH',
                    'payload_json' => json_encode(['referral_id' => $referralId], JSON_THROW_ON_ERROR),
                    'created_at' => now(),
                ]);
                return ['code' => 422, 'body' => ['status' => 'DEVICE_FINGERPRINT_BLOCKED', 'message' => 'Dispositivo já vinculado a outra indicação.']];
            }

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $user->id,
                'action' => 'REFERRAL_LINKED_PENDING',
                'metadata_json' => json_encode([
                    'referral_id' => $referralId,
                    'referrer_user_id' => $referrer->id,
                ], JSON_THROW_ON_ERROR),
                'ip_address' => $request->ip(),
                'created_at' => now(),
            ]);

            return [
                'code' => 201,
                'body' => [
                    'status' => 'ok',
                    'message' => 'Código vinculado! Será qualificado após verificação e 1ª NFC-e válida.',
                ],
            ];
        });

        return response()->json($result['body'], $result['code']);
    }

    private function maskDisplayName(string $fullName): string
    {
        $parts = preg_split('/\s+/', trim($fullName)) ?: [];
        if (count($parts) <= 1) {
            return $parts[0] ?? 'Participante';
        }
        return $parts[0] . ' ' . mb_substr($parts[1], 0, 1) . '.';
    }
}
