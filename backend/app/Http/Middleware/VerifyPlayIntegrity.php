<?php

declare(strict_types=1);

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

final class VerifyPlayIntegrity
{
    public function handle(Request $request, Closure $next): Response
    {
        // Enforced strictly when PLAY_INTEGRITY_ENFORCED=true in staging/production environments
        if (filter_var(env('PLAY_INTEGRITY_ENFORCED', false), FILTER_VALIDATE_BOOLEAN)) {
            $token = trim((string) $request->header('X-Play-Integrity-Token', ''));
            if ($token === '') {
                return response()->json([
                    'status' => 'forbidden',
                    'message' => 'Token de integridade do dispositivo ausente.',
                ], 403);
            }
            // Google Play Integrity API server-side verification hook goes here when credentials are provisioned.
        }

        return $next($request);
    }
}
