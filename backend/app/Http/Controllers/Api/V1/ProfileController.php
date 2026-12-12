<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

final class ProfileController
{
    public function show(Request $request): JsonResponse
    {
        $user = $request->user();
        $validatedReceipts = (int) DB::table('fiscal_receipts')
            ->where('user_id', $user->id)
            ->where('status', 'VALIDATED')
            ->count();

        return response()->json([
            'user_uuid' => (string) $user->uuid,
            'display_name' => (string) $user->name,
            'email' => (string) $user->email,
            'referral_code' => (string) $user->referral_code,
            'level_number' => (int) $user->level_number,
            'xp_total' => (int) $user->xp_total,
            'receipts_validated_count' => $validatedReceipts,
            'status' => (string) $user->status,
        ]);
    }

    public function update(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'display_name' => ['required', 'string', 'min:2', 'max:120'],
        ]);

        $user = $request->user();
        $newName = trim($validated['display_name']);

        DB::table('users')
            ->where('id', $user->id)
            ->update([
                'name' => $newName,
                'updated_at' => now(),
            ]);

        DB::table('audit_logs')->insert([
            'actor_type' => 'USER',
            'actor_id' => $user->id,
            'action' => 'PROFILE_UPDATED',
            'metadata_json' => json_encode(['display_name_length' => mb_strlen($newName)]),
            'ip_address' => $request->ip(),
        ]);

        return response()->json([
            'status' => 'ok',
            'message' => 'Perfil atualizado com sucesso.',
        ]);
    }
}
