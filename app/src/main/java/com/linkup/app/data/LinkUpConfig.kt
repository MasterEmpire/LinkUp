package com.linkup.app.data

object LinkUpConfig {
    const val GATEWAY_BASE = "https://linkup-gateway.getyeteklu2.workers.dev"
    const val SUPABASE_ANON_KEY = "sb_publishable_B9mxFwLJl8WWw_Y9C28LtA_AfKYATEc"
    const val MIRON_ENDPOINT = "$GATEWAY_BASE/functions/v1/miron-athena"
    const val MIRON_AVATAR_URL =
        "$GATEWAY_BASE/storage/v1/object/public/avatars/Miron/20260706_101739.png"
    const val VIDEO_TOUR_URL =
        "$GATEWAY_BASE/storage/v1/object/public/public_assets/LinkUp.mp4"
}