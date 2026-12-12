<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use App\Services\EconomyPrecisionService;
use Illuminate\Http\JsonResponse;
use Illuminate\Support\Facades\DB;

final class BootstrapController
{
    public function show(): JsonResponse
    {
        $activeRule = DB::table('economic_rule_versions')
            ->whereNull('active_until')
            ->orderByDesc('id')
            ->first();

        return response()->json([
            'rule_version' => $activeRule->version_tag ?? EconomyPrecisionService::RULE_VERSION,
            'cashback_bps' => (int) ($activeRule->cashback_bps ?? EconomyPrecisionService::DEFAULT_CASHBACK_BPS),
            'qr_coin_per_usd_unit' => (int) ($activeRule->qr_coin_per_usd_unit ?? EconomyPrecisionService::QR_COIN_PER_USD_UNIT),
            'referral_reward_usd_micros' => (int) ($activeRule->referral_usd_unit_micros ?? EconomyPrecisionService::REFERRAL_REWARD_USD_MICROS),
            'internal_goal_usd_micros' => (int) ($activeRule->internal_goal_usd_micros ?? EconomyPrecisionService::INTERNAL_GOAL_USD_MICROS),
        ]);
    }
}
