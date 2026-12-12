<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

final class AccountController
{
    public function destroy(Request $request): JsonResponse
    {
        $user = $request->user();

        DB::transaction(function () use ($user, $request): void {
            DB::table('users')
                ->where('id', $user->id)
                ->update([
                    'status' => 'DELETION_REQUESTED',
                    'deleted_at' => now(),
                    'updated_at' => now(),
                ]);

            DB::table('personal_access_tokens')
                ->where('tokenable_id', $user->id)
                ->delete();

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $user->id,
                'action' => 'ACCOUNT_DELETION_REQUESTED_LGPD',
                'metadata_json' => json_encode(['user_uuid' => $user->uuid]),
                'ip_address' => $request->ip(),
            ]);
        });

        return response()->json([
            'status' => 'accepted',
            'message' => 'Solicitação de exclusão definitiva registrada em conformidade com a LGPD.',
        ]);
    }
}
