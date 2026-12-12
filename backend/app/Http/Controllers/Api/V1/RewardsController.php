<?php

declare(strict_types=1);

namespace App\Http\Controllers\Api\V1;

use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

/**
 * Fase 11: Central de Recompensas (campanhas, cupons, benefícios e eventos).
 */
final class RewardsController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $userLevel = (int) ($user->level_number ?? 1);

        $offers = DB::table('reward_offers')
            ->where('is_active', 1)
            ->orderBy('id')
            ->get([
                'code as id',
                'title',
                'partner_name',
                'origin',
                'eligibility_rule',
                'validity_label',
                'benefit_badge',
            ]);

        $items = $offers->map(static function (object $offer) use ($userLevel): array {
            $eligible = true;
            $ruleLower = mb_strtolower((string) $offer->eligibility_rule);
            if (str_contains($ruleLower, 'nível 05') || str_contains($ruleLower, 'nivel 05')) {
                $eligible = $userLevel >= 5;
            } elseif (str_contains($ruleLower, 'nível 03') || str_contains($ruleLower, 'nivel 03')) {
                $eligible = $userLevel >= 3;
            }

            return [
                'id' => (string) $offer->id,
                'title' => (string) $offer->title,
                'partner_name' => (string) $offer->partner_name,
                'origin' => (string) $offer->origin,
                'eligibility_rule' => (string) $offer->eligibility_rule,
                'validity_label' => (string) $offer->validity_label,
                'benefit_badge' => (string) $offer->benefit_badge,
                'is_eligible' => $eligible,
            ];
        })->all();

        return response()->json(['items' => $items]);
    }
}
