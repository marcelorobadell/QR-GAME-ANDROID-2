<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use App\Services\EconomyPrecisionService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

final class WalletController
{
    public function show(Request $request): JsonResponse
    {
        $user = $request->user();
        $wallet = DB::table('wallets')->where('user_id', $user->id)->first();
        $activeRule = DB::table('economic_rule_versions')
            ->whereNull('active_until')
            ->orderByDesc('id')
            ->first();

        $pendingQrCoin = (int) DB::table('fiscal_receipts')
            ->where('user_id', $user->id)
            ->where('status', 'PENDING')
            ->sum('qr_coin_awarded');

        $usdMicros = (int) ($wallet->usd_unit_micros ?? 0);
        $goalMicros = (int) ($activeRule->redemption_goal_micros ?? EconomyPrecisionService::REDEMPTION_GOAL_USD_MICROS);
        $redemptionsEnabled = (bool) ($activeRule->redemptions_enabled ?? false);

        return response()->json([
            'qr_coin_balance' => (int) ($wallet->qr_coin_balance ?? 0),
            'usd_unit_micros' => $usdMicros,
            'qr_xp_balance' => (int) ($wallet->qr_xp_balance ?? 0),
            'pending_qr_coin' => $pendingQrCoin,
            'rule_version' => (string) ($activeRule->version_tag ?? EconomyPrecisionService::RULE_VERSION),
            'redemption_unlocked' => $redemptionsEnabled && $usdMicros >= $goalMicros,
        ]);
    }

    public function ledger(Request $request): JsonResponse
    {
        $user = $request->user();
        $limit = min(max((int) $request->query('limit', 50), 1), 100);

        $entries = DB::table('ledger_transactions')
            ->where('user_id', $user->id)
            ->orderByDesc('id')
            ->limit($limit)
            ->get();

        return response()->json([
            'items' => $entries,
        ]);
    }
}
