<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;

final class AuthController
{
    public function register(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'name' => ['nullable', 'string', 'min:2', 'max:120'],
            'email' => ['required', 'string', 'email', 'max:190'],
            'password' => ['required', 'string', 'min:8', 'max:128'],
            'device_fingerprint' => ['nullable', 'string', 'max:128'],
        ]);

        $email = mb_strtolower(trim($validated['email']));
        $exists = DB::table('users')->where('email', $email)->exists();
        if ($exists) {
            return response()->json([
                'status' => 'conflict',
                'message' => 'E-mail já cadastrado.',
            ], 409);
        }

        $uuid = (string) Str::uuid();
        $displayName = trim((string) ($validated['name'] ?? explode('@', $email)[0]));
        $referralCode = 'QRC-' . strtoupper(Str::random(5));

        $userId = DB::transaction(function () use ($uuid, $displayName, $email, $validated, $referralCode, $request): int {
            $id = (int) DB::table('users')->insertGetId([
                'uuid' => $uuid,
                'name' => $displayName,
                'email' => $email,
                'password_hash' => Hash::make($validated['password']),
                'referral_code' => $referralCode,
                'level_number' => 1,
                'xp_total' => 0,
                'status' => 'ACTIVE',
            ]);

            DB::table('wallets')->insert([
                'user_id' => $id,
                'qr_coin_balance' => 0,
                'usd_unit_micros' => 0,
                'qr_xp_balance' => 0,
            ]);

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $id,
                'action' => 'AUTH_REGISTER',
                'metadata_json' => json_encode(['device_fp_present' => !empty($validated['device_fingerprint'])]),
                'ip_address' => $request->ip(),
            ]);

            return $id;
        });

        $token = $this->issueTokenForUser($userId, $request->header('X-App-Version', '1.0'));

        return response()->json([
            'user_uuid' => $uuid,
            'access_token' => $token,
            'token_type' => 'Bearer',
        ], 201);
    }

    public function login(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'email' => ['required', 'string', 'email', 'max:190'],
            'password' => ['required', 'string', 'min:8', 'max:128'],
            'device_fingerprint' => ['nullable', 'string', 'max:128'],
        ]);

        $email = mb_strtolower(trim($validated['email']));
        $user = DB::table('users')->where('email', $email)->first();

        if ($user === null || !Hash::check($validated['password'], (string) $user->password_hash)) {
            return response()->json([
                'status' => 'unauthorized',
                'message' => 'Credenciais inválidas.',
            ], 401);
        }

        if ($user->status !== 'ACTIVE') {
            return response()->json([
                'status' => 'forbidden',
                'message' => 'Conta indisponível ou em processo de exclusão.',
            ], 403);
        }

        $token = $this->issueTokenForUser((int) $user->id, $request->header('X-App-Version', '1.0'));

        DB::table('audit_logs')->insert([
            'actor_type' => 'USER',
            'actor_id' => (int) $user->id,
            'action' => 'AUTH_LOGIN',
            'metadata_json' => json_encode(['app_version' => $request->header('X-App-Version', '1.0')]),
            'ip_address' => $request->ip(),
        ]);

        return response()->json([
            'user_uuid' => (string) $user->uuid,
            'access_token' => $token,
            'token_type' => 'Bearer',
        ]);
    }

    private function issueTokenForUser(int $userId, string $deviceLabel): string
    {
        $plainTextToken = bin2hex(random_bytes(32));
        DB::table('personal_access_tokens')->insert([
            'tokenable_type' => 'App\\Models\\User',
            'tokenable_id' => $userId,
            'name' => 'android-' . substr($deviceLabel, 0, 24),
            'token' => hash('sha256', $plainTextToken),
            'abilities' => json_encode(['*']),
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        return $plainTextToken;
    }
}
