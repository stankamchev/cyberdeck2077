package io.stambeto.cyberdeck2077;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.location.LocationManager;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.Locale;

/**
 * PICTURE 09: BLACKWALL // PRIVACY — MK.II Armored Defensive Matrix (4x2 Compact, 4x3 Medium, 4x4 Tall).
 * Reads exact live widget width/height via CyberStyle.resolveWidgetDp on every resize and renders
 * a 1:1 aspect-matched Canvas so shields, icon bays, switches, and typography never stretch.
 */
public final class BlackwallWidgetProvider extends AppWidgetProvider {
    static final String ACTION_TOGGLE_ENGAGE = "io.stambeto.cyberdeck2077.BW_ENGAGE";
    static final String ACTION_TILE_LOC      = "io.stambeto.cyberdeck2077.BW_LOC";
    static final String ACTION_TILE_DNS      = "io.stambeto.cyberdeck2077.BW_DNS";
    static final String ACTION_TILE_SYNC     = "io.stambeto.cyberdeck2077.BW_SYNC";
    static final String ACTION_TILE_VPN      = "io.stambeto.cyberdeck2077.BW_VPN";
    static final String ACTION_TILE_STEALTH  = "io.stambeto.cyberdeck2077.BW_STEALTH";
    static final String ACTION_TILE_VAULT    = "io.stambeto.cyberdeck2077.BW_VAULT";
    static final String ACTION_TILE_FIREWALL = "io.stambeto.cyberdeck2077.BW_FIREWALL";

    private static final int COL_SAFE = 0xFF1DED83;
    private static final int COL_WARN = 0xFFF5A623;

    private static final int TIER_COMPACT = 0;
    private static final int TIER_MEDIUM  = 1;
    private static final int TIER_TALL    = 2;

    @Override public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx, mgr, ids);
    }

    @Override public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr,
                                                    int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(ctx, mgr, appWidgetId, newOptions);
        BlackwallManager.State st = BlackwallManager.readState(ctx);
        updateOne(ctx, mgr, appWidgetId, newOptions, st);
    }

    @Override public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String action = intent == null ? null : intent.getAction();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, BlackwallWidgetProvider.class));

        if (ACTION_TOGGLE_ENGAGE.equals(action)) {
            BlackwallManager.toggleEngage(ctx);
            updateAll(ctx, mgr, ids);
            refreshLinkedWidgets(ctx, mgr);
        } else if (ACTION_TILE_STEALTH.equals(action) || ACTION_TILE_LOC.equals(action)) {
            BlackwallManager.toggleStealth(ctx);
            updateAll(ctx, mgr, ids);
            refreshLinkedWidgets(ctx, mgr);
        } else if (ACTION_TILE_DNS.equals(action)) {
            BlackwallManager.toggleDnsShield(ctx);
            updateAll(ctx, mgr, ids);
        } else if (ACTION_TILE_VAULT.equals(action) || ACTION_TILE_SYNC.equals(action)) {
            BlackwallManager.toggleVaultLock(ctx);
            updateAll(ctx, mgr, ids);
        } else if (ACTION_TILE_FIREWALL.equals(action) || ACTION_TILE_VPN.equals(action)) {
            BlackwallManager.toggleFirewall(ctx);
            updateAll(ctx, mgr, ids);
        } else if ("io.stambeto.cyberdeck2077.REFRESH_ALL".equals(action)
                || LocationManager.MODE_CHANGED_ACTION.equals(action)) {
            updateAll(ctx, mgr, ids);
        }
    }

    private static void refreshLinkedWidgets(Context ctx, AppWidgetManager mgr) {
        try {
            QuickTogglesWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, QuickTogglesWidgetProvider.class)));
            SectorMapWidgetProvider.updateAll(ctx, mgr,
                    mgr.getAppWidgetIds(new ComponentName(ctx, SectorMapWidgetProvider.class)), true);
        } catch (Exception ignored) { }
    }

    static void updateAll(Context ctx, AppWidgetManager mgr, int[] ids) {
        if (ids == null || ids.length == 0) return;
        BlackwallManager.State st = BlackwallManager.readState(ctx);
        for (int id : ids) {
            Bundle opts = mgr.getAppWidgetOptions(id);
            updateOne(ctx, mgr, id, opts, st);
        }
    }

    private static void updateOne(Context ctx, AppWidgetManager mgr, int appWidgetId,
                                  Bundle opts, BlackwallManager.State st) {
        float[] dpSize = CyberStyle.resolveWidgetDp(ctx, opts, 345f, 160f);
        float innerW = Math.max(160f, dpSize[0]);
        float innerH = Math.max(110f, dpSize[1]);

        // Exact aspect-ratio matched pixel canvas: W=960, H derived directly from real dp ratio
        int W = 960;
        int H = Math.max(360, Math.min(1080, Math.round(W * (innerH / innerW))));

        int tier;
        if (H < 560) tier = TIER_COMPACT;      // ~4x2 (ratio ~0.40..0.58)
        else if (H < 790) tier = TIER_MEDIUM;  // ~4x3 (ratio ~0.58..0.82)
        else tier = TIER_TALL;                 // ~4x4 (ratio ~0.82..1.12)

        Bitmap bmp;
        int layoutId;
        if (tier == TIER_COMPACT) {
            bmp = renderCompact(ctx, st, W, H);
            layoutId = R.layout.widget_blackwall_compact;
        } else if (tier == TIER_MEDIUM) {
            bmp = renderMedium(ctx, st, W, H);
            layoutId = R.layout.widget_blackwall;
        } else {
            bmp = renderTall(ctx, st, W, H);
            layoutId = R.layout.widget_blackwall_tall;
        }

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), layoutId);
        rv.setImageViewBitmap(R.id.img_blackwall_bg, bmp);

        Intent openAudit = new Intent(ctx, WidgetDetailActivity.class)
                .putExtra(WidgetDetailActivity.EXTRA_WIDGET_ID, "blackwall")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent piAudit = PendingIntent.getActivity(ctx, 1605, openAudit,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        boolean hasSecure = BlackwallManager.canWriteSecureSettings(ctx);

        // Route all paths that may require VPN consent or Settings fallbacks unconditionally through
        // foreground BlackwallBridgeActivity so Android 14/15 BAL never drops taps even if consent/state changes.
        PendingIntent piEngage = !st.engaged
                ? bridgePendingIntent(ctx, 1600, BlackwallBridgeActivity.ACT_ENGAGE)
                : PendingIntent.getBroadcast(ctx, 1600,
                    new Intent(ctx, BlackwallWidgetProvider.class).setAction(ACTION_TOGGLE_ENGAGE),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piStealth = !hasSecure
                ? bridgePendingIntent(ctx, 1601, BlackwallBridgeActivity.ACT_STEALTH)
                : PendingIntent.getBroadcast(ctx, 1601,
                    new Intent(ctx, BlackwallWidgetProvider.class).setAction(ACTION_TILE_STEALTH),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piDns = !hasSecure
                ? bridgePendingIntent(ctx, 1602, BlackwallBridgeActivity.ACT_DNS)
                : PendingIntent.getBroadcast(ctx, 1602,
                    new Intent(ctx, BlackwallWidgetProvider.class).setAction(ACTION_TILE_DNS),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piVault = !hasSecure
                ? bridgePendingIntent(ctx, 1603, BlackwallBridgeActivity.ACT_VAULT)
                : PendingIntent.getBroadcast(ctx, 1603,
                    new Intent(ctx, BlackwallWidgetProvider.class).setAction(ACTION_TILE_VAULT),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent piFw = !st.localFirewallOn
                ? bridgePendingIntent(ctx, 1604, BlackwallBridgeActivity.ACT_FIREWALL)
                : PendingIntent.getBroadcast(ctx, 1604,
                    new Intent(ctx, BlackwallWidgetProvider.class).setAction(ACTION_TILE_FIREWALL),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        rv.setOnClickPendingIntent(R.id.bw_zone_hero, piAudit);
        rv.setOnClickPendingIntent(R.id.bw_btn_engage, piEngage);
        rv.setOnClickPendingIntent(R.id.bw_tile_loc, piStealth);
        rv.setOnClickPendingIntent(R.id.bw_tile_dns, piDns);
        rv.setOnClickPendingIntent(R.id.bw_tile_sync, piVault);
        rv.setOnClickPendingIntent(R.id.bw_tile_vpn, piFw);

        mgr.updateAppWidget(appWidgetId, rv);
    }

    private static PendingIntent bridgePendingIntent(Context ctx, int reqCode, String bwAction) {
        Intent bi = new Intent(ctx, BlackwallBridgeActivity.class)
                .setAction("io.stambeto.cyberdeck2077.BW_BRIDGE_" + bwAction)
                .putExtra(BlackwallBridgeActivity.EXTRA_ACTION, bwAction)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        return PendingIntent.getActivity(ctx, reqCode, bi,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // =========================================================================
    // TIER 1: COMPACT (4x2, H < 560) — MK.II Header, Status, CTA + 4 Module Bays
    // =========================================================================
    static Bitmap renderCompact(Context ctx, BlackwallManager.State st, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 20f);

        int hdrCol = st.engaged ? CyberStyle.CYAN : CyberStyle.RED;
        float hdrBase = H < 420 ? 50f : 56f;
        float hdrDiv  = H < 420 ? 61f : 68f;
        drawMk2Header(ctx, c, W, H < 420 ? 27f : 31f, hdrBase, hdrDiv,
                st.engaged ? "SYS.ONLINE // ACTIVE" : "SYS.OFFLINE // IDLE",
                hdrCol, true);

        // Top hero + CTA strip (aligns cleanly with top 40% XML zone: left 56% hero, right 44% CTA)
        float topAreaY0 = hdrDiv + 8f;
        float topAreaH  = Math.max(74f, Math.min(96f, H * 0.21f));
        float topAreaY1 = topAreaY0 + topAreaH;
        float midY = (topAreaY0 + topAreaY1) * 0.5f;

        float shieldR = Math.min(34f, topAreaH * 0.40f);
        drawBlackwallShieldCrest(ctx, c, 68f, midY, shieldR, st.engaged, true);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(44f);
        p.setLetterSpacing(0.05f);
        String heroWord = st.engaged ? "ENGAGED" : "OFFLINE";
        CyberStyle.drawNeonText(c, heroWord, 122f, midY + 15f, p,
                hdrCol, hdrCol, 14f, 6f, 130, 175);

        int expTier = st.exposureTier();
        String expLabel = expTier == 0 ? "LOW RISK" : (expTier == 1 ? "MED RISK" : "HIGH RISK");
        int expCol = expTier == 0 ? COL_SAFE : (expTier == 1 ? COL_WARN : CyberStyle.RED);
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(22f);
        p.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, expLabel, 344f, midY + 8f, p,
                expCol, expCol, 10f, 4f, 115, 155);

        // Armored glowing Disengage / Engage button on right (aligns with 44% bw_btn_engage)
        float btnX0 = 542f, btnX1 = W - 28f;
        float btnH = Math.min(72f, topAreaH - 4f);
        drawArmoredCtaButton(ctx, c, btnX0, midY - btnH * 0.5f, btnX1, midY + btnH * 0.5f,
                st.engaged, 30f, 13f);

        // 4 MK.II Module Cards (aligns cleanly with bottom 60% XML hitboxes)
        float tileY0 = topAreaY1 + 12f;
        float tileY1 = H - 22f;
        float tileH = Math.max(120f, tileY1 - tileY0);
        float padX = 28f, gap = 14f;
        float tileW = (W - padX * 2f - gap * 3f) / 4f;

        drawModuleTileCompact(ctx, c, padX, tileY0, tileW, tileH,
                0, "STEALTH", st.stealthActive, !st.stealthActive, "SAFE", "LEAK");
        drawModuleTileCompact(ctx, c, padX + (tileW + gap), tileY0, tileW, tileH,
                1, "DNS ICE", st.dnsFiltering, false, "ON", "OFF");
        drawModuleTileCompact(ctx, c, padX + (tileW + gap) * 2f, tileY0, tileW, tileH,
                2, "VAULT", st.vaultHardened, !st.vaultHardened, "SAFE", "OPEN");
        drawModuleTileCompact(ctx, c, padX + (tileW + gap) * 3f, tileY0, tileW, tileH,
                3, st.externalVpnOn ? "VPN" : "FIREWALL", st.vpnProtected(), false, "ON", "OFF");

        return bmp;
    }

    // =========================================================================
    // TIER 2: MEDIUM (4x3, 560 <= H < 790) — Full Picture 09 MK.II Tactical HUD
    // =========================================================================
    static Bitmap renderMedium(Context ctx, BlackwallManager.State st, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 22f);

        int hdrCol = st.engaged ? CyberStyle.CYAN : CyberStyle.RED;
        drawMk2Header(ctx, c, W, 32f, 60f, 74f,
                st.engaged ? "SYS.ONLINE // ICE: ACTIVE" : "SYS.OFFLINE // ICE: IDLE",
                hdrCol, false);

        float contentTop = 86f;
        float footerY    = H - 22f;
        float footerTop  = footerY - 22f;
        float availH     = footerTop - contentTop;

        float heroH   = Math.round(availH * 0.27f);
        float cardsH  = Math.round(availH * 0.43f);
        float actionH = Math.round(availH * 0.20f);
        float vGap    = (availH - heroH - cardsH - actionH) / 3f;

        float heroY0   = contentTop;
        float cardsY0  = heroY0 + heroH + vGap;
        float actionY0 = cardsY0 + cardsH + vGap;

        drawHeroSection(ctx, c, W, heroY0, heroH, st, false);

        float padX = 28f, gap = 14f;
        float tileW = (W - padX * 2f - gap * 3f) / 4f;
        drawFourFullTiles(ctx, c, padX, cardsY0, tileW, cardsH, gap, st, false);

        drawBottomActionRow(ctx, c, W, actionY0, actionH, st, false);
        drawFooter(ctx, c, W, footerY, st, 17f);

        return bmp;
    }

    // =========================================================================
    // TIER 3: TALL (4x4, H >= 790) — Expanded MK.II Shield, Tall Cards & Big CTA
    // =========================================================================
    static Bitmap renderTall(Context ctx, BlackwallManager.State st, int W, int H) {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);

        CyberStyle.drawHudPanelMk2(c, W, H, 5.5f, 22f);

        int hdrCol = st.engaged ? CyberStyle.CYAN : CyberStyle.RED;
        drawMk2Header(ctx, c, W, 34f, 64f, 78f,
                st.engaged ? "SYS.ONLINE // ICE: ACTIVE" : "SYS.OFFLINE // ICE: IDLE",
                hdrCol, false);

        float contentTop = 94f;
        float footerY    = H - 28f;
        float footerTop  = footerY - 26f;
        float availH     = footerTop - contentTop;

        float heroH   = Math.round(availH * 0.27f);
        float cardsH  = Math.round(availH * 0.42f);
        float actionH = Math.round(availH * 0.20f);
        float vGap    = (availH - heroH - cardsH - actionH) / 3f;

        float heroY0   = contentTop;
        float cardsY0  = heroY0 + heroH + vGap;
        float actionY0 = cardsY0 + cardsH + vGap;

        drawHeroSection(ctx, c, W, heroY0, heroH, st, true);

        float padX = 28f, gap = 14f;
        float tileW = (W - padX * 2f - gap * 3f) / 4f;
        drawFourFullTiles(ctx, c, padX, cardsY0, tileW, cardsH, gap, st, true);

        drawBottomActionRow(ctx, c, W, actionY0, actionH, st, true);
        drawFooter(ctx, c, W, footerY, st, 19f);

        return bmp;
    }

    private static void drawMk2Header(Context ctx, Canvas c, int W,
                                      float tagY, float baselineY, float dividerY,
                                      String statusText, int statusCol, boolean compact) {
        float rightCursor = W - 34f;
        float midY = baselineY - 8f;

        Paint hp = new Paint(Paint.ANTI_ALIAS_FLAG);
        hp.setTypeface(CyberStyle.fontMono(ctx));
        hp.setLetterSpacing(0.04f);
        hp.setTextAlign(Paint.Align.RIGHT);
        hp.setTextSize(compact ? 17f : 18f);
        hp.setColor(statusCol);
        c.drawText(statusText, rightCursor, baselineY, hp);
        rightCursor -= hp.measureText(statusText) + 12f;

        CyberStyle.drawGlowDot(c, rightCursor - 5f, midY, 4.8f, statusCol, 10f);
        rightCursor -= 22f;

        float stripeW = compact ? 70f : 84f;
        CyberStyle.drawHazardStripes(c, rightCursor - stripeW, midY - 5f, rightCursor, midY + 5f,
                CyberStyle.quietStripeColor(), 7.5f);

        hp.setTypeface(CyberStyle.fontBold(ctx));
        hp.setLetterSpacing(0.06f);
        hp.setTextAlign(Paint.Align.LEFT);
        hp.setTextSize(compact ? 24f : 26f);
        CyberStyle.drawNeonText(c, "BLACKWALL // SECURITY", 48f, baselineY, hp,
                CyberStyle.CYAN, CyberStyle.CYAN, 11f, 5f, 130, 165);

        Paint div = new Paint();
        div.setColor(0x5550949D);
        c.drawRect(32f, dividerY, W - 32f, dividerY + 1.6f, div);
    }

    private static void drawHeroSection(Context ctx, Canvas c, int W, float y0, float h,
                                        BlackwallManager.State st, boolean tall) {
        float cy = y0 + h * 0.5f;
        float shieldR = Math.min(tall ? 76f : 54f, h * 0.42f);
        float shieldCx = tall ? 114f : 96f;
        drawBlackwallShieldCrest(ctx, c, shieldCx, cy, shieldR, st.engaged, true);

        float textX = shieldCx + shieldR + (tall ? 34f : 28f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(tall ? 26f : 22f);
        p.setLetterSpacing(0.08f);
        p.setColor(CyberStyle.TEXT);
        c.drawText("BLACKWALL //", textX, cy - (tall ? 38f : 28f), p);

        String heroState = st.engaged ? "ENGAGED" : "OFFLINE";
        int heroCol = st.engaged ? CyberStyle.CYAN : CyberStyle.RED;
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(tall ? 74f : 60f);
        p.setLetterSpacing(0.06f);
        CyberStyle.drawNeonText(c, heroState, textX, cy + (tall ? 26f : 22f), p,
                heroCol, heroCol, 18f, 7f, 150, 200);

        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(tall ? 21f : 18f);
        p.setLetterSpacing(0.07f);
        p.setColor(st.engaged ? 0xCC7ADCF0 : 0xCCFF7893);
        c.drawText(st.engaged ? "ICE DEFENSIVE MATRIX // ACTIVE" : "ICE DEFENSIVE MATRIX // STANDBY",
                textX, cy + (tall ? 56f : 46f), p);

        // Right Exposure Level Meter
        int tier = st.exposureTier();
        String expLabel = tier == 0 ? "LOW" : (tier == 1 ? "MED" : "HIGH");
        int expCol = tier == 0 ? COL_SAFE : (tier == 1 ? COL_WARN : CyberStyle.RED);

        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(tall ? 20f : 17.5f);
        p.setLetterSpacing(0.08f);
        p.setColor(CyberStyle.MUTED);
        c.drawText("EXPOSURE LEVEL", W - 32f, cy - (tall ? 42f : 32f), p);

        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(tall ? 58f : 48f);
        CyberStyle.drawNeonText(c, expLabel, W - 32f, cy + (tall ? 12f : 10f), p,
                expCol, expCol, 15f, 6f, 140, 190);
        p.setTextAlign(Paint.Align.LEFT);

        float barW = tall ? 276f : 254f;
        float barX = W - 32f - barW;
        float barY = cy + (tall ? 24f : 20f);
        float barH = tall ? 20f : 17f;
        int exposureSegs = Math.max(2, Math.min(12, st.auditRisks * 2));
        drawExposureBar(c, barX, barY, barW, barH, 12, exposureSegs);

        float lblY = barY + barH + (tall ? 20f : 17f);
        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(tall ? 16.5f : 14.5f);
        p.setLetterSpacing(0.07f);
        p.setColor(COL_SAFE);
        c.drawText("SECURE", barX, lblY, p);

        // Dashed hairline between SECURE and CRITICAL (Picture 09 signature)
        float dashX0 = barX + p.measureText("SECURE") + 10f;
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(CyberStyle.RED);
        c.drawText("CRITICAL", W - 32f, lblY, p);
        float dashX1 = W - 32f - p.measureText("CRITICAL") - 10f;
        p.setTextAlign(Paint.Align.LEFT);
        if (dashX1 > dashX0 + 10f) {
            Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
            dash.setColor(0x666E84A0);
            dash.setStrokeWidth(1.5f);
            float dy = lblY - 5f;
            for (float dx = dashX0; dx < dashX1 - 4f; dx += 9f) {
                c.drawLine(dx, dy, Math.min(dashX1, dx + 5f), dy, dash);
            }
        }
    }

    private static void drawFourFullTiles(Context ctx, Canvas c, float padX, float y0,
                                          float tileW, float tileH, float gap,
                                          BlackwallManager.State st, boolean tall) {
        String stealthSub = st.stealthActive ? "// RADIOS CUT"
                : (st.locationOn ? "// GPS LIVE" : "// SCAN LEAK");
        drawModuleTileFull(ctx, c, padX, y0, tileW, tileH,
                0, "STEALTH", stealthSub,
                st.stealthActive, !st.stealthActive, "SAFE", "LEAK", tall);

        String dnsSub = st.dnsFiltering
                ? ("// " + BlackwallManager.dnsProviderLabel(st.dnsHost))
                : (st.dnsShieldOn ? "// NO FILTER" : "// DNS OFF");
        drawModuleTileFull(ctx, c, padX + (tileW + gap), y0, tileW, tileH,
                1, "DNS ICE", dnsSub,
                st.dnsFiltering, false, "ON", "OFF", tall);

        String vaultSub = st.vaultHardened ? "// HARDENED"
                : (!st.lockNotifsHidden ? "// 2FA OPEN" : ("// " + BlackwallManager.formatTimeout(st.screenTimeoutSec).toUpperCase(Locale.US)));
        drawModuleTileFull(ctx, c, padX + (tileW + gap) * 2f, y0, tileW, tileH,
                2, "VAULT LOCK", vaultSub,
                st.vaultHardened, !st.vaultHardened, "SAFE", "OPEN", tall);

        String fwTitle = st.externalVpnOn ? "VPN" : "FIREWALL";
        String fwSub = st.localFirewallOn
                ? (st.firewallMode == BlackwallManager.FW_MODE_AIRGAP ? "// AIRGAP" : "// " + st.whitelistCount + " APPS")
                : (st.externalVpnOn ? "// ENCRYPT" : "// OPEN");
        drawModuleTileFull(ctx, c, padX + (tileW + gap) * 3f, y0, tileW, tileH,
                3, fwTitle, fwSub,
                st.vpnProtected(), false, "ON", "OFF", tall);
    }

    private static void drawBottomActionRow(Context ctx, Canvas c, int W, float y0, float h,
                                            BlackwallManager.State st, boolean tall) {
        float cy = y0 + h * 0.5f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int timerCol = st.engaged ? CyberStyle.CYAN : CyberStyle.TEXT;

        // Left Telemetry Col 1: LOCKDOWN // 00H 01M + glowing segmented bar
        float col1X = 32f;
        float col1W = 198f;
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(tall ? 19f : 16.5f);
        p.setLetterSpacing(0.07f);
        p.setColor(CyberStyle.MUTED);
        c.drawText(st.engaged ? "LOCKDOWN //" : "LAST LOCKDOWN //", col1X, cy - (tall ? 26f : 19f), p);

        String timeVal = st.engaged
                ? BlackwallManager.formatElapsed(st.engagedSinceMs)
                : BlackwallManager.formatTimeAgo(st.lastLockdownEndMs);
        p.setTypeface(CyberStyle.fontBold(ctx));
        float tvSize = tall ? 46f : 38f;
        p.setTextSize(tvSize);
        p.setLetterSpacing(0.03f);
        while (p.measureText(timeVal) > col1W && tvSize > 26f) {
            tvSize -= 1.5f;
            p.setTextSize(tvSize);
        }
        CyberStyle.drawNeonText(c, timeVal, col1X, cy + (tall ? 22f : 18f), p,
                timerCol, st.engaged ? CyberStyle.CYAN : CyberStyle.RED, 11f, 4.5f, 115, 155);

        CyberStyle.drawGlowingSegmentedBar(c, col1X, cy + (tall ? 34f : 27f), col1W, tall ? 10f : 8f, 8,
                st.engaged ? 0.65f : 0.15f,
                st.engaged ? CyberStyle.CYAN : CyberStyle.RED, 0x44233248);

        // Subtle vertical telemetry divider (Picture 09)
        float divX = 242f;
        Paint vdiv = new Paint();
        vdiv.setColor(0x553A5370);
        c.drawRect(divX, cy - (tall ? 42f : 34f), divX + 1.8f, cy + (tall ? 44f : 36f), vdiv);

        // Left Telemetry Col 2: ACTIVE SHIELDS // 02 / 04 + progress bar
        float col2X = 256f;
        float col2W = 184f;
        p.setTypeface(CyberStyle.fontMedium(ctx));
        p.setTextSize(tall ? 19f : 16.5f);
        p.setLetterSpacing(0.07f);
        p.setColor(CyberStyle.MUTED);
        c.drawText("ACTIVE SHIELDS //", col2X, cy - (tall ? 26f : 19f), p);

        String shieldVal = String.format(Locale.US, "0%d / 04", st.shieldedCount());
        int shCol = st.shieldedCount() >= 2 ? CyberStyle.CYAN : CyberStyle.RED;
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(tall ? 46f : 38f);
        p.setLetterSpacing(0.04f);
        CyberStyle.drawNeonText(c, shieldVal, col2X, cy + (tall ? 22f : 18f), p,
                shCol, shCol, 11f, 4.5f, 115, 155);

        CyberStyle.drawGlowingSegmentedBar(c, col2X, cy + (tall ? 34f : 27f), col2W, tall ? 10f : 8f, 4,
                st.shieldedCount() / 4f, shCol, 0x44233248);

        // Right Armored CTA Button (aligns with 54% XML bw_btn_engage hitbox)
        float btnX0 = 464f, btnX1 = W - 28f;
        float btnH = Math.min(h - 4f, tall ? 112f : 86f);
        drawArmoredCtaButton(ctx, c, btnX0, cy - btnH * 0.5f, btnX1, cy + btnH * 0.5f,
                st.engaged, tall ? 38f : 33f, tall ? 17f : 14f);
    }

    private static void drawArmoredCtaButton(Context ctx, Canvas c,
                                             float x0, float y0, float x1, float y1,
                                             boolean engaged, float textSize, float shieldR) {
        float cy = (y0 + y1) * 0.5f;
        float cx = (x0 + x1) * 0.5f;
        int btnBorder = engaged ? CyberStyle.RED : CyberStyle.CYAN;
        float ch = 12f;

        CyberStyle.drawGlassCard(c, x0, y0, x1, y1, ch,
                engaged ? 0xEE2B0B17 : 0xEE0A2638,
                engaged ? 0xEE14060C : 0xEE05121D,
                btnBorder, 3.0f, true, btnBorder);

        // MK.II bright glowing chamfered corner brackets on button
        float bl = Math.min(22f, (y1 - y0) * 0.30f);
        Path tl = new Path();
        tl.moveTo(x0, y0 + ch + bl * 0.55f);
        tl.lineTo(x0, y0 + ch);
        tl.lineTo(x0 + ch, y0);
        tl.lineTo(x0 + ch + bl, y0);
        CyberStyle.drawGlowPath(c, tl, btnBorder, 3.2f, 6f, 185);

        Path br = new Path();
        br.moveTo(x1 - ch - bl, y1);
        br.lineTo(x1 - ch, y1);
        br.lineTo(x1, y1 - ch);
        br.lineTo(x1, y1 - ch - bl * 0.55f);
        CyberStyle.drawGlowPath(c, br, btnBorder, 3.2f, 6f, 185);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        String ctaLabel = engaged ? "DISENGAGE" : "ENGAGE";
        p.setTypeface(CyberStyle.fontBold(ctx));
        p.setTextSize(textSize);
        p.setLetterSpacing(0.12f);
        float textW = p.measureText(ctaLabel);
        float iconGap = shieldR * 1.0f;
        float groupW = shieldR * 2f + iconGap + textW;
        float groupLeft = cx - groupW * 0.5f;

        drawMiniShieldIcon(c, groupLeft + shieldR, cy, shieldR, btnBorder);

        p.setTextAlign(Paint.Align.LEFT);
        int coreCol = engaged ? 0xFFFFFFFF : CyberStyle.CYAN;
        CyberStyle.drawNeonText(c, ctaLabel, groupLeft + shieldR * 2f + iconGap, cy + textSize * 0.34f,
                p, coreCol, btnBorder, 12f, 5f, 130, 175);
    }

    private static void drawFooter(Context ctx, Canvas c, int W, float footerY,
                                   BlackwallManager.State st, float textSize) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(CyberStyle.fontMono(ctx));
        p.setTextSize(Math.max(13f, textSize - 2.5f));
        p.setLetterSpacing(0.03f);
        p.setColor(0xFF6E8899);
        String secStatus = st.auditRisks == 0 ? "ALL 6 SAFE" : (st.auditRisks + " RISK" + (st.auditRisks == 1 ? "" : "S") + " // TAP SHIELD");
        c.drawText("AUDIT // " + secStatus, 34f, footerY - 6f, p);

        CyberStyle.drawHazardStripes(c, W - 116f, footerY - 15f, W - 52f, footerY - 7f, CyberStyle.quietStripeColor(), 6.5f);
    }

    /** Compact MK.II toggle card: Chamfered Icon Bay + Neon Title + Glowing Capsule Switch. */
    private static void drawModuleTileCompact(Context ctx, Canvas c, float x0, float y0, float w, float h,
                                              int iconKind, String title,
                                              boolean shielded, boolean warnRed,
                                              String onLabel, String offLabel) {
        boolean glowCyan = shielded;
        boolean glowRed  = !shielded && warnRed;
        int accentCol = glowCyan ? CyberStyle.CYAN : (glowRed ? CyberStyle.RED : 0xFF6B7F99);

        drawMk2ModuleCardShell(c, x0, y0, x0 + w, y0 + h, 12f, glowCyan, glowRed);

        float cx = x0 + w * 0.5f;
        float baySize = Math.min(w * 0.36f, h * 0.34f);
        float bayCy = y0 + h * 0.27f;
        drawChamferedIconBay(c, cx, bayCy, baySize, glowCyan, glowRed);
        drawModuleIcon(c, cx, bayCy, baySize * 0.34f, iconKind,
                (glowCyan || glowRed) ? accentCol : CyberStyle.OFF_UI, glowCyan || glowRed);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontBold(ctx));
        float titleSz = 25f;
        p.setTextSize(titleSz);
        p.setLetterSpacing(0.05f);
        while (p.measureText(title) > w - 22f && titleSz > 18f) {
            titleSz -= 1f;
            p.setTextSize(titleSz);
        }
        float titleY = y0 + h * 0.59f;
        if (glowCyan || glowRed) {
            CyberStyle.drawNeonText(c, title, cx, titleY, p,
                    0xFFFFFFFF, accentCol, 10f, 4f, 125, 165);
        } else {
            p.setColor(CyberStyle.MUTED);
            c.drawText(title, cx, titleY, p);
        }

        float pillW = Math.min(136f, w - 34f);
        float pillH = Math.min(42f, h * 0.22f);
        drawTogglePillMk2(ctx, c, cx - pillW * 0.5f, y0 + h * 0.80f - pillH * 0.5f,
                pillW, pillH, shielded, glowRed, onLabel, offLabel);
    }

    /** Medium / Tall MK.II toggle card: Chamfered Icon Bay + Neon Title + Subtitle + Glowing Capsule Switch. */
    private static void drawModuleTileFull(Context ctx, Canvas c, float x0, float y0, float w, float h,
                                           int iconKind, String title, String sub,
                                           boolean shielded, boolean warnRed,
                                           String onLabel, String offLabel, boolean tall) {
        boolean glowCyan = shielded;
        boolean glowRed  = !shielded && warnRed;
        int accentCol = glowCyan ? CyberStyle.CYAN : (glowRed ? CyberStyle.RED : 0xFF6B7F99);

        drawMk2ModuleCardShell(c, x0, y0, x0 + w, y0 + h, 14f, glowCyan, glowRed);

        float cx = x0 + w * 0.5f;
        float baySize = Math.min(w * 0.42f, h * (tall ? 0.30f : 0.31f));
        float bayCy = y0 + h * 0.24f;
        drawChamferedIconBay(c, cx, bayCy, baySize, glowCyan, glowRed);
        drawModuleIcon(c, cx, bayCy, baySize * 0.34f, iconKind,
                (glowCyan || glowRed) ? accentCol : CyberStyle.OFF_UI, glowCyan || glowRed);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(CyberStyle.fontBold(ctx));
        float titleSz = tall ? 28f : 25f;
        p.setTextSize(titleSz);
        p.setLetterSpacing(0.06f);
        while (p.measureText(title) > w - 22f && titleSz > 18f) {
            titleSz -= 1f;
            p.setTextSize(titleSz);
        }
        float titleY = y0 + h * 0.51f;
        if (glowCyan || glowRed) {
            CyberStyle.drawNeonText(c, title, cx, titleY, p,
                    0xFFFFFFFF, accentCol, 11f, 4.5f, 130, 170);
        } else {
            p.setColor(0xFFD0DCEB);
            c.drawText(title, cx, titleY, p);
        }

        p.setTypeface(CyberStyle.fontSemiBold(ctx));
        p.setTextSize(tall ? 20f : 17.5f);
        p.setLetterSpacing(0.05f);
        p.setColor(glowCyan ? CyberStyle.CYAN : (glowRed ? 0xFFFF6682 : 0x998395B0));
        c.drawText(sub, cx, y0 + h * 0.63f, p);

        if (tall) {
            Paint accentLine = new Paint(Paint.ANTI_ALIAS_FLAG);
            accentLine.setColor(glowCyan ? 0x885EF6FF : (glowRed ? 0x88EC6458 : 0x44233248));
            c.drawRect(cx - 44f, y0 + h * 0.70f, cx + 44f, y0 + h * 0.70f + 2.5f, accentLine);
        }

        float pillW = tall ? 148f : 132f;
        float pillH = tall ? 46f : 40f;
        drawTogglePillMk2(ctx, c, cx - pillW * 0.5f, y0 + h * 0.82f - pillH * 0.5f,
                pillW, pillH, shielded, glowRed, onLabel, offLabel);
    }

    /** MK.II armored card shell matching Picture 07/09: electric cyan bloom + vertical side rails when active. */
    private static void drawMk2ModuleCardShell(Canvas c, float x0, float y0, float x1, float y1,
                                               float ch, boolean glowCyan, boolean glowRed) {
        Path card = CyberStyle.chamferPath(x0, y0, x1, y1, ch);
        float cx = (x0 + x1) * 0.5f;
        float cw = x1 - x0;
        float chH = y1 - y0;

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, y0, 0, y1,
                glowCyan ? 0xEE0D2A3F : (glowRed ? 0xEE220C16 : 0xDE0B121F),
                glowCyan ? 0xEE061422 : (glowRed ? 0xEE10060C : 0xE6060A13),
                Shader.TileMode.CLAMP));
        c.drawPath(card, fill);

        if (glowCyan || glowRed) {
            int gCol = glowCyan ? CyberStyle.CYAN : CyberStyle.RED;
            Paint bloom = new Paint(Paint.ANTI_ALIAS_FLAG);
            bloom.setShader(new RadialGradient(cx, y0 + chH * 0.45f, Math.max(cw * 0.72f, chH * 0.58f),
                    new int[]{(gCol & 0x00FFFFFF) | 0x44000000, (gCol & 0x00FFFFFF) | 0x14000000, 0x00000000},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.save();
            c.clipPath(card);
            c.drawRect(x0, y0, x1, y1, bloom);
            c.restore();

            CyberStyle.drawGlowPath(c, card, gCol, glowCyan ? 2.8f : 2.3f, 9f, glowCyan ? 190 : 145);

            // Signature MK.II glowing vertical side rails on active cards
            float rH = chH * 0.28f;
            float rMid = y0 + chH * 0.50f;
            Paint railGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
            railGlow.setColor((gCol & 0x00FFFFFF) | 0x99000000);
            railGlow.setMaskFilter(new BlurMaskFilter(5.5f, BlurMaskFilter.Blur.NORMAL));
            Paint railCore = new Paint(Paint.ANTI_ALIAS_FLAG);
            railCore.setColor(gCol);
            c.drawRect(x0 - 1.5f, rMid - rH * 0.5f, x0 + 4f, rMid + rH * 0.5f, railGlow);
            c.drawRect(x0 - 1f, rMid - rH * 0.5f, x0 + 3f, rMid + rH * 0.5f, railCore);
            c.drawRect(x1 - 4f, rMid - rH * 0.5f, x1 + 1.5f, rMid + rH * 0.5f, railGlow);
            c.drawRect(x1 - 3f, rMid - rH * 0.5f, x1 + 1f, rMid + rH * 0.5f, railCore);
        } else {
            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(1.6f);
            border.setColor(0x774C6684);
            c.drawPath(card, border);
        }

        // Subtle inner corner ticks
        float pad = 9f, bl = 10f;
        Paint tk = new Paint(Paint.ANTI_ALIAS_FLAG);
        tk.setStyle(Paint.Style.STROKE);
        tk.setStrokeWidth(1.5f);
        tk.setColor(glowCyan ? 0xAA5EF6FF : (glowRed ? 0xAAEC6458 : 0x55526E8C));
        c.drawLine(x0 + pad, y0 + pad + bl, x0 + pad, y0 + pad, tk);
        c.drawLine(x0 + pad, y0 + pad, x0 + pad + bl, y0 + pad, tk);
        c.drawLine(x1 - pad - bl, y1 - pad, x1 - pad, y1 - pad, tk);
        c.drawLine(x1 - pad, y1 - pad, x1 - pad, y1 - pad - bl, tk);
    }

    private static void drawChamferedIconBay(Canvas c, float cx, float cy, float size,
                                             boolean glowCyan, boolean glowRed) {
        float half = size * 0.5f;
        Path bay = CyberStyle.chamferPath(cx - half, cy - half, cx + half, cy + half, Math.max(7f, size * 0.14f));
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(glowCyan ? 0xCC071E30 : (glowRed ? 0xCC1E0A14 : 0xAA080E19));
        c.drawPath(bay, bg);

        if (glowCyan || glowRed) {
            int col = glowCyan ? CyberStyle.CYAN : CyberStyle.RED;
            CyberStyle.drawGlowPath(c, bay, col, 2.0f, 7f, 165);
        } else {
            Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
            st.setStyle(Paint.Style.STROKE);
            st.setStrokeWidth(1.5f);
            st.setColor(0x884A6480);
            c.drawPath(bay, st);
        }
    }

    /** MK.II glowing capsule toggle switch (Picture 07/09). */
    private static void drawTogglePillMk2(Context ctx, Canvas c, float x0, float y0, float w, float h,
                                          boolean shielded, boolean exposedRed,
                                          String onLabel, String offLabel) {
        RectF pill = new RectF(x0, y0, x0 + w, y0 + h);
        float r = h * 0.5f;
        float cy = y0 + r;

        if (shielded || exposedRed) {
            int activeCol = shielded ? CyberStyle.CYAN : CyberStyle.RED;
            Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setColor((activeCol & 0x00FFFFFF) | 0x88000000);
            halo.setMaskFilter(new BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL));
            c.drawRoundRect(pill, r, r, halo);

            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setShader(new LinearGradient(x0, y0, x0 + w, y0,
                    shielded ? 0xFF00D6F5 : 0xFFE62248,
                    shielded ? 0xFF5CF2FF : 0xFFFF5C7A,
                    Shader.TileMode.CLAMP));
            c.drawRoundRect(pill, r, r, fill);

            float knobR = h * 0.34f;
            float knobX = x0 + w - r;
            Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
            knob.setColor(0xFF07131E);
            c.drawCircle(knobX, cy, knobR, knob);
            Paint knobRing = new Paint(Paint.ANTI_ALIAS_FLAG);
            knobRing.setStyle(Paint.Style.STROKE);
            knobRing.setStrokeWidth(1.8f);
            knobRing.setColor(shielded ? 0xAA80F8FF : 0xAAFF99AC);
            c.drawCircle(knobX, cy, knobR * 0.72f, knobRing);

            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setTypeface(CyberStyle.fontBold(ctx));
            tp.setTextSize(h * 0.45f);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setColor(shielded ? 0xFF04141F : 0xFFFFFFFF);
            c.drawText(shielded ? onLabel : offLabel, x0 + w * 0.36f, cy + h * 0.17f, tp);
        } else {
            Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            fill.setColor(0xDD070D18);
            c.drawRoundRect(pill, r, r, fill);

            Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(1.8f);
            stroke.setColor(0x88425975);
            c.drawRoundRect(pill, r, r, stroke);

            float knobR = h * 0.33f;
            float knobX = x0 + r;
            Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
            knob.setColor(0xFF475C78);
            c.drawCircle(knobX, cy, knobR, knob);

            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setTypeface(CyberStyle.fontBold(ctx));
            tp.setTextSize(h * 0.46f);
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setColor(CyberStyle.MUTED);
            c.drawText(offLabel, x0 + w * 0.64f, cy + h * 0.17f, tp);
        }
    }

    private static void drawBlackwallShieldCrest(Context ctx, Canvas c, float cx, float cy, float r,
                                                 boolean engaged, boolean showReticles) {
        if (showReticles) {
            float bx = r + 10f, by = r + 8f, bl = Math.max(10f, r * 0.26f);
            Paint brk = new Paint(Paint.ANTI_ALIAS_FLAG);
            brk.setStyle(Paint.Style.STROKE);
            brk.setStrokeWidth(2.2f);
            brk.setColor(engaged ? CyberStyle.CYAN : 0xBBEC6458);
            c.drawLine(cx - bx, cy - by + bl, cx - bx, cy - by, brk);
            c.drawLine(cx - bx, cy - by, cx - bx + bl, cy - by, brk);
            c.drawLine(cx + bx - bl, cy - by, cx + bx, cy - by, brk);
            c.drawLine(cx + bx, cy - by, cx + bx, cy - by + bl, brk);
            c.drawLine(cx - bx, cy + by - bl, cx - bx, cy + by, brk);
            c.drawLine(cx - bx, cy + by, cx - bx + bl, cy + by, brk);
            c.drawLine(cx + bx - bl, cy + by, cx + bx, cy + by, brk);
            c.drawLine(cx + bx, cy + by, cx + bx, cy + by - bl, brk);
        }

        Path shield = shieldPath(cx, cy, r);
        Path inner  = shieldPath(cx, cy, r * 0.78f);

        if (engaged) {
            Paint aura = new Paint(Paint.ANTI_ALIAS_FLAG);
            aura.setShader(new RadialGradient(cx, cy, r * 1.35f,
                    new int[]{0x585EF6FF, 0x185EF6FF, 0x005EF6FF},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r * 1.35f, aura);

            Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
            body.setShader(new LinearGradient(cx, cy - r, cx, cy + r,
                    0xDD0F344D, 0xDD051322, Shader.TileMode.CLAMP));
            c.drawPath(shield, body);

            CyberStyle.drawGlowPath(c, shield, CyberStyle.CYAN, 3.0f, 11f, 210);
            CyberStyle.drawGlowPath(c, inner, 0xCC66F4FF, 1.6f, 5f, 130);
        } else {
            Paint aura = new Paint(Paint.ANTI_ALIAS_FLAG);
            aura.setShader(new RadialGradient(cx, cy, r * 1.25f,
                    new int[]{0x40EC6458, 0x00EC6458}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r * 1.25f, aura);

            Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
            body.setColor(0xCC180A13);
            c.drawPath(shield, body);
            CyberStyle.drawGlowPath(c, shield, CyberStyle.RED, 2.5f, 8f, 160);
            Paint inSt = new Paint(Paint.ANTI_ALIAS_FLAG);
            inSt.setStyle(Paint.Style.STROKE);
            inSt.setStrokeWidth(1.4f);
            inSt.setColor(0x66EC6458);
            c.drawPath(inner, inSt);

            CyberStyle.drawGlowLine(c, cx - r * 0.52f, cy - r * 0.34f, cx + r * 0.08f, cy + r * 0.14f,
                    CyberStyle.RED, 2.0f, 5f, 155);
            CyberStyle.drawGlowLine(c, cx + r * 0.08f, cy + r * 0.14f, cx + r * 0.44f, cy + r * 0.54f,
                    CyberStyle.RED, 1.8f, 5f, 155);
        }

        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp.setTypeface(CyberStyle.fontBold(ctx));
        bp.setTextSize(r * 0.96f);
        bp.setTextAlign(Paint.Align.CENTER);
        if (engaged) {
            CyberStyle.drawNeonText(c, "B", cx, cy + r * 0.34f, bp,
                    0xFFD8FBFF, CyberStyle.CYAN, 11f, 4.5f, 135, 180);
        } else {
            CyberStyle.drawNeonText(c, "B", cx, cy + r * 0.34f, bp,
                    0xBBFF7A94, CyberStyle.RED, 8f, 3.5f, 95, 125);
        }
    }

    private static Path shieldPath(float cx, float cy, float r) {
        Path p = new Path();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r * 0.86f, cy - r * 0.64f);
        p.lineTo(cx + r * 0.78f, cy + r * 0.24f);
        p.lineTo(cx, cy + r);
        p.lineTo(cx - r * 0.78f, cy + r * 0.24f);
        p.lineTo(cx - r * 0.86f, cy - r * 0.64f);
        p.close();
        return p;
    }

    private static void drawMiniShieldIcon(Canvas c, float cx, float cy, float r, int col) {
        Path s = shieldPath(cx, cy, r);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor((col & 0x00FFFFFF) | 0x33000000);
        c.drawPath(s, fill);
        CyberStyle.drawGlowPath(c, s, col, 2.2f, 5.5f, 165);
    }

    private static void drawExposureBar(Canvas c, float x0, float y0, float w, float h, int segs, int filled) {
        float gap = 3.5f;
        float sw = (w - gap * (segs - 1)) / segs;
        float slant = h * 0.22f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));

        for (int i = 0; i < segs; i++) {
            float sx = x0 + i * (sw + gap);
            Path sp = new Path();
            sp.moveTo(sx + slant, y0);
            sp.lineTo(sx + sw + slant, y0);
            sp.lineTo(sx + sw, y0 + h);
            sp.lineTo(sx, y0 + h);
            sp.close();
            if (i < filled) {
                float t = i / (float) Math.max(1, segs - 1);
                int col = t < 0.42f ? COL_SAFE : (t < 0.72f ? COL_WARN : CyberStyle.RED);
                glow.setColor((col & 0x00FFFFFF) | 0x77000000);
                c.drawPath(sp, glow);
                p.setColor(col);
                p.setAlpha(255);
            } else {
                p.setColor(CyberStyle.CONTROL);
                p.setAlpha(110);
            }
            c.drawPath(sp, p);
        }
    }

    private static void drawModuleIcon(Canvas c, float cx, float cy, float r, int kind, int col, boolean glow) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(col);

        Path path = new Path();
        if (kind == 0) {
            // STEALTH: Radio waves with diagonal stealth cut-slash
            path.addArc(new RectF(cx - r * 0.88f, cy - r * 0.88f, cx + r * 0.88f, cy + r * 0.88f), -135f, 90f);
            path.addArc(new RectF(cx - r * 0.56f, cy - r * 0.56f, cx + r * 0.56f, cy + r * 0.56f), -135f, 90f);
            path.moveTo(cx, cy + r * 0.80f);
            path.lineTo(cx, cy - r * 0.05f);
            path.moveTo(cx - r * 0.78f, cy + r * 0.78f);
            path.lineTo(cx + r * 0.78f, cy - r * 0.78f);
            if (glow) CyberStyle.drawGlowPath(c, path, col, 2.6f, 6f, 160);
            else c.drawPath(path, p);
        } else if (kind == 1) {
            // DNS ICE: Encrypted Globe
            Path g = new Path();
            g.addCircle(cx, cy, r * 0.86f, Path.Direction.CW);
            g.addOval(new RectF(cx - r * 0.44f, cy - r * 0.86f, cx + r * 0.44f, cy + r * 0.86f), Path.Direction.CW);
            g.moveTo(cx - r * 0.84f, cy);
            g.lineTo(cx + r * 0.84f, cy);
            if (glow) {
                CyberStyle.drawGlowPath(c, g, col, 2.4f, 6f, 155);
                CyberStyle.drawGlowDot(c, cx, cy, 3.6f, col, 9f);
            } else {
                c.drawPath(g, p);
            }
        } else if (kind == 2) {
            // VAULT LOCK: Armored Padlock
            Path lock = new Path();
            lock.addArc(new RectF(cx - r * 0.48f, cy - r * 0.92f, cx + r * 0.48f, cy + r * 0.04f), 180f, 180f);
            lock.moveTo(cx - r * 0.48f, cy - r * 0.44f);
            lock.lineTo(cx - r * 0.48f, cy - r * 0.08f);
            lock.moveTo(cx + r * 0.48f, cy - r * 0.44f);
            lock.lineTo(cx + r * 0.48f, cy - r * 0.08f);
            lock.addRoundRect(new RectF(cx - r * 0.72f, cy - r * 0.08f, cx + r * 0.72f, cy + r * 0.88f),
                    r * 0.16f, r * 0.16f, Path.Direction.CW);
            if (glow) CyberStyle.drawGlowPath(c, lock, col, 2.6f, 6f, 165);
            else c.drawPath(lock, p);
            c.drawCircle(cx, cy + r * 0.34f, r * 0.13f, p);
            c.drawLine(cx, cy + r * 0.47f, cx, cy + r * 0.64f, p);
        } else {
            // FIREWALL: Armored Shield + Keyhole
            Path s = shieldPath(cx, cy, r * 0.92f);
            if (glow) CyberStyle.drawGlowPath(c, s, col, 2.6f, 7f, 175);
            else c.drawPath(s, p);
            c.drawCircle(cx, cy - r * 0.10f, r * 0.20f, p);
            c.drawLine(cx, cy + r * 0.10f, cx, cy + r * 0.42f, p);
        }
    }
}
