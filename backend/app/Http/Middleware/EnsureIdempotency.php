<?php

declare(strict_types=1);

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Cache;
use Symfony\Component\HttpFoundation\Response;

final class EnsureIdempotency
{
    public function handle(Request $request, Closure $next): Response
    {
        $key = trim((string) $request->header('X-Idempotency-Key', ''));
        if ($key === '' || strlen($key) > 64) {
            return response()->json([
                'status' => 'error',
                'message' => 'Cabeçalho X-Idempotency-Key obrigatório e válido (máx. 64 caracteres).',
            ], 422);
        }

        $userId = optional($request->user())->id ?? 'guest';
        $cacheKey = sprintf('idem:%s:%s:%s', $userId, $request->path(), hash('sha256', $key));

        if (Cache::has($cacheKey)) {
            $cached = Cache::get($cacheKey);
            return response()->json($cached['body'], $cached['status'])
                ->header('X-Idempotency-Replayed', 'true');
        }

        $lock = Cache::lock($cacheKey . ':lock', 10);
        if (!$lock->get()) {
            return response()->json([
                'status' => 'conflict',
                'message' => 'Operação idempotente em processamento simultâneo.',
            ], 409);
        }

        try {
            $response = $next($request);
            if ($response->getStatusCode() >= 200 && $response->getStatusCode() < 300) {
                $decoded = json_decode((string) $response->getContent(), true);
                if (is_array($decoded)) {
                    Cache::put($cacheKey, [
                        'status' => $response->getStatusCode(),
                        'body' => $decoded,
                    ], now()->addHours(24));
                }
            }
            return $response;
        } finally {
            $lock->release();
        }
    }
}
