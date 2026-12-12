<?php

use Illuminate\Support\Facades\Route;

/*
|--------------------------------------------------------------------------
| QR CASH GAME — API REST Versionada (/api/v1)
|--------------------------------------------------------------------------
| Fase 02 (Fundação Tecnológica): contratos versionados, autenticação Sanctum,
| idempotência obrigatória em mutações econômicas e rate limiting dedicado.
*/

Route::prefix('v1')->group(function () {
    Route::get('/bootstrap', [\App\Http\Controllers\Api\V1\BootstrapController::class, 'show']);

    Route::prefix('auth')->middleware('throttle:auth')->group(function () {
        Route::post('/register', [\App\Http\Controllers\Api\V1\AuthController::class, 'register']);
        Route::post('/login', [\App\Http\Controllers\Api\V1\AuthController::class, 'login']);
    });

    Route::middleware(['auth:sanctum', 'play.integrity', 'throttle:api'])->group(function () {
        Route::get('/profile', [\App\Http\Controllers\Api\V1\ProfileController::class, 'show']);
        Route::patch('/profile', [\App\Http\Controllers\Api\V1\ProfileController::class, 'update']);
        Route::delete('/account', [\App\Http\Controllers\Api\V1\AccountController::class, 'destroy']);

        Route::get('/wallet', [\App\Http\Controllers\Api\V1\WalletController::class, 'show']);
        Route::get('/wallet/ledger', [\App\Http\Controllers\Api\V1\WalletController::class, 'ledger']);

        Route::get('/receipts', [\App\Http\Controllers\Api\V1\ReceiptController::class, 'index']);
        Route::post('/receipts/scan', [\App\Http\Controllers\Api\V1\ReceiptController::class, 'scan'])
            ->middleware('idempotency');

        Route::post('/exchange/simulate', [\App\Http\Controllers\Api\V1\ExchangeController::class, 'simulate']);
        Route::post('/exchange/convert', [\App\Http\Controllers\Api\V1\ExchangeController::class, 'convert'])
            ->middleware('idempotency');

        Route::get('/missions', [\App\Http\Controllers\Api\V1\GamificationController::class, 'missions']);
        Route::post('/missions/{id}/claim', [\App\Http\Controllers\Api\V1\GamificationController::class, 'claimMission'])
            ->middleware('idempotency');
        Route::get('/levels', [\App\Http\Controllers\Api\V1\GamificationController::class, 'levels']);
        Route::get('/achievements', [\App\Http\Controllers\Api\V1\GamificationController::class, 'achievements']);
        Route::get('/friends', [\App\Http\Controllers\Api\V1\FriendsController::class, 'index']);
        Route::post('/friends/link', [\App\Http\Controllers\Api\V1\FriendsController::class, 'link'])
            ->middleware('idempotency');
        Route::get('/rewards', [\App\Http\Controllers\Api\V1\RewardsController::class, 'index']);
        Route::get('/store', [\App\Http\Controllers\Api\V1\StoreController::class, 'index']);
        Route::post('/store/{code}/unlock', [\App\Http\Controllers\Api\V1\StoreController::class, 'unlock'])
            ->middleware('idempotency');

        Route::get('/ads/config', [\App\Http\Controllers\Api\V1\AdMobSsvController::class, 'config']);
        Route::post('/ads/ssv/rewarded', [\App\Http\Controllers\Api\V1\AdMobSsvController::class, 'verifyRewarded'])
            ->middleware('idempotency');

        Route::post('/redemptions/request', [\App\Http\Controllers\Api\V1\RedemptionController::class, 'request'])
            ->middleware('idempotency');
    });
});
