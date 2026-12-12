<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

/**
 * Fase 11 (Alinhada): QR Store expansível via API com desbloqueio atômico e idempotente
 * exclusivamente em U$-D (moeda própria interna do jogo). QR-XP não é utilizado como pagamento na loja.
 */
final class StoreController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $walletUsdMicros = (int) (DB::table('wallets')->where('user_id', $user->id)->value('usd_unit_micros') ?? 0);

        $products = DB::table('store_products as sp')
            ->leftJoin('user_store_unlocks as usu', function ($join) use ($user) {
                $join->on('usu.product_id', '=', 'sp.id')
                    ->where('usu.user_id', '=', $user->id);
            })
            ->where('sp.is_active', 1)
            ->orderBy('sp.id')
            ->get([
                'sp.code as id',
                'sp.name',
                'sp.description',
                'sp.category',
                'sp.price_usd_micros',
                'sp.accent_hex',
                DB::raw('CASE WHEN usu.id IS NOT NULL THEN 1 ELSE 0 END as is_unlocked'),
            ]);

        return response()->json([
            'usd_unit_micros' => $walletUsdMicros,
            'is_demo_pricing' => false,
            'items' => $products->map(static fn (object $row): array => [
                'id' => (string) $row->id,
                'name' => (string) $row->name,
                'description' => (string) $row->description,
                'category' => (string) $row->category,
                'price_usd_micros' => (int) $row->price_usd_micros,
                'accent_hex' => (string) $row->accent_hex,
                'is_unlocked' => (bool) $row->is_unlocked,
            ])->all(),
        ]);
    }

    public function unlock(Request $request, string $code): JsonResponse
    {
        $idempotencyKey = trim((string) $request->header('X-Idempotency-Key', ''));
        if ($idempotencyKey === '') {
            return response()->json([
                'status' => 'MISSING_IDEMPOTENCY_KEY',
                'message' => 'Cabeçalho X-Idempotency-Key obrigatório.',
            ], 400);
        }

        $user = $request->user();
        $cleanCode = trim($code);

        $result = DB::transaction(function () use ($user, $cleanCode, $idempotencyKey, $request): array {
            $product = DB::table('store_products')
                ->where('is_active', 1)
                ->where(function ($query) use ($cleanCode) {
                    $query->where('code', $cleanCode);
                    if (ctype_digit($cleanCode)) {
                        $query->orWhere('id', (int) $cleanCode);
                    }
                })
                ->first();

            if ($product === null) {
                return [
                    'code' => 404,
                    'body' => ['status' => 'PRODUCT_NOT_FOUND', 'message' => 'Item não encontrado na QR Store.'],
                ];
            }

            $existingUnlock = DB::table('user_store_unlocks')
                ->where('user_id', $user->id)
                ->where('product_id', $product->id)
                ->lockForUpdate()
                ->first();

            $wallet = DB::table('wallets')
                ->where('user_id', $user->id)
                ->lockForUpdate()
                ->first();

            if ($wallet === null) {
                return [
                    'code' => 404,
                    'body' => ['status' => 'WALLET_NOT_FOUND', 'message' => 'Carteira não encontrada.'],
                ];
            }

            $priceUsdMicros = (int) $product->price_usd_micros;

            if ($existingUnlock !== null) {
                if ($existingUnlock->idempotency_key === $idempotencyKey) {
                    return [
                        'code' => 200,
                        'body' => [
                            'status' => 'ok',
                            'product_id' => (string) $product->code,
                            'usd_micros_spent' => $priceUsdMicros,
                            'usd_unit_micros' => (int) $wallet->usd_unit_micros,
                            'message' => "Item {$product->name} já adquirido para esta chave.",
                        ],
                    ];
                }
                return [
                    'code' => 409,
                    'body' => ['status' => 'PRODUCT_ALREADY_UNLOCKED', 'message' => 'Item já desbloqueado nesta conta.'],
                ];
            }

            $currentUsdMicros = (int) $wallet->usd_unit_micros;
            if ($priceUsdMicros <= 0 || $currentUsdMicros < $priceUsdMicros) {
                return [
                    'code' => 422,
                    'body' => ['status' => 'INSUFFICIENT_USD_UNIT', 'message' => 'Saldo de U$-D insuficiente para adquirir este item na QR Store.'],
                ];
            }

            $newUsdMicros = $currentUsdMicros - $priceUsdMicros;
            $activeRuleId = (int) (DB::table('economic_rule_versions')
                ->whereNull('active_until')
                ->orderByDesc('id')
                ->value('id') ?? 1);

            DB::table('wallets')
                ->where('user_id', $user->id)
                ->update([
                    'usd_unit_micros' => $newUsdMicros,
                    'updated_at' => now(),
                ]);

            DB::table('user_store_unlocks')->insert([
                'user_id' => $user->id,
                'product_id' => $product->id,
                'idempotency_key' => $idempotencyKey,
                'unlocked_at' => now(),
            ]);

            DB::table('ledger_transactions')->insert([
                'idempotency_key' => $idempotencyKey,
                'user_id' => $user->id,
                'unit_type' => 'USD_UNIT',
                'direction' => 'DEBIT',
                'amount' => $priceUsdMicros,
                'balance_after' => $newUsdMicros,
                'reference_type' => 'STORE_UNLOCK',
                'reference_id' => (string) $product->code,
                'rule_version_id' => $activeRuleId,
                'created_at' => now(),
            ]);

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $user->id,
                'action' => 'STORE_PRODUCT_UNLOCKED',
                'metadata_json' => json_encode([
                    'product_code' => $product->code,
                    'unit_type' => 'USD_UNIT',
                    'price_usd_micros' => $priceUsdMicros,
                    'usd_unit_micros_after' => $newUsdMicros,
                ], JSON_THROW_ON_ERROR),
                'ip_address' => $request->ip(),
                'created_at' => now(),
            ]);

            return [
                'code' => 200,
                'body' => [
                    'status' => 'ok',
                    'product_id' => (string) $product->code,
                    'usd_micros_spent' => $priceUsdMicros,
                    'usd_unit_micros' => $newUsdMicros,
                    'message' => "{$product->name} adquirido na QR Store com U\$-D.",
                ],
            ];
        });

        return response()->json($result['body'], $result['code']);
    }
}
