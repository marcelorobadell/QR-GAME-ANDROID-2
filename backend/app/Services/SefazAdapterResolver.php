<?php

declare(strict_types=1);

namespace App\Services;

/**
 * Maps each Brazilian UF to its regional SEFAZ / SVRS / SAT validation strategy.
 * Live portal scraping/queries require configured A1/CSC credentials and queue worker;
 * without live SEFAZ configuration, receipts enter PENDING audit rather than faking approval.
 */
final class SefazAdapterResolver
{
    private const AUTHORIZER_BY_UF = [
        'SP' => 'SEFAZ_SP_NFCE_OR_SAT',
        'RJ' => 'SEFAZ_RJ_NFCE',
        'MG' => 'SEFAZ_MG_NFCE',
        'RS' => 'SEFAZ_RS_NFCE',
        'PR' => 'SEFAZ_PR_NFCE',
        'BA' => 'SEFAZ_BA_NFCE',
        'AM' => 'SEFAZ_AM_NFCE',
        'GO' => 'SEFAZ_GO_NFCE',
        'MT' => 'SEFAZ_MT_NFCE',
        'MS' => 'SEFAZ_MS_NFCE',
        'CE' => 'SEFAZ_CE_MFE_NFCE',
    ];

    /**
     * @return array{authorizer: string, mode: string, status: string}
     */
    public function resolveForUf(string $uf, string $model): array
    {
        $normalizedUf = strtoupper(trim($uf));
        $authorizer = self::AUTHORIZER_BY_UF[$normalizedUf] ?? 'SVRS_NFCE';

        if ($normalizedUf === 'SP' && $model === '59') {
            $authorizer = 'SEFAZ_SP_CFE_SAT';
        }

        $liveEnabled = filter_var(env('SEFAZ_LIVE_VALIDATION_ENABLED', false), FILTER_VALIDATE_BOOLEAN);

        return [
            'authorizer' => $authorizer,
            'mode' => $liveEnabled ? 'QUEUE_WORKER_LIVE' : 'STRUCTURAL_PENDING_AUDIT',
            'status' => 'PENDING',
        ];
    }
}
