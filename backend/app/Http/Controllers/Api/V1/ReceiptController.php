<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use App\Services\EconomyPrecisionService;
use App\Services\FiscalAccessKeyValidator;
use App\Services\SefazAdapterResolver;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use InvalidArgumentException;

final class ReceiptController
{
    public function __construct(
        private readonly FiscalAccessKeyValidator $keyValidator,
        private readonly SefazAdapterResolver $sefazResolver,
    ) {
    }

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $limit = min(max((int) $request->query('limit', 50), 1), 100);

        $receipts = DB::table('fiscal_receipts')
            ->where('user_id', $user->id)
            ->orderByDesc('id')
            ->limit($limit)
            ->get([
                'id',
                'uf',
                'purchase_amount_cents',
                'status',
                'rejection_reason',
                'qr_coin_awarded',
                'created_at',
            ]);

        return response()->json(['items' => $receipts]);
    }

    public function scan(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'qr_payload' => ['required', 'string', 'max:1024'],
            'access_key' => ['required', 'string', 'max:64'],
            'uf' => ['required', 'string', 'size:2'],
        ]);

        try {
            $parsed = $this->keyValidator->validate(
                $validated['qr_payload'] !== '' ? $validated['qr_payload'] : $validated['access_key'],
                $validated['uf'],
            );
        } catch (InvalidArgumentException $e) {
            return response()->json([
                'status' => 'INVALID_FISCAL_KEY',
                'message' => $e->getMessage(),
            ], 422);
        }

        $user = $request->user();

        $duplicate = DB::table('fiscal_receipts')
            ->where('access_key_hash', $parsed['access_key_hash'])
            ->exists();

        if ($duplicate) {
            return response()->json([
                'status' => 'DUPLICATE_RECEIPT',
                'message' => 'Nota fiscal já registrada na plataforma.',
            ], 409);
        }

        $activeRule = DB::table('economic_rule_versions')
            ->whereNull('active_until')
            ->orderByDesc('id')
            ->first();

        $ruleVersionId = (int) ($activeRule->id ?? 1);
        $ruleTag = (string) ($activeRule->version_tag ?? EconomyPrecisionService::RULE_VERSION);
        $sefazDispatch = $this->sefazResolver->resolveForUf($parsed['uf'], $parsed['model']);

        $receiptId = DB::transaction(function () use ($user, $parsed, $ruleVersionId, $sefazDispatch, $request): int {
            $merchantId = DB::table('merchants')
                ->where('cnpj', $parsed['cnpj'])
                ->where('is_active', 1)
                ->value('id');

            $insertedId = DB::table('fiscal_receipts')->insertGetId([
                'user_id' => $user->id,
                'merchant_id' => $merchantId,
                'access_key_hash' => $parsed['access_key_hash'],
                'uf' => $parsed['uf'],
                'purchase_amount_cents' => 0,
                'status' => $sefazDispatch['status'],
                'qr_coin_awarded' => 0,
                'rule_version_id' => $ruleVersionId,
                'created_at' => now(),
            ]);

            DB::table('audit_logs')->insert([
                'actor_type' => 'USER',
                'actor_id' => $user->id,
                'action' => 'RECEIPT_SUBMITTED_FOR_AUDIT',
                'metadata_json' => json_encode([
                    'receipt_id' => $insertedId,
                    'uf' => $parsed['uf'],
                    'model' => $parsed['model'],
                    'authorizer' => $sefazDispatch['authorizer'],
                    'mode' => $sefazDispatch['mode'],
                ], JSON_THROW_ON_ERROR),
                'ip_address' => $request->ip(),
                'created_at' => now(),
            ]);

            return $insertedId;
        });

        return response()->json([
            'receipt_id' => (string) $receiptId,
            'status' => $sefazDispatch['status'],
            'qr_coin_awarded' => 0,
            'qr_xp_awarded' => 0,
            'rule_version' => $ruleTag,
        ], 202);
    }
}
