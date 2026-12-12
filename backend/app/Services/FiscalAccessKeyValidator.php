<?php

declare(strict_types=1);

namespace App\Services;

use InvalidArgumentException;

final class FiscalAccessKeyValidator
{
    private const UF_BY_IBGE = [
        '11' => 'RO', '12' => 'AC', '13' => 'AM', '14' => 'RR', '15' => 'PA', '16' => 'AP', '17' => 'TO',
        '21' => 'MA', '22' => 'PI', '23' => 'CE', '24' => 'RN', '25' => 'PB', '26' => 'PE', '27' => 'AL', '28' => 'SE', '29' => 'BA',
        '31' => 'MG', '32' => 'ES', '33' => 'RJ', '35' => 'SP',
        '41' => 'PR', '42' => 'SC', '43' => 'RS',
        '50' => 'MS', '51' => 'MT', '52' => 'GO', '53' => 'DF',
    ];

    /**
     * @return array{
     *   access_key: string,
     *   access_key_hash: string,
     *   uf: string,
     *   cnpj: string,
     *   model: string,
     *   year_month: string,
     *   document_number: string
     * }
     */
    public function validate(string $rawPayloadOrKey, ?string $declaredUf = null): array
    {
        $trimmed = trim($rawPayloadOrKey);
        if ($trimmed === '') {
            throw new InvalidArgumentException('Payload fiscal ou chave de acesso não informado.');
        }

        if (!preg_match('/(?<!\d)(\d{44})(?!\d)/', $trimmed, $matches)) {
            $digitsOnly = preg_replace('/\D+/', '', $trimmed) ?? '';
            if (strlen($digitsOnly) !== 44) {
                throw new InvalidArgumentException('Chave de acesso de 44 dígitos não localizada.');
            }
            $key = $digitsOnly;
        } else {
            $key = $matches[1];
        }

        $ufCode = substr($key, 0, 2);
        if (!isset(self::UF_BY_IBGE[$ufCode])) {
            throw new InvalidArgumentException("Código IBGE de UF inválido: {$ufCode}.");
        }
        $uf = self::UF_BY_IBGE[$ufCode];

        if ($declaredUf !== null && $declaredUf !== '' && strtoupper($declaredUf) !== $uf) {
            throw new InvalidArgumentException("UF informada ({$declaredUf}) diverge da chave fiscal ({$uf}).");
        }

        $month = (int) substr($key, 4, 2);
        if ($month < 1 || $month > 12) {
            throw new InvalidArgumentException('Mês de emissão inválido na chave fiscal.');
        }

        $cnpj = substr($key, 6, 14);
        if (!$this->isValidCnpj($cnpj)) {
            throw new InvalidArgumentException('CNPJ do emitente inválido na chave fiscal.');
        }

        $model = substr($key, 20, 2);
        if (!in_array($model, ['65', '59'], true)) {
            throw new InvalidArgumentException("Modelo fiscal ({$model}) não elegível; envie NFC-e (65) ou CF-e SAT (59).");
        }

        $expectedDv = $this->computeModulo11Dv(substr($key, 0, 43));
        $actualDv = (int) substr($key, 43, 1);
        if ($expectedDv !== $actualDv) {
            throw new InvalidArgumentException('Dígito verificador Módulo-11 inválido.');
        }

        return [
            'access_key' => $key,
            'access_key_hash' => hash('sha256', $key),
            'uf' => $uf,
            'cnpj' => $cnpj,
            'model' => $model,
            'year_month' => substr($key, 2, 4),
            'document_number' => substr($key, 25, 9),
        ];
    }

    public function computeModulo11Dv(string $first43Digits): int
    {
        if (strlen($first43Digits) !== 43 || !ctype_digit($first43Digits)) {
            throw new InvalidArgumentException('Base para dígito verificador deve possuir 43 dígitos.');
        }

        $sum = 0;
        $weight = 2;
        for ($i = 42; $i >= 0; $i--) {
            $sum += ((int) $first43Digits[$i]) * $weight;
            $weight = $weight === 9 ? 2 : $weight + 1;
        }

        $remainder = $sum % 11;
        return ($remainder === 0 || $remainder === 1) ? 0 : (11 - $remainder);
    }

    public function isValidCnpj(string $cnpj): bool
    {
        if (strlen($cnpj) !== 14 || !ctype_digit($cnpj)) {
            return false;
        }
        if (count(array_unique(str_split($cnpj))) === 1) {
            return false;
        }

        $w1 = [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];
        $w2 = [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2];

        $s1 = 0;
        foreach ($w1 as $i => $w) {
            $s1 += ((int) $cnpj[$i]) * $w;
        }
        $r1 = $s1 % 11;
        $d1 = $r1 < 2 ? 0 : 11 - $r1;
        if ($d1 !== (int) $cnpj[12]) {
            return false;
        }

        $s2 = 0;
        foreach ($w2 as $i => $w) {
            $s2 += ((int) $cnpj[$i]) * $w;
        }
        $r2 = $s2 % 11;
        $d2 = $r2 < 2 ? 0 : 11 - $r2;

        return $d2 === (int) $cnpj[13];
    }
}
